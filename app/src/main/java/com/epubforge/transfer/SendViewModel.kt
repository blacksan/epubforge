package com.epubforge.transfer

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.epubforge.App
import com.epubforge.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.ServerSocket
import java.net.Socket

sealed interface SendState {
    /** Not started, or stopped by the user. */
    data object Idle : SendState
    data object Preparing : SendState
    /** No Wi-Fi or hotspot address to offer. */
    data object NoNetwork : SendState
    /** The QR code is on screen, waiting for the other phone. */
    data class Waiting(val uri: String, val addresses: List<String>, val port: Int, val retryNote: Boolean = false) : SendState
    data class Sending(val bytes: Long) : SendState
    data class Done(val bytes: Long) : SendState
    data class Failed(val message: String) : SendState
}

/** Runs the sending side: opens the server, shows the code, streams the backup. Survives rotation; closes in [onCleared]. */
class SendViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<App>()
    private val _state = MutableStateFlow<SendState>(SendState.Idle)
    val state: StateFlow<SendState> = _state.asStateFlow()

    private var job: Job? = null
    @Volatile private var server: ServerSocket? = null
    @Volatile private var client: Socket? = null

    /** Starts (or restarts, for the retry button) unless a session is already running. */
    fun start() {
        if (job?.isActive == true && _state.value !is SendState.NoNetwork) return
        job?.cancel()
        _state.value = SendState.Preparing
        job = viewModelScope.launch(Dispatchers.IO) { run() }
    }

    fun stop() {
        job?.cancel()
        job = null
        closeSockets()
        _state.value = SendState.Idle
    }

    private suspend fun run() {
        val addresses = TransferNet.localAddresses()
        if (addresses.isEmpty()) {
            _state.value = SendState.NoNetwork
            return
        }
        val key = TransferCrypto.newKey()
        val device = Build.MODEL.orEmpty().ifBlank { "Android phone" }
        try {
            ServerSocket(0).use { ss ->
                server = ss
                val waiting = SendState.Waiting(TransferPayload(addresses, ss.localPort, key, device).toUri(), addresses, ss.localPort)
                _state.value = waiting
                var sent = 0L
                TransferNet.serve(
                    server = ss, key = key, timeoutMs = TransferNet.SESSION_TIMEOUT_MS,
                    header = {
                        TransferHeader(
                            device = device, appVersion = BuildConfig.VERSION_NAME,
                            settings = app.settings.awaitLoaded().toTransfer(),
                            secrets = app.secrets.exportAll(),
                            readerPrefs = readReaderPrefs(app),
                        ).encode()
                    },
                    body = { out -> app.backups.create(out, true) },
                    onClient = { client = it },
                    onSending = { _state.value = SendState.Sending(0) },
                    onProgress = { sent = it; _state.value = SendState.Sending(it) },
                    onClientLeft = { _state.value = waiting.copy(retryNote = true) },
                )
                _state.value = SendState.Done(sent)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TransferExpiredException) {
            _state.value = SendState.Failed("This code has expired. Start again to show a new one.")
        } catch (e: Exception) {
            if (_state.value !is SendState.Idle) {
                _state.value = SendState.Failed("The transfer stopped: ${e.message ?: e.javaClass.simpleName}")
            }
        } finally {
            server = null
            client = null
        }
    }

    private fun closeSockets() {
        try { client?.close() } catch (_: Exception) { }
        try { server?.close() } catch (_: Exception) { }
    }

    override fun onCleared() {
        job?.cancel()
        closeSockets()
    }
}
