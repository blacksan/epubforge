package com.epubforge.transfer

import android.content.Context
import com.epubforge.data.AppSettings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val TransferJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

const val TRANSFER_FORMAT = 1
const val READER_PREFS_NAME = "reader2"

/**
 * The parts of [AppSettings] that make sense on another phone. Left out on purpose: the backup folder (an Android
 * folder grant that only exists on the old phone) and the backup schedule that depends on it, the last backup and
 * last sync times and errors, and the sync version counter. Fields are null when absent so an older sender still works.
 */
@Serializable
data class TransferSettings(
    val theme: Int? = null,
    val dynamicColor: Boolean? = null,
    val pureBlack: Boolean? = null,
    val defaultDelayMs: Int? = null,
    val royalRoadDelayMs: Int? = null,
    val maxRetries: Int? = null,
    val librarySort: Int? = null,
    val libraryList: Boolean? = null,
    val autoSync: Boolean? = null,
    val syncWifiOnly: Boolean? = null,
    val syncProvider: Int? = null,
    val syncEbookFiles: Boolean? = null,
    val syncDownloadChapters: Boolean? = null,
    val syncFilesWifiOnly: Boolean? = null,
    val webdavUrl: String? = null,
    val webdavUser: String? = null,
    val supabaseUrl: String? = null,
    val supabaseKey: String? = null,
    val supabaseEmail: String? = null,
    val includeImages: Boolean? = null,
    val includeAuthorNotes: Boolean? = null,
    val stopAfterFailures: Int? = null,
    val updateIntervalHours: Int? = null,
    val autoDownloadNew: Boolean? = null,
    val updateWifiOnly: Boolean? = null,
    val notifyNewChapters: Boolean? = null,
    val autoBackupKeep: Int? = null,
    val backupIncludeChapters: Boolean? = null,
    val checkUpdates: Boolean? = null,
)

fun AppSettings.toTransfer() = TransferSettings(
    theme = theme, dynamicColor = dynamicColor, pureBlack = pureBlack,
    defaultDelayMs = defaultDelayMs, royalRoadDelayMs = royalRoadDelayMs, maxRetries = maxRetries,
    librarySort = librarySort, libraryList = libraryList, autoSync = autoSync, syncWifiOnly = syncWifiOnly,
    syncEbookFiles = syncEbookFiles, syncDownloadChapters = syncDownloadChapters, syncFilesWifiOnly = syncFilesWifiOnly,
    syncProvider = syncProvider, webdavUrl = webdavUrl, webdavUser = webdavUser,
    supabaseUrl = supabaseUrl, supabaseKey = supabaseKey, supabaseEmail = supabaseEmail,
    includeImages = includeImages, includeAuthorNotes = includeAuthorNotes, stopAfterFailures = stopAfterFailures,
    updateIntervalHours = updateIntervalHours, autoDownloadNew = autoDownloadNew, updateWifiOnly = updateWifiOnly,
    notifyNewChapters = notifyNewChapters, autoBackupKeep = autoBackupKeep,
    backupIncludeChapters = backupIncludeChapters, checkUpdates = checkUpdates,
)

/** [base] with every field this transfer carries replaced; device-specific fields of [base] stay as they are. */
fun TransferSettings.applyTo(base: AppSettings) = base.copy(
    theme = theme ?: base.theme,
    dynamicColor = dynamicColor ?: base.dynamicColor,
    pureBlack = pureBlack ?: base.pureBlack,
    defaultDelayMs = defaultDelayMs ?: base.defaultDelayMs,
    royalRoadDelayMs = royalRoadDelayMs ?: base.royalRoadDelayMs,
    maxRetries = maxRetries ?: base.maxRetries,
    librarySort = librarySort ?: base.librarySort,
    libraryList = libraryList ?: base.libraryList,
    autoSync = autoSync ?: base.autoSync,
    syncWifiOnly = syncWifiOnly ?: base.syncWifiOnly,
    syncEbookFiles = syncEbookFiles ?: base.syncEbookFiles,
    syncDownloadChapters = syncDownloadChapters ?: base.syncDownloadChapters,
    syncFilesWifiOnly = syncFilesWifiOnly ?: base.syncFilesWifiOnly,
    syncProvider = syncProvider ?: base.syncProvider,
    webdavUrl = webdavUrl ?: base.webdavUrl,
    webdavUser = webdavUser ?: base.webdavUser,
    supabaseUrl = supabaseUrl ?: base.supabaseUrl,
    supabaseKey = supabaseKey ?: base.supabaseKey,
    supabaseEmail = supabaseEmail ?: base.supabaseEmail,
    includeImages = includeImages ?: base.includeImages,
    includeAuthorNotes = includeAuthorNotes ?: base.includeAuthorNotes,
    stopAfterFailures = stopAfterFailures ?: base.stopAfterFailures,
    updateIntervalHours = updateIntervalHours ?: base.updateIntervalHours,
    autoDownloadNew = autoDownloadNew ?: base.autoDownloadNew,
    updateWifiOnly = updateWifiOnly ?: base.updateWifiOnly,
    notifyNewChapters = notifyNewChapters ?: base.notifyNewChapters,
    autoBackupKeep = autoBackupKeep ?: base.autoBackupKeep,
    backupIncludeChapters = backupIncludeChapters ?: base.backupIncludeChapters,
    checkUpdates = checkUpdates ?: base.checkUpdates,
)

/** One reader preference with its type ("string", "boolean", "int", "long", "float"). */
@Serializable
data class PrefEntry(val key: String, val type: String, val value: String)

/** The first frame of a transfer. [totalBytes] is -1 when the sender can't tell the size in advance. */
@Serializable
data class TransferHeader(
    val format: Int = TRANSFER_FORMAT,
    val device: String = "",
    val appVersion: String = "",
    val totalBytes: Long = -1,
    val settings: TransferSettings = TransferSettings(),
    val secrets: Map<String, String> = emptyMap(),
    val readerPrefs: List<PrefEntry> = emptyList(),
) {
    fun encode(): ByteArray = TransferJson.encodeToString(serializer(), this).toByteArray(Charsets.UTF_8)

    companion object {
        fun decode(bytes: ByteArray): TransferHeader = TransferJson.decodeFromString(serializer(), bytes.toString(Charsets.UTF_8))
    }
}

/** Reads every entry of the reader's preferences, keeping its type. */
fun readReaderPrefs(context: Context): List<PrefEntry> =
    context.getSharedPreferences(READER_PREFS_NAME, Context.MODE_PRIVATE).all.mapNotNull { (k, v) ->
        when (v) {
            is String -> PrefEntry(k, "string", v)
            is Boolean -> PrefEntry(k, "boolean", v.toString())
            is Int -> PrefEntry(k, "int", v.toString())
            is Long -> PrefEntry(k, "long", v.toString())
            is Float -> PrefEntry(k, "float", v.toString())
            else -> null
        }
    }

/** Writes [entries] into the reader's preferences, replacing entries of the same name. */
fun writeReaderPrefs(context: Context, entries: List<PrefEntry>) {
    val e = context.getSharedPreferences(READER_PREFS_NAME, Context.MODE_PRIVATE).edit()
    for (p in entries) {
        try {
            when (p.type) {
                "string" -> e.putString(p.key, p.value)
                "boolean" -> e.putBoolean(p.key, p.value.toBooleanStrict())
                "int" -> e.putInt(p.key, p.value.toInt())
                "long" -> e.putLong(p.key, p.value.toLong())
                "float" -> e.putFloat(p.key, p.value.toFloat())
            }
        } catch (_: IllegalArgumentException) {
            // A value that doesn't read back as its type is skipped; the reader falls back to its default.
        }
    }
    e.apply()
}
