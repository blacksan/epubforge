package com.epubforge.sync

import android.util.Log
import com.epubforge.App
import com.epubforge.data.Story
import kotlinx.coroutines.CancellationException
import java.io.File
import java.security.MessageDigest

/** One imported ebook as the file step sees it. [localSize] is null when the file isn't on this phone. */
data class BookEntry(val sha: String, val title: String, val deleted: Boolean, val ext: String, val localSize: Long?) {
    /** The name used in the sync storage: `<sha1>.<ext>`. */
    val remoteName: String get() = "$sha.$ext"
}

/** What the file step will do: uploads and downloads as (book, remote name), deletes as remote names. */
data class FilePlan(
    val uploads: List<Pair<BookEntry, String>>,
    val downloads: List<Pair<BookEntry, String>>,
    val deletes: List<String>,
)

object BookFilePlanner {
    private val SHA = Regex("[0-9a-fA-F]{8,64}")

    /** The fingerprint of an imported book (its url is `local:<sha1>`), or null for anything else. */
    fun shaOf(story: Story): String? =
        story.url.takeIf { story.isLocalBook && it.startsWith("local:") }?.removePrefix("local:")?.takeIf { SHA.matches(it) }

    fun extOf(localFile: String): String =
        localFile.substringAfterLast('.', "").lowercase().takeIf { it.isNotEmpty() && Regex("[a-z0-9]{1,8}").matches(it) } ?: "bin"

    fun plan(books: List<BookEntry>, remote: Map<String, Long>): FilePlan {
        val remoteBySha = remote.entries.groupBy { it.key.substringBeforeLast('.') }
        val live = books.filter { !it.deleted }
        val liveShas = live.map { it.sha }.toSet()
        val uploads = mutableListOf<Pair<BookEntry, String>>()
        val downloads = mutableListOf<Pair<BookEntry, String>>()
        val seen = HashSet<String>()
        for (b in live) {
            if (!seen.add(b.sha)) continue // never send or fetch the same file twice
            val here = remoteBySha[b.sha]
            val r = here?.firstOrNull { it.key == b.remoteName } ?: here?.firstOrNull()
            if (b.localSize != null) {
                // A size of -1 means the server doesn't say; treat the copy as good then.
                if (r == null || (r.value >= 0 && r.value != b.localSize)) uploads += b to b.remoteName
            } else if (r != null) {
                downloads += b to r.key
            }
        }
        val deleted = books.filter { it.deleted && it.sha !in liveShas }.map { it.sha }.toSet()
        val deletes = remote.keys.filter { it.substringBeforeLast('.') in deleted }
        return FilePlan(uploads, downloads, deletes)
    }
}

/** Keeps imported ebook files in step with the sync storage. Failures of single files become notes. */
class BookFileSync(private val app: App, private val backend: SyncBackend, private val progress: (String) -> Unit) {
    private val notes = mutableListOf<String>()

    private fun note(text: String) { notes += text }

    /** Runs the upload, download and delete steps. Returns short notes for the sync status; never throws (except cancellation). */
    suspend fun run(): List<String> {
        try {
            step()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FilesUnavailable) {
            note(e.message ?: SETUP_NOTE)
        } catch (e: Exception) {
            Log.w(TAG, "file step failed: ${e.message}", e)
            note("Ebook files weren't synced: ${e.message ?: e.javaClass.simpleName}")
        }
        return if (notes.size > 4) notes.take(4) + "…and ${notes.size - 4} more" else notes
    }

    private suspend fun step() {
        progress("Checking ebook files")
        val stories = app.db.stories().all().filter { BookFilePlanner.shaOf(it) != null }
        val byName = HashMap<String, Story>()
        val entries = stories.map { s ->
            val f = app.storage.bookFile(s)
            val e = BookEntry(BookFilePlanner.shaOf(s)!!, s.title, s.deleted, BookFilePlanner.extOf(s.localFile), f?.takeIf { it.isFile }?.length())
            byName[e.sha] = s
            e
        }
        val remote = backend.listFiles()
        val plan = BookFilePlanner.plan(entries, remote)
        if (plan.uploads.isEmpty() && plan.downloads.isEmpty() && plan.deletes.isEmpty()) return

        plan.uploads.forEachIndexed { i, (book, name) ->
            val story = byName[book.sha] ?: return@forEachIndexed
            val file = app.storage.bookFile(story) ?: return@forEachIndexed
            val size = book.localSize ?: 0
            if (!backend.canTake(size)) {
                note("${book.title} is too big for ${backend.label}'s free storage (over ${backend.maxFileBytes / (1024 * 1024)} MB); it stays on this phone")
                return@forEachIndexed
            }
            progress("Uploading ${book.title} (${i + 1} of ${plan.uploads.size})")
            try {
                backend.uploadFile(name, file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FilesUnavailable) {
                throw e
            } catch (e: SyncAuthError) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "upload of ${book.title} failed: ${e.message}", e)
                note("Couldn't upload ${book.title}: ${e.message ?: e.javaClass.simpleName}")
            }
        }

        var downloaded = 0
        plan.downloads.forEachIndexed { i, (book, name) ->
            val story = byName[book.sha] ?: return@forEachIndexed
            val dest = app.storage.bookFile(story) ?: return@forEachIndexed
            progress("Downloading ${book.title} (${i + 1} of ${plan.downloads.size})")
            try {
                backend.downloadFile(name, dest)
                if (sha1(dest) != book.sha.lowercase()) {
                    dest.delete()
                    throw java.io.IOException("the downloaded file didn't match")
                }
                downloaded++
            } catch (e: CancellationException) {
                throw e
            } catch (e: FilesUnavailable) {
                throw e
            } catch (e: SyncAuthError) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "download of ${book.title} failed: ${e.message}", e)
                note("Couldn't download ${book.title}: ${e.message ?: e.javaClass.simpleName}")
            }
        }
        // The book's chapter row shows "downloaded" once its file is here, which hides "Choose file".
        if (downloaded > 0) {
            app.repo.reconcileDownloads()
            app.books.fillMissingCovers()
        }

        for (name in plan.deletes) {
            progress("Removing $name from storage")
            try {
                backend.deleteFile(name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FilesUnavailable) {
                throw e
            } catch (e: SyncAuthError) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "delete of $name failed: ${e.message}", e)
            }
        }
    }

    private fun sha1(f: File): String {
        val d = MessageDigest.getInstance("SHA-1")
        f.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                d.update(buf, 0, n)
            }
        }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object { const val TAG = "EpubForgeSync" }
}
