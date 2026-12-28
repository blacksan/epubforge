package com.epubforge.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.epubforge.App
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

object SyncProvider {
    const val OFF = 0
    const val WEBDAV = 1
    const val SUPABASE = 2
    fun name(p: Int) = when (p) { WEBDAV -> "WebDAV"; SUPABASE -> "Supabase"; else -> "Off" }
}

sealed interface SyncState {
    data object Idle : SyncState
    /** [background]: nobody asked for this sync, so only the sync screen shows it. */
    data class Running(val message: String, val background: Boolean = false) : SyncState
    data class Error(val message: String) : SyncState
}

@Serializable
private data class StoredSession(val accessToken: String, val refreshToken: String, val expiresAt: Long, val userId: String, val email: String)

class SyncManager(private val app: App) {
    private val mutex = Mutex()
    private val _state = MutableStateFlow<SyncState>(SyncState.Idle)
    val state: StateFlow<SyncState> = _state.asStateFlow()
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS).readTimeout(2, TimeUnit.MINUTES).writeTimeout(2, TimeUnit.MINUTES)
        .build()
    private val merge = LibraryMerge(app)

    /** Something may have changed here since the last sync. True at first: the last run of the app may have left unsent changes. */
    @Volatile private var changed = true
    /** Syncs the user started and is waiting for. */
    private val asked = AtomicInteger()

    private val _checkingOnOpen = MutableStateFlow(false)
    /** The app was just opened and hasn't heard yet what other phones did. The reader holds back its own position until then. */
    val checkingOnOpen: StateFlow<Boolean> = _checkingOnOpen.asStateFlow()

    private val _readElsewhere = MutableStateFlow<Map<String, Long>>(emptyMap())
    /** Stories whose reading position just arrived from another phone, with the time it was read there. */
    val readElsewhere: StateFlow<Map<String, Long>> = _readElsewhere.asStateFlow()

    private fun running(message: String) { _state.value = SyncState.Running(message, background = asked.get() == 0) }

    val enabled: Boolean get() = app.settings.current.syncProvider != SyncProvider.OFF

    // ---------- Supabase session

    fun supabaseClient(url: String = app.settings.current.supabaseUrl, key: String = app.settings.current.supabaseKey) =
        SupabaseClient(http, url, key)

    fun storeSession(s: SupabaseSession?) {
        app.secrets.supabaseSession = s?.let {
            SyncJson.encodeToString(StoredSession.serializer(), StoredSession(it.accessToken, it.refreshToken, it.expiresAt, it.userId, it.email))
        } ?: ""
    }

    fun storedSession(): SupabaseSession? = app.secrets.supabaseSession.takeIf { it.isNotBlank() }?.let {
        try {
            val s = SyncJson.decodeFromString(StoredSession.serializer(), it)
            SupabaseSession(s.accessToken, s.refreshToken, s.expiresAt, s.userId, s.email)
        } catch (_: Exception) { null }
    }

    private suspend fun freshSession(): SupabaseSession {
        val s = storedSession() ?: throw SyncAuthError("Not signed in to Supabase.")
        if (System.currentTimeMillis() < s.expiresAt) return s
        val refreshed = try {
            supabaseClient().refresh(s)
        } catch (e: SyncAuthError) {
            storeSession(null)
            throw SyncAuthError("Your Supabase sign-in expired. Sign in again.")
        }
        storeSession(refreshed)
        return refreshed
    }

    fun backend(): SyncBackend? {
        val s = app.settings.current
        return when (s.syncProvider) {
            SyncProvider.WEBDAV -> WebDavBackend(http, s.webdavUrl, s.webdavUser, app.secrets.webdavPassword)
            SyncProvider.SUPABASE -> SupabaseBackend(supabaseClient()) { freshSession() }
            else -> null
        }
    }

    // ---------- scheduling

    private fun constraints() = Constraints.Builder()
        .setRequiredNetworkType(if (app.settings.current.syncWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .build()

    private val automatic: Boolean get() = enabled && app.settings.current.autoSync

    /** Queue a background sync soon (after reading, adding or removing stories); the delay batches bursts of changes. */
    fun requestSync(delaySeconds: Long = 20) {
        changed = true
        if (automatic) app.scope.launch { enqueue(delaySeconds, onlyIfChanged = true) }
    }

    /** The reader was left: send the new position right away if the app is closing, otherwise in a moment. */
    fun requestSyncAfterReading() = requestSync(if (app.isForeground) 5 else 0)

    /**
     * The app went to the background: send what changed now, while the phone still has it in hand. If a sync is
     * running, the queued work waits for it, which also keeps Android from freezing the app halfway.
     */
    fun syncOnLeave() {
        if (automatic && (changed || mutex.isLocked)) app.scope.launch { enqueue(0, onlyIfChanged = true) }
    }

    /** The app came to the screen: fetch what other phones did, quietly. */
    suspend fun syncOnOpen() {
        val s = app.settings.current
        if (!automatic) return
        // Back within seconds (a file picker, a rotation, a glance at another app): nothing to fetch yet.
        if (!changed && System.currentTimeMillis() - s.lastSync in 0 until REOPEN_GAP_MS) return
        if (!networkAllowed()) return enqueue(0)
        android.util.Log.i(TAG, "app opened: checking other phones")
        _checkingOnOpen.value = true
        try {
            syncNow(background = true).onFailure { if (it !is SyncAuthError) enqueue(20) }
        } finally {
            _checkingOnOpen.value = false
        }
    }

    private val enqueueLock = Mutex()

    private suspend fun enqueue(delaySeconds: Long, onlyIfChanged: Boolean = false) = enqueueLock.withLock {
        val wm = WorkManager.getInstance(app)
        val states = wm.getWorkInfosForUniqueWorkFlow(WORK_NOW).first().map { it.state }
        val policy = when {
            WorkInfo.State.RUNNING !in states -> ExistingWorkPolicy.REPLACE
            // Another run already waits behind the running one; it will send this change too.
            WorkInfo.State.BLOCKED in states -> return@withLock
            // Never cancel a sync halfway: run again after it.
            else -> ExistingWorkPolicy.APPEND_OR_REPLACE
        }
        val work = OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(constraints())
            .setInputData(workDataOf(SyncWorker.ONLY_IF_CHANGED to onlyIfChanged))
        if (delaySeconds > 0) work.setInitialDelay(delaySeconds, TimeUnit.SECONDS)
        // Before Android 12 expedited work needs a notification; plain work starts promptly there anyway.
        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) work.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        wm.enqueueUniqueWork(WORK_NOW, policy, work.build())
        Unit
    }

    /** Ebook files and chapter downloads wait for Wi-Fi: sync again when the phone is on it. */
    private fun syncWhenOnWifi() {
        if (!automatic) return
        WorkManager.getInstance(app).enqueueUniqueWork(
            WORK_WIFI, ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()).build(),
        )
    }

    fun schedulePeriodic() {
        val wm = WorkManager.getInstance(app)
        if (!enabled || !app.settings.current.autoSync) {
            wm.cancelUniqueWork("sync-periodic")
            wm.cancelUniqueWork(WORK_WIFI)
            return
        }
        wm.enqueueUniquePeriodicWork(
            "sync-periodic", ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(
                    if (app.settings.current.syncWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED,
                ).setRequiresBatteryNotLow(true).build())
                .build(),
        )
    }

    // ---------- running

    /**
     * Syncs now, after any sync that's already running. [background] is for syncs nobody is watching;
     * [onlyIfChanged] skips it when an earlier sync already sent everything.
     */
    suspend fun syncNow(background: Boolean = false, onlyIfChanged: Boolean = false): Result<Unit> {
        if (background) return doSync(onlyIfChanged)
        asked.incrementAndGet()
        // A quiet sync already under way is now one the user waits for.
        _state.update { if (it is SyncState.Running) it.copy(background = false) else it }
        return try { doSync(onlyIfChanged) } finally { asked.decrementAndGet() }
    }

    private suspend fun doSync(onlyIfChanged: Boolean): Result<Unit> = mutex.withLock {
        if (onlyIfChanged && !changed) return@withLock Result.success(Unit)
        withContext(Dispatchers.IO) {
            val backend = backend() ?: return@withContext Result.success(Unit)
            try {
                running("Connecting to ${backend.label}")
                runSync(backend)
                val notes = afterMerge(backend)
                app.settings.update { it.copy(lastSync = System.currentTimeMillis(), lastSyncError = "", lastSyncNote = notes.joinToString("\n")) }
                _state.value = SyncState.Idle
                android.util.Log.i(TAG, "sync done with ${backend.label}")
                Result.success(Unit)
            } catch (e: CancellationException) {
                // Another sync replaced this one (or the app closed): not an error to show.
                changed = true
                _state.value = SyncState.Idle
                throw e
            } catch (e: Exception) {
                changed = true
                val msg = e.message ?: e.javaClass.simpleName
                android.util.Log.w(TAG, "sync failed: $msg", e)
                app.settings.update { it.copy(lastSyncError = msg) }
                _state.value = SyncState.Error(msg)
                Result.failure(e)
            }
        }
    }

    /** True when book files and chapter downloads may use the network now (the Wi-Fi-only setting). */
    fun transfersAllowed(): Boolean {
        if (!app.settings.current.syncFilesWifiOnly) return true
        return networkHas(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    /** True when the library itself may sync now: online, and on Wi-Fi if the user wants that. */
    private fun networkAllowed(): Boolean = networkHas(
        if (app.settings.current.syncWifiOnly) NetworkCapabilities.NET_CAPABILITY_NOT_METERED else NetworkCapabilities.NET_CAPABILITY_INTERNET,
    )

    private fun networkHas(capability: Int): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        return cm.getNetworkCapabilities(network)?.hasCapability(capability) == true
    }

    /**
     * After the library is merged: queue chapters other phones saved offline, then sync ebook files.
     * Nothing here fails the sync; problems come back as short notes for the status card.
     */
    private suspend fun afterMerge(backend: SyncBackend): List<String> {
        val s = app.settings.current
        if (!s.syncEbookFiles && !s.syncDownloadChapters) return emptyList()
        if (!transfersAllowed()) {
            syncWhenOnWifi()
            return listOf("Ebook files and chapter downloads wait for Wi-Fi")
        }
        if (s.syncDownloadChapters) {
            try {
                val n = merge.queueOfflineChapters()
                if (n > 0) android.util.Log.i(TAG, "queued $n chapters saved on other phones")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w(TAG, "queueing chapters failed: ${e.message}", e)
            }
        }
        if (!s.syncEbookFiles) return emptyList()
        return BookFileSync(app, backend) { running(it) }.run()
    }

    private suspend fun runSync(backend: SyncBackend) {
        repeat(4) { attempt ->
            running("Reading library")
            changed = false
            val remote = backend.read()
            val manifest = remote?.text?.takeIf { it.isNotBlank() }?.let {
                try { SyncJson.decodeFromString(SyncManifest.serializer(), it) } catch (_: Exception) { null }
            }
            running("Merging")
            val merged = manifest?.let { merge.apply(it) }
            if (merged != null && merged.readElsewhere.isNotEmpty()) _readElsewhere.update { it + merged.readElsewhere }
            _checkingOnOpen.value = false
            running("Saving")
            val mine = merge.snapshot()
            try {
                // Opening the app often brings nothing new: don't upload the same library again.
                if (merged == null || !sameLibrary(merged.remote, mine)) {
                    backend.write(SyncJson.encodeToString(SyncManifest.serializer(), mine), remote)
                    android.util.Log.i(TAG, "library sent")
                }
                merge.fetchMissingCovers(merged?.arrived.orEmpty())
                return
            } catch (e: SyncConflict) {
                if (attempt == 3) throw e
            }
        }
    }

    /** Verifies the current settings work, creating folders/rows if needed, then syncs. */
    suspend fun connect(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val b = backend() ?: return@withContext Result.success(Unit)
            android.util.Log.i(TAG, "connecting to ${b.label}")
            _state.value = SyncState.Running("Checking ${b.label}")
            b.check()
            _state.value = SyncState.Idle
            schedulePeriodic()
            syncNow()
        } catch (e: Exception) {
            android.util.Log.w(TAG, "connect failed: ${e.message}", e)
            _state.value = SyncState.Error(e.message ?: "Could not connect")
            Result.failure(e)
        }
    }

    /** Stops syncing but keeps the saved login, so choosing the provider again is one tap. */
    suspend fun turnOff() {
        WorkManager.getInstance(app).cancelUniqueWork("sync-periodic")
        WorkManager.getInstance(app).cancelUniqueWork(WORK_NOW)
        WorkManager.getInstance(app).cancelUniqueWork(WORK_WIFI)
        app.settings.update { it.copy(syncProvider = SyncProvider.OFF, lastSyncError = "", lastSyncNote = "") }
        _state.value = SyncState.Idle
    }

    /** Deletes the saved login of one provider (signing out of Supabase on the server, if it answers). */
    suspend fun forget(provider: Int) {
        if (app.settings.current.syncProvider == provider) turnOff()
        when (provider) {
            SyncProvider.WEBDAV -> {
                app.secrets.webdavPassword = ""
                app.settings.update { it.copy(webdavUrl = "", webdavUser = "") }
            }
            SyncProvider.SUPABASE -> {
                storedSession()?.let { s ->
                    withContext(Dispatchers.IO) { try { supabaseClient().signOut(s) } catch (_: Exception) { } }
                }
                storeSession(null)
                app.settings.update { it.copy(supabaseUrl = "", supabaseKey = "", supabaseEmail = "") }
            }
        }
        _state.value = SyncState.Idle
    }
}

private const val TAG = "EpubForgeSync"
private const val WORK_NOW = "sync-now"
private const val WORK_WIFI = "sync-on-wifi"
private const val REOPEN_GAP_MS = 3_000L

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object { const val ONLY_IF_CHANGED = "onlyIfChanged" }

    override suspend fun doWork(): Result {
        val app = applicationContext as App
        app.settings.awaitLoaded()
        if (!app.sync.enabled) return Result.success()
        return app.sync.syncNow(background = true, onlyIfChanged = inputData.getBoolean(ONLY_IF_CHANGED, false)).fold(
            onSuccess = { Result.success() },
            onFailure = { if (it is SyncAuthError) Result.failure() else Result.retry() },
        )
    }
}
