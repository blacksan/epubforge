package com.epubforge.data

import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/** Finds the cover image inside an ebook file. Returns null when there is none or the file is odd; never throws. */
object BookCovers {
    private val IMAGE_NAME = Regex(".*\\.(jpe?g|png|gif|webp|avif)$", RegexOption.IGNORE_CASE)
    private val IMAGE_REF = Regex("<(?:img|image)\\b[^>]*?\\b(?:src|href)\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
    private const val MAX_BYTES = 30_000_000L

    fun epub(f: File): ByteArray? = attempt {
        ZipFile(f).use { z -> attempt { declaredCover(z) } ?: namedCover(z) }
    }

    /** A comic's cover is its first page. */
    fun cbz(f: File): ByteArray? = attempt {
        ZipFile(f).use { z ->
            z.entries().asSequence().filter { !it.isDirectory && IMAGE_NAME.matches(it.name) && !it.name.startsWith("__MACOSX") }
                .minByOrNull { it.name.lowercase() }?.let { image(z, it.name) }
        }
    }

    /** MOBI, PRC and AZW3: the EXTH header names the cover's place among the image records. */
    fun mobi(f: File): ByteArray? = attempt {
        RandomAccessFile(f, "r").use { r ->
            fun u32(at: Long): Long { r.seek(at); return r.readInt().toLong() and 0xFFFFFFFFL }
            r.seek(76)
            val count = r.readUnsignedShort()
            fun start(i: Int) = u32(78L + 8L * i)
            val head = start(0)
            if (u32(head + 16) != 0x4D4F4249L || u32(head + 128) and 0x40L == 0L) return@use null // "MOBI", has EXTH
            val firstImage = u32(head + 108)
            val exth = head + 16 + u32(head + 20)
            if (u32(exth) != 0x45585448L) return@use null // "EXTH"
            var at = exth + 12
            val found = HashMap<Long, Long>()
            for (i in 0 until u32(exth + 8).coerceAtMost(1000)) {
                val type = u32(at)
                val length = u32(at + 4)
                if (length < 8) break
                if (length == 12L) found[type] = u32(at + 8)
                at += length
            }
            // 201 = cover, 202 = thumbnail; 0xFFFFFFFF means "none".
            listOfNotNull(found[201L], found[202L]).filter { it != 0xFFFFFFFFL }.firstNotNullOfOrNull { offset ->
                val record = firstImage + offset
                if (record < 1 || record >= count) return@firstNotNullOfOrNull null
                val from = start(record.toInt())
                val to = if (record + 1 < count) start(record.toInt() + 1) else r.length()
                if (to - from !in 1..MAX_BYTES) return@firstNotNullOfOrNull null
                r.seek(from)
                ByteArray((to - from).toInt()).also { r.readFully(it) }.takeIf { isImage(it) }
            }
        }
    }

    fun isImage(b: ByteArray): Boolean {
        fun at(i: Int, s: String) = b.size >= i + s.length && String(b, i, s.length, Charsets.ISO_8859_1) == s
        return at(0, "\u00FF\u00D8\u00FF") || at(0, "\u0089PNG") || at(0, "GIF8") || (at(0, "RIFF") && at(8, "WEBP")) || at(4, "ftypavi")
    }

    /** The cover the book declares; books often point at a cover page instead of the image, so look inside that. */
    private fun declaredCover(z: ZipFile): ByteArray? {
        val container = xml(read(z, "META-INF/container.xml") ?: return null)
        val opfPath = container.children("rootfile").firstOrNull()?.getAttribute("full-path") ?: return null
        val opf = xml(read(z, opfPath) ?: return null)
        val items = opf.children("item")
        val named = opf.children("meta").firstOrNull { it.getAttribute("name").equals("cover", true) }?.getAttribute("content").orEmpty()
        val guide = opf.children("reference").firstOrNull { it.getAttribute("type").contains("cover", true) }?.getAttribute("href")
        val firstPage = opf.children("itemref").firstOrNull()?.getAttribute("idref")?.let { id -> items.firstOrNull { it.getAttribute("id") == id } }
        val candidates = listOfNotNull(
            items.firstOrNull { "cover-image" in it.getAttribute("properties").split(' ') }?.getAttribute("href"),
            items.firstOrNull { named.isNotEmpty() && (it.getAttribute("id") == named || it.getAttribute("href") == named) }?.getAttribute("href"),
            items.firstOrNull {
                it.getAttribute("media-type").startsWith("image/") &&
                    (it.getAttribute("id").contains("cover", true) || it.getAttribute("href").substringAfterLast('/').contains("cover", true))
            }?.getAttribute("href"),
            guide,
            firstPage?.getAttribute("href"),
        )
        return candidates.firstNotNullOfOrNull { href -> attempt { imageAt(z, resolve(opfPath, href)) } }
    }

    private fun imageAt(z: ZipFile, path: String): ByteArray? {
        image(z, path)?.let { return it }
        val page = read(z, path)?.takeIf { it.size < 1_000_000 }?.toString(Charsets.UTF_8) ?: return null
        val ref = IMAGE_REF.find(page)?.groupValues?.get(1) ?: return null
        return image(z, resolve(path, ref.replace("&amp;", "&")))
    }

    private fun namedCover(z: ZipFile): ByteArray? =
        z.entries().asSequence().map { it.name }.filter { IMAGE_NAME.matches(it) && it.substringAfterLast('/').contains("cover", true) }
            .sortedBy { it.length }.firstNotNullOfOrNull { image(z, it) }

    private fun image(z: ZipFile, path: String): ByteArray? = read(z, path)?.takeIf { isImage(it) }

    private fun read(z: ZipFile, path: String): ByteArray? {
        val entry = z.getEntry(path) ?: attempt { z.getEntry(java.net.URLDecoder.decode(path.replace("+", "%2B"), "UTF-8")) } ?: return null
        return if (entry.size > MAX_BYTES) null else z.getInputStream(entry).use { it.readBytes() }
    }

    /** Path inside the zip of [href], which is relative to the file at [from]. */
    private fun resolve(from: String, href: String): String {
        val parts = ArrayDeque(from.split('/').dropLast(1))
        for (p in href.substringBefore('#').split('/')) when (p) {
            "", "." -> Unit
            ".." -> parts.removeLastOrNull()
            else -> parts.addLast(p)
        }
        return parts.joinToString("/")
    }

    private fun xml(bytes: ByteArray): Document = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        try { isExpandEntityReferences = false } catch (_: Exception) { }
    }.newDocumentBuilder().parse(bytes.inputStream())

    private fun Document.children(local: String): List<Element> =
        getElementsByTagNameNS("*", local).let { n -> (0 until n.length).map { n.item(it) as Element } }

    private inline fun <T> attempt(block: () -> T?): T? = try { block() } catch (_: Exception) { null }
}
