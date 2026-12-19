package com.epubforge.transfer

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException

/** The sender's code was not used before it ran out. */
class TransferExpiredException : IOException("The code expired")

/** None of the addresses in the code answered. */
class TransferUnreachableException : IOException("Can't reach the other phone")

/** Plain TCP between the two phones; [TransferCrypto] protects everything that goes over it. */
object TransferNet {
    const val CONNECT_TIMEOUT_MS = 4_000
    const val IO_TIMEOUT_MS = 60_000
    const val SESSION_TIMEOUT_MS = 10 * 60 * 1000L
    private const val AUTH_PREFIX = "EPF1 "
    private const val AUTH_MAX_LINE = 64

    /** Site-local IPv4 addresses of Wi-Fi and hotspot interfaces, wlan0 first, at most 3. */
    fun localAddresses(): List<String> {
        val found = ArrayList<Pair<String, String>>()
        try {
            for (ni in NetworkInterface.getNetworkInterfaces().toList()) {
                val n = ni.name.lowercase()
                if (!(n.startsWith("wlan") || n.startsWith("ap") || n.startsWith("swlan"))) continue
                if (!ni.isUp || ni.isLoopback) continue
                for (a in ni.inetAddresses.toList()) {
                    if (a is Inet4Address && a.isSiteLocalAddress) found += ni.name to a.hostAddress.orEmpty()
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return found.sortedWith(compareBy({ it.first != "wlan0" }, { it.first })).map { it.second }.filter { it.isNotEmpty() }.distinct().take(3)
    }

    /**
     * Waits on [server] for a client that knows [key] and sends it the transfer: [header], then whatever [body]
     * writes. Clients that fail the check are dropped. If a client leaves half-way, [onClientLeft] is called and the
     * server keeps waiting for another try. Returns after one complete transfer, throws [TransferExpiredException]
     * after [timeoutMs] without one.
     */
    suspend fun serve(
        server: ServerSocket,
        key: ByteArray,
        timeoutMs: Long,
        header: suspend () -> ByteArray,
        body: suspend (OutputStream) -> Unit,
        onClient: (Socket?) -> Unit = {},
        onSending: () -> Unit = {},
        onProgress: (Long) -> Unit = {},
        onClientLeft: () -> Unit = {},
    ) {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000
        server.soTimeout = 1000
        while (true) {
            currentCoroutineContext().ensureActive()
            if (System.nanoTime() > deadline) throw TransferExpiredException()
            val sock = try { server.accept() } catch (_: SocketTimeoutException) { continue }
            onClient(sock)
            try {
                sock.soTimeout = 10_000
                if (!authenticate(sock.getInputStream(), key)) continue
                sock.soTimeout = IO_TIMEOUT_MS
                onSending()
                try {
                    val out = TransferCrypto.Writer(sock.getOutputStream().buffered(65536), key, onProgress)
                    out.writeHeader(header())
                    body(out)
                    out.finish()
                    // Let the other side read to the end before the socket closes.
                    sock.shutdownOutput()
                    sock.soTimeout = 10_000
                    try { while (sock.getInputStream().read() >= 0) { /* drain */ } } catch (_: IOException) { }
                    return
                } catch (e: IOException) {
                    onClientLeft()
                }
            } catch (_: IOException) {
                // A client that dropped during the check; keep waiting.
            } finally {
                onClient(null)
                try { sock.close() } catch (_: IOException) { }
            }
        }
    }

    private fun authenticate(input: InputStream, key: ByteArray): Boolean {
        val line = StringBuilder()
        while (line.length <= AUTH_MAX_LINE) {
            val c = input.read()
            if (c < 0) return false
            if (c == '\n'.code) {
                val s = line.toString()
                return s.startsWith(AUTH_PREFIX) && TransferCrypto.tokenMatches(key, s.substring(AUTH_PREFIX.length))
            }
            line.append(c.toChar())
        }
        return false
    }

    /** Tries each host in turn (4 s each) and sends the authentication line. Throws [TransferUnreachableException]. */
    fun connect(hosts: List<String>, port: Int, key: ByteArray): Socket {
        for (h in hosts) {
            val s = Socket()
            try {
                s.connect(InetSocketAddress(h, port), CONNECT_TIMEOUT_MS)
                s.soTimeout = IO_TIMEOUT_MS
                s.tcpNoDelay = true
                s.getOutputStream().apply {
                    write((AUTH_PREFIX + TransferCrypto.authToken(key) + "\n").toByteArray(Charsets.US_ASCII))
                    flush()
                }
                return s
            } catch (_: IOException) {
                try { s.close() } catch (_: IOException) { }
            }
        }
        throw TransferUnreachableException()
    }
}
