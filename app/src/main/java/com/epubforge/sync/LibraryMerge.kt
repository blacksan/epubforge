package com.epubforge.sync

import androidx.room.withTransaction
import com.epubforge.App
import com.epubforge.data.Chapter
import com.epubforge.data.HistoryEntry
import com.epubforge.data.Story
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Everything that follows you between devices: the library, chapter lists with read state, and
 * reading history. Downloaded chapter files stay per device (like Mihon), but a chapter's [SyncedChapter.offline]
 * flag follows you, so other phones download it from the site too. Imported ebook files travel separately,
 * as files in the sync storage.
 */
@Serializable
data class SyncManifest(
    val version: Int = 2,
    val updatedAt: Long = 0,
    val stories: List<Story> = emptyList(),
    val chapters: List<SyncedChapter> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
)

@Serializable
data class SyncedChapter(
    val storyId: String,
    val url: String,
    val title: String,
    val position: Int,
    val fetchedAt: Long,
    val read: Boolean,
    val progress: Float,
    val lastReadAt: Long,
    val bookmark: Boolean,
    val removed: Boolean,
    val updatedAt: Long,
    /** The user wants this chapter saved for offline reading. Older versions don't send it (false). */
    val offline: Boolean = false,
)

val SyncJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/**
 * The local chapter after merging [rc] into [lc], or null if nothing changes. The newest change wins for the
 * read state and for [Chapter.wantOffline]; one exception: a chapter that is downloaded on this phone stays
 * wanted, so someone reading it elsewhere (which bumps the row's time) can't switch off its offline copy here.
 * Deleting the download on this phone is what clears the flag.
 */
fun mergeChapter(lc: Chapter, rc: SyncedChapter): Chapter? {
    // Saving a chapter offline also counts as a change. If one side has read the chapter and the other never
    // opened it, the reading is kept whichever change is newer; the bumped time carries it to every phone.
    val rcRead = rc.lastReadAt > 0
    val lcRead = lc.lastReadAt > 0
    if (rcRead && !lcRead && !lc.read && rc.updatedAt <= lc.updatedAt) return lc.copy(
        read = rc.read, progress = rc.progress, lastReadAt = rc.lastReadAt, updatedAt = lc.updatedAt + 1,
    )
    if (rc.updatedAt <= lc.updatedAt) return null
    if (lcRead && !rcRead && !rc.read) return lc.copy(
        bookmark = rc.bookmark, updatedAt = rc.updatedAt + 1, wantOffline = rc.offline || lc.downloaded,
    )
    return lc.copy(
        read = rc.read, progress = rc.progress, lastReadAt = maxOf(lc.lastReadAt, rc.lastReadAt),
        bookmark = rc.bookmark, updatedAt = rc.updatedAt,
        wantOffline = rc.offline || lc.downloaded,
    )
}

/**
 * True when [a] and [b] would leave other phones with the same library. Ignores what belongs to one phone
 * (last check, exact page of an ebook) and the order of the lists.
 */
fun sameLibrary(a: SyncManifest, b: SyncManifest): Boolean {
    fun SyncManifest.plain() = Triple(
        stories.map { it.copy(lastCheckedAt = 0, readerPosition = "") }.toSet(), chapters.toSet(), history.toSet(),
    )
    return a.version == b.version && a.stories.size == b.stories.size && a.chapters.size == b.chapters.size &&
        a.history.size == b.history.size && a.plain() == b.plain()
}

/** What a merge did: [arrived] stories (for covers), stories [readElsewhere] (id to time), and the [remote] library with local ids. */
class MergeResult(val arrived: List<Story>, val readElsewhere: Map<String, Long>, val remote: SyncManifest)

/** Merges a manifest into the local database. Newest change wins for each story and chapter. */
class LibraryMerge(private val app: App) {

    suspend fun snapshot(): SyncManifest {
        val db = app.db
        return SyncManifest(
            updatedAt = System.currentTimeMillis(),
            stories = db.stories().all(),
            chapters = db.chapters().all().map {
                SyncedChapter(it.storyId, it.url, it.title, it.position, it.fetchedAt, it.read, it.progress, it.lastReadAt, it.bookmark, it.removed, it.updatedAt, it.wantOffline)
            },
            history = db.history().all(),
        )
    }

    /**
     * The same story added separately on two devices gets two ids but has one URL. Maps the
     * incoming ids onto the local ones so read progress and files line up.
     */
    suspend fun idMap(remote: SyncManifest): Map<String, String> {
        val byUrl = app.db.stories().all().associateBy { it.url }
        return remote.stories.mapNotNull { r -> byUrl[r.url]?.takeIf { it.id != r.id }?.let { r.id to it.id } }.toMap()
    }

    private fun SyncManifest.remapped(map: Map<String, String>): SyncManifest = if (map.isEmpty()) this else copy(
        stories = stories.map { it.copy(id = map[it.id] ?: it.id) },
        chapters = chapters.map { it.copy(storyId = map[it.storyId] ?: it.storyId) },
        history = history.map { it.copy(storyId = map[it.storyId] ?: it.storyId) },
    )

    /** Applies [incoming] locally, all at once: a page turned meanwhile is saved before or after it, never lost in between. */
    suspend fun apply(incoming: SyncManifest): MergeResult = app.db.withTransaction {
        val db = app.db
        val remote = incoming.remapped(idMap(incoming))
        val localStories = db.stories().all().associateBy { it.id }
        val changed = mutableListOf<Story>()
        for (r in remote.stories) {
            val l = localStories[r.id]
            if (l != null && r.updatedAt <= l.updatedAt) continue
            db.stories().upsert(r.copy(lastCheckedAt = l?.lastCheckedAt ?: 0, readerPosition = l?.readerPosition ?: r.readerPosition))
            if (r.deleted) {
                app.storage.deleteStoryFiles(r.id)
                db.chapters().clearAllDownloaded(r.id)
                db.queue().removeStory(r.id)
            } else {
                changed += r
            }
        }

        val localChapters = db.chapters().all().associateBy { it.storyId + "|" + it.url }
        val known = db.stories().all().associateBy { it.id }
        val toWrite = mutableListOf<Chapter>()
        for (rc in remote.chapters) {
            if (known[rc.storyId] == null) continue
            val lc = localChapters[rc.storyId + "|" + rc.url]
            if (lc == null) {
                toWrite += Chapter(
                    storyId = rc.storyId, url = rc.url, title = rc.title, position = rc.position, fetchedAt = rc.fetchedAt,
                    read = rc.read, progress = rc.progress, lastReadAt = rc.lastReadAt, bookmark = rc.bookmark,
                    removed = rc.removed, updatedAt = rc.updatedAt, wantOffline = rc.offline,
                )
            } else {
                mergeChapter(lc, rc)?.let { toWrite += it }
            }
        }
        if (toWrite.isNotEmpty()) db.chapters().upsertAll(toWrite)

        val localHistory = db.history().all().associateBy { it.storyId }
        val readElsewhere = mutableMapOf<String, Long>()
        for (h in remote.history) {
            val l = localHistory[h.storyId]
            if ((l == null || h.readAt > l.readAt) && known[h.storyId]?.deleted == false) {
                db.history().upsert(h)
                readElsewhere[h.storyId] = h.readAt
            }
        }
        MergeResult(changed, readElsewhere, remote)
    }

    /** Fetch covers for stories that arrived from elsewhere (best effort). */
    suspend fun fetchMissingCovers(stories: List<Story>) {
        stories.filter { !it.deleted && !app.storage.coverFile(it.id).exists() }.forEach {
            try { app.repo.downloadCover(it) } catch (_: Exception) { }
        }
    }

    /**
     * Queues the chapters that should be on this phone (another phone saved them) but aren't. Does nothing when
     * the setting is off or the network isn't allowed right now; the next sync tries again. From a background
     * sync the download service may not be allowed to start, so the chapters just wait in the persisted queue.
     * Returns how many chapters were queued.
     */
    suspend fun queueOfflineChapters(): Int {
        if (!app.settings.current.syncDownloadChapters) return 0
        val missing = app.db.chapters().wantedButMissing()
        if (missing.isEmpty()) return 0
        for ((storyId, list) in missing.groupBy { it.storyId }) {
            app.downloads.enqueue(storyId, list.map { it.url }, fromSync = true)
        }
        return missing.size
    }
}
