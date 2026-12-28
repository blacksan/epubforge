package com.epubforge.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BookCoversTest {
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)
    private val jpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 9, 9)

    private fun zip(vararg files: Pair<String, ByteArray>): File = File.createTempFile("book", ".zip").apply {
        deleteOnExit()
        ZipOutputStream(outputStream()).use { z -> files.forEach { (n, b) -> z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() } }
    }

    private fun epub(opf: String, vararg files: Pair<String, ByteArray>) = zip(
        "META-INF/container.xml" to """<container xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf"/></rootfiles></container>""".toByteArray(),
        "OEBPS/content.opf" to """<package xmlns="http://www.idpf.org/2007/opf">$opf</package>""".toByteArray(),
        *files,
    )

    @Test fun epub3CoverImage() = assertArrayEquals(png, BookCovers.epub(epub(
        """<manifest><item id="a" href="images/my%20art.png" media-type="image/png" properties="cover-image"/></manifest>""",
        "OEBPS/images/my art.png" to png,
    )))

    @Test fun epub2MetaCover() = assertArrayEquals(jpg, BookCovers.epub(epub(
        """<metadata><meta name="cover" content="i1"/></metadata><manifest><item id="i1" href="../art/a.jpg" media-type="image/jpeg"/></manifest>""",
        "art/a.jpg" to jpg,
    )))

    @Test fun coverPointsAtAPage() = assertArrayEquals(jpg, BookCovers.epub(epub(
        """<metadata><meta name="cover" content="cover"/></metadata><manifest><item id="cover" href="text/c.xhtml" media-type="application/xhtml+xml"/></manifest>""",
        "OEBPS/text/c.xhtml" to """<html><body><svg><image width="6" xlink:href="../img/1.jpg"/></svg></body></html>""".toByteArray(),
        "OEBPS/img/1.jpg" to jpg,
    )))

    @Test fun nothingDeclaredUsesFirstPage() = assertArrayEquals(png, BookCovers.epub(epub(
        """<manifest><item id="p1" href="p1.html" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="p1"/></spine>""",
        "OEBPS/p1.html" to """<html><body><img alt="x" src="x.png"/></body></html>""".toByteArray(),
        "OEBPS/x.png" to png,
    )))

    @Test fun brokenPackageFallsBackToFileName() = assertArrayEquals(jpg, BookCovers.epub(epub("<oops", "OEBPS/Images/Cover.jpeg" to jpg)))

    @Test fun textOnlyBookHasNone() = assertNull(BookCovers.epub(epub(
        """<manifest><item id="p1" href="p1.html" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="p1"/></spine>""",
        "OEBPS/p1.html" to "<html><body><p>Hi</p></body></html>".toByteArray(),
    )))

    @Test fun comicUsesFirstPage() = assertArrayEquals(png, BookCovers.cbz(zip("b/02.jpg" to jpg, "b/01.png" to png)))

    @Test fun mobiCoverRecord() {
        // Records: 0 = headers, 1 = text, 2 and 3 = images; EXTH 201 says the cover is image number 1.
        val head = ByteArrayOutputStream().also { o ->
            DataOutputStream(o).apply {
                write(ByteArray(16)); writeBytes("MOBI"); writeInt(232)
                write(ByteArray(108 - 24)); writeInt(2)
                write(ByteArray(128 - 112)); writeInt(0x40)
                write(ByteArray(16 + 232 - 132))
                writeBytes("EXTH"); writeInt(12 + 11 + 12); writeInt(2)
                writeInt(100); writeInt(11); writeBytes("Bob")
                writeInt(201); writeInt(12); writeInt(1)
            }
        }.toByteArray()
        val records = listOf(head, "text".toByteArray(), png, jpg)
        val file = File.createTempFile("book", ".mobi").apply { deleteOnExit() }
        DataOutputStream(file.outputStream()).use { d ->
            d.write(ByteArray(76)); d.writeShort(records.size)
            var at = 78 + 8 * records.size
            records.forEach { d.writeInt(at); d.writeInt(0); at += it.size }
            records.forEach { d.write(it) }
        }
        assertArrayEquals(jpg, BookCovers.mobi(file))
        assertNull(BookCovers.mobi(zip("x" to png)))
    }
}
