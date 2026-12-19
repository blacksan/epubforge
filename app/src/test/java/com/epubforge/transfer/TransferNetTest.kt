package com.epubforge.transfer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.ServerSocket
import java.util.Random

/** The sender and receiver talk over a real loopback socket. */
class TransferNetTest {
    private val body = ByteArray(300_000).also { Random(3).nextBytes(it) }

    @Test fun fullTransferOverLoopback() = runBlocking {
        val key = TransferCrypto.newKey()
        ServerSocket(0).use { server ->
            var progress = 0L
            val sender = async(Dispatchers.IO) {
                TransferNet.serve(
                    server, key, 20_000,
                    header = { "hello".toByteArray() },
                    body = { it.write(body) },
                    onProgress = { progress = it },
                )
            }
            val received = async(Dispatchers.IO) {
                val sock = TransferNet.connect(listOf("127.0.0.1"), server.localPort, key)
                sock.use {
                    val r = TransferCrypto.Reader(it.getInputStream(), key)
                    val h = String(r.readHeader())
                    h to r.readBytes()
                }
            }
            val (h, data) = received.await()
            sender.await()
            assertEquals("hello", h)
            assertArrayEquals(body, data)
            assertEquals(body.size.toLong(), progress)
        }
    }

    @Test fun clientWithWrongKeyIsDroppedAndTheRightOneStillServed() = runBlocking {
        val key = TransferCrypto.newKey()
        ServerSocket(0).use { server ->
            val sender = async(Dispatchers.IO) {
                TransferNet.serve(server, key, 20_000, header = { "h".toByteArray() }, body = { it.write(body) })
            }
            val wrong = async(Dispatchers.IO) {
                val sock = TransferNet.connect(listOf("127.0.0.1"), server.localPort, TransferCrypto.newKey())
                sock.use {
                    try {
                        TransferCrypto.Reader(it.getInputStream(), key).readHeader()
                        fail("a client with the wrong key got data")
                    } catch (e: TransferStreamException) {
                        // Hung up on before any frame.
                        assertEquals(StreamFault.Truncated, e.fault)
                    }
                }
            }
            wrong.await()
            val ok = async(Dispatchers.IO) {
                TransferNet.connect(listOf("127.0.0.1"), server.localPort, key).use {
                    val r = TransferCrypto.Reader(it.getInputStream(), key)
                    r.readHeader()
                    r.readBytes().size
                }
            }
            assertEquals(body.size, ok.await())
            sender.await()
        }
    }

    @Test fun unusedCodeExpires() = runBlocking {
        ServerSocket(0).use { server ->
            try {
                TransferNet.serve(server, TransferCrypto.newKey(), 1_500, header = { ByteArray(0) }, body = { })
                fail("expected expiry")
            } catch (e: TransferExpiredException) {
                assertTrue(true)
            }
        }
    }

    @Test fun unreachableHostIsReported() {
        val port = ServerSocket(0).use { it.localPort } // closed again: nothing listens there
        try {
            TransferNet.connect(listOf("127.0.0.1"), port, TransferCrypto.newKey())
            fail("expected unreachable")
        } catch (e: TransferUnreachableException) {
            assertTrue(true)
        }
    }
}
