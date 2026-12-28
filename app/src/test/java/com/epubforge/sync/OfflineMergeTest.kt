package com.epubforge.sync

import com.epubforge.data.Chapter
import com.epubforge.data.Story
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineMergeTest {
    private fun local(updatedAt: Long, wantOffline: Boolean, downloadedAt: Long = 0, read: Boolean = false) = Chapter(
        storyId = "s", url = "u", title = "t", position = 0, fetchedAt = 0, read = read,
        downloadedAt = downloadedAt, updatedAt = updatedAt, wantOffline = wantOffline,
    )

    private fun remote(updatedAt: Long, offline: Boolean, read: Boolean = false) = SyncedChapter(
        storyId = "s", url = "u", title = "t", position = 0, fetchedAt = 0, read = read, progress = 0f,
        lastReadAt = 0, bookmark = false, removed = false, updatedAt = updatedAt, offline = offline,
    )

    @Test fun newerRemoteOfflineWins() {
        val merged = mergeChapter(local(1, false), remote(2, true))!!
        assertTrue(merged.wantOffline)
        assertEquals(2L, merged.updatedAt)
    }

    @Test fun newerRemoteCanClearOfflineWhenNothingIsDownloaded() {
        assertFalse(mergeChapter(local(1, true), remote(2, false))!!.wantOffline)
    }

    @Test fun olderRemoteChangesNothing() {
        assertNull(mergeChapter(local(5, false), remote(3, true)))
        assertNull(mergeChapter(local(5, false), remote(5, true)))
    }

    @Test fun downloadedChapterStaysWantedWhenSomeoneElseReadsIt() {
        // Another phone marked it read later and never saw the offline flag.
        val merged = mergeChapter(local(1, true, downloadedAt = 10), remote(2, false, read = true))!!
        assertTrue(merged.wantOffline)
        assertTrue(merged.read)
    }

    @Test fun oldManifestsWithoutTheFlagStillDecode() {
        val json = """{"storyId":"s","url":"u","title":"t","position":0,"fetchedAt":0,"read":true,"progress":1.0,
            "lastReadAt":0,"bookmark":false,"removed":false,"updatedAt":4}"""
        val c = SyncJson.decodeFromString(SyncedChapter.serializer(), json)
        assertFalse(c.offline)
        // And a newer manifest read by an older app: unknown keys are ignored.
        val withFlag = SyncJson.encodeToString(SyncedChapter.serializer(), c.copy(offline = true))
        assertTrue(withFlag.contains("\"offline\":true"))
        assertTrue(SyncJson.decodeFromString(SyncedChapter.serializer(), withFlag).offline)
    }

    // ---------- reading on several phones

    @Test fun savingAChapterOfflineDoesNotUndoReadingElsewhere() {
        // Read here at 5; another phone that never opened it saved it offline at 9.
        val here = local(5, false, read = true).copy(progress = 1f, lastReadAt = 5)
        val merged = mergeChapter(here, remote(9, true))!!
        assertTrue(merged.read)
        assertEquals(1f, merged.progress)
        assertTrue(merged.wantOffline)
        assertTrue(merged.updatedAt > 9)
        // The other way round: this phone saved it later, the reading comes from elsewhere.
        val there = remote(5, false, read = true).copy(progress = 1f, lastReadAt = 5)
        val taken = mergeChapter(local(9, true, downloadedAt = 9), there)!!
        assertTrue(taken.read)
        assertTrue(taken.wantOffline)
        assertTrue(taken.updatedAt > 9)
    }

    @Test fun markingUnreadStillWins() {
        assertFalse(mergeChapter(local(5, false, read = true), remote(9, false))!!.read)
        val opened = local(5, false, read = true).copy(lastReadAt = 5)
        assertFalse(mergeChapter(opened, remote(9, false).copy(lastReadAt = 5))!!.read)
        // Marked read here later than the other phone read half of it.
        assertNull(mergeChapter(local(9, false, read = true), remote(5, false).copy(lastReadAt = 5, progress = 0.5f)))
    }

    @Test fun anUnchangedLibraryIsNotSentAgain() {
        val s = Story(id = "s", url = "u", title = "t", addedAt = 0, updatedAt = 1)
        val a = SyncManifest(updatedAt = 1, stories = listOf(s, s.copy(id = "s2", url = "u2")), chapters = listOf(remote(1, false)))
        val b = a.copy(updatedAt = 9, stories = a.stories.reversed().map { it.copy(lastCheckedAt = 7, readerPosition = "0.5|x") })
        assertTrue(sameLibrary(a, b))
        assertFalse(sameLibrary(a, b.copy(chapters = listOf(remote(1, false).copy(progress = 0.2f)))))
        assertFalse(sameLibrary(a, b.copy(chapters = emptyList())))
    }

    // ---------- ebook file planning

    private fun book(sha: String, local: Long?, deleted: Boolean = false, ext: String = "epub") = BookEntry(sha, "Book $sha", deleted, ext, local)

    @Test fun plansUploadsDownloadsAndDeletes() {
        val books = listOf(
            book("aaaaaaaa", 100),                  // here, not remote -> upload
            book("bbbbbbbb", 100),                  // here, same size remote -> nothing
            book("cccccccc", 100),                  // here, other size remote -> upload
            book("dddddddd", null),                 // not here, remote -> download
            book("eeeeeeee", null),                 // not here, not remote -> nothing
            book("ffffffff", 100, deleted = true),  // tombstoned -> delete remote
        )
        val remote = mapOf("bbbbbbbb.epub" to 100L, "cccccccc.epub" to 90L, "dddddddd.pdf" to 5L, "ffffffff.epub" to 100L, "stray.epub" to 1L)
        val plan = BookFilePlanner.plan(books, remote)
        assertEquals(listOf("aaaaaaaa.epub", "cccccccc.epub"), plan.uploads.map { it.second })
        assertEquals(listOf("dddddddd.pdf"), plan.downloads.map { it.second })
        assertEquals(listOf("ffffffff.epub"), plan.deletes)
    }

    @Test fun unknownRemoteSizeCountsAsPresent() {
        val plan = BookFilePlanner.plan(listOf(book("aaaaaaaa", 100)), mapOf("aaaaaaaa.epub" to -1L))
        assertTrue(plan.uploads.isEmpty())
    }

    @Test fun aRevivedBookIsNotDeleted() {
        val plan = BookFilePlanner.plan(listOf(book("aaaaaaaa", 5, deleted = true), book("aaaaaaaa", 5)), mapOf("aaaaaaaa.epub" to 5L))
        assertTrue(plan.deletes.isEmpty())
    }

    @Test fun onlyImportedBooksHaveAFingerprint() {
        fun story(url: String, file: String) = Story(id = "i", url = url, title = "t", addedAt = 0, updatedAt = 0, localFile = file)
        assertEquals("0123456789abcdef0123456789abcdef01234567", BookFilePlanner.shaOf(story("local:0123456789abcdef0123456789abcdef01234567", "x.epub")))
        assertNull(BookFilePlanner.shaOf(story("https://example.com/a", "")))
        assertNull(BookFilePlanner.shaOf(story("local:../evil", "x.epub")))
        assertEquals("epub", BookFilePlanner.extOf("My Book.EPUB"))
        assertEquals("bin", BookFilePlanner.extOf("noext"))
    }

    @Test fun parsesWebDavListings() {
        val xml = """<?xml version="1.0" encoding="utf-8"?>
            <D:multistatus xmlns:D="DAV:">
              <D:response><D:href>/dav/EpubForge/books/</D:href><D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat></D:response>
              <D:response><D:href>http://host/dav/EpubForge/books/abc%20d.epub</D:href><D:propstat><D:prop><D:getcontentlength>1234</D:getcontentlength></D:prop></D:propstat></D:response>
              <D:response><D:href>/dav/EpubForge/books/nolen.pdf</D:href><D:propstat><D:prop/></D:propstat></D:response>
            </D:multistatus>"""
        assertEquals(mapOf("abc d.epub" to 1234L, "nolen.pdf" to -1L), parseListing(xml))
        assertTrue(parseListing("").isEmpty())
    }
}
