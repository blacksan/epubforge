package com.epubforge.transfer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.epubforge.App
import com.epubforge.sync.SyncProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.Socket
import java.net.SocketTimeoutException

sealed interface ReceiveState {
    data object Idle : ReceiveState
    /** A code was scanned; waiting for the user to agree. */
    data class Confirm(val device: String) : ReceiveState
    data class Connecting(val device: String) : ReceiveState
    /** [total] is -1 when the sender didn't say. */
    data class Receiving(val device: String, val bytes: Long, val total: Long) : ReceiveState
    data class Applying(val device: String) : ReceiveState
    data class Done(val device: String, val stories: Int) : ReceiveState
    data class Failed(val message: String) : ReceiveState
}

private class NewerVersionException : Exception()

object TransferMessages {
    const val UNREACHABLE = "Can't reach the other phone. Make sure both are on the same Wi-Fi."
    const val EXPIRED = "This code has expired. Show a new one on the other phone."
    const val INTERRUPTED = "The transfer was interrupted. Try again."
    const val MISMATCH = "The QR code didn't match. Show a new one."
    const val NOT_A_CODE = "That isn't an EpubForge transfer code. Show the code from Move to a new phone > Send on the other phone."
    const val NEWER = "The other phone has a newer version of EpubForge. Update this app and try again."
}

/** Runs the receiving side: connects, decrypts into a temp file, restores it, then applies settings and logins. */
class ReceiveViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<App>()
    private val _state = MutableStateFlow<ReceiveState>(ReceiveState.Idle)
    val state: StateFlow<ReceiveState> = _state.asStateFlow()

    private var payload: TransferPayload? = null
    private var job: Job? = null
    @Volatile private var socket: Socket? = null

    /** Called with the text of a scanned or opened code. */
    fun onCode(text: String) {
        if (job?.isActive == true) return
        val p = TransferPayload.parse(text)
        if (p == null) {
            _state.value = ReceiveState.Failed(TransferMessages.NOT_A_CODE)
            return
        }
        payload = p
        _state.value = ReceiveState.Confirm(p.deviceName)
    }

    fun reset() {
        job?.cancel()
        job = null
        try { socket?.close() } catch (_: Exception) { }
        payload = null
        _state.value = ReceiveState.Idle
    }

    /** The user agreed to copy everything. */
    fun confirm() {
        val p = payload ?: return
        if (_state.value !is ReceiveState.Confirm) return
        _state.value = ReceiveState.Connecting(p.deviceName)
        job = viewModelScope.launch(Dispatchers.IO) { receive(p) }
    }

    private suspend fun receive(p: TransferPayload) {
        val tmp = File.createTempFile("transfer", ".zip", app.cacheDir)
        var device = p.deviceName
        var reader: TransferCrypto.Reader? = null
        try {
            val sock = TransferNet.connect(p.hosts, p.port, p.key)
            socket = sock
            val rd = TransferCrypto.Reader(sock.getInputStream().buffered(65536), p.key)
            reader = rd
            val header = TransferHeader.decode(rd.readHeader())
            if (header.format > TRANSFER_FORMAT) throw NewerVersionException()
            device = header.device.ifBlank { device }

            _state.value = ReceiveState.Receiving(device, 0, header.totalBytes)
            var got = 0L
            tmp.outputStream().buffered(65536).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = rd.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    got += n
                    _state.value = ReceiveState.Receiving(device, got, header.totalBytes)
                }
            }
            try { sock.close() } catch (_: IOException) { }

            _state.value = ReceiveState.Applying(device)
            val result = tmp.inputStream().buffered(65536).use { app.backups.restore(it) }
            withContext(Dispatchers.IO) {
                app.settings.update { header.settings.applyTo(it) }
                writeReaderPrefs(app, header.readerPrefs)
                app.secrets.importAll(header.secrets)
            }
            // restore() already reconciled the downloaded files and asked for a sync, but that ran before the
            // sync login arrived; schedule again now that the provider is set.
            if (app.settings.current.syncProvider != SyncProvider.OFF) {
                app.sync.schedulePeriodic()
                app.sync.requestSync()
            }
            _state.value = ReceiveState.Done(device, result.stories)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TransferUnreachableException) {
            _state.value = ReceiveState.Failed(TransferMessages.UNREACHABLE)
        } catch (e: TransferStreamException) {
            _state.value = ReceiveState.Failed(
                when {
                    e.fault == StreamFault.Tampered -> TransferMessages.MISMATCH
                    // Nothing arrived at all: the other phone dropped us right after the check, i.e. the code is stale.
                    else -> if ((reader?.framesRead ?: 0L) > 0L) TransferMessages.INTERRUPTED else TransferMessages.EXPIRED
                },
            )
        } catch (e: SocketTimeoutException) {
            _state.value = ReceiveState.Failed(TransferMessages.INTERRUPTED)
        } catch (e: IOException) {
            _state.value = ReceiveState.Failed(TransferMessages.INTERRUPTED)
        } catch (e: NewerVersionException) {
            _state.value = ReceiveState.Failed(TransferMessages.NEWER)
        } catch (e: Exception) {
            _state.value = ReceiveState.Failed("Couldn't import: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            try { socket?.close() } catch (_: Exception) { }
            socket = null
            tmp.delete()
        }
    }

    override fun onCleared() {
        job?.cancel()
        try { socket?.close() } catch (_: Exception) { }
    }
}
