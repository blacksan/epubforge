package com.epubforge.transfer

import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Why a transfer stream was rejected. */
enum class StreamFault {
    /** A frame failed its AES-GCM check: wrong key, changed bytes, or frames out of order. */
    Tampered,
    /** The stream ended before the end frame (or in the middle of a frame). */
    Truncated,
}

class TransferStreamException(val fault: StreamFault, message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Wire format of a move-to-a-new-phone transfer, after the one-line authentication.
 *
 * A stream is a series of frames: `[int32 big-endian ciphertext length][AES-256-GCM ciphertext + 16-byte tag]`.
 * The nonce is 4 zero bytes plus the 8-byte big-endian frame counter (0, 1, 2, ...); it is not sent, both sides count.
 * The 1-byte associated data tells the frame's kind: 0 header (always frame 0), 1 data, 2 end (empty plaintext).
 * A reader rejects a stream that stops before the end frame.
 */
object TransferCrypto {
    const val AAD_HEADER = 0
    const val AAD_DATA = 1
    const val AAD_END = 2

    const val KEY_BYTES = 32
    const val MAX_DATA = 64 * 1024
    const val MAX_HEADER = 256 * 1024
    private const val TAG_BYTES = 16
    private const val AUTH_LABEL = "epubforge-transfer-auth-v1"
    private val EMPTY = ByteArray(0)

    fun newKey(): ByteArray = ByteArray(KEY_BYTES).also { SecureRandom().nextBytes(it) }

    /** First 16 bytes of HMAC-SHA256(key, label), hex-encoded: what the client proves it knows the key with. */
    fun authToken(key: ByteArray): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        val tag = mac.doFinal(AUTH_LABEL.toByteArray(Charsets.US_ASCII))
        return tag.copyOf(16).joinToString("") { "%02x".format(it) }
    }

    /** Compares in constant time. */
    fun tokenMatches(key: ByteArray, candidate: String): Boolean =
        MessageDigest.isEqual(authToken(key).toByteArray(Charsets.US_ASCII), candidate.toByteArray(Charsets.US_ASCII))

    private fun cipher(mode: Int, key: ByteArray, counter: Long, aad: Int): Cipher {
        val nonce = ByteBuffer.allocate(12).putInt(0).putLong(counter).array()
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BYTES * 8, nonce))
        c.updateAAD(byteArrayOf(aad.toByte()))
        return c
    }

    internal fun seal(key: ByteArray, counter: Long, aad: Int, data: ByteArray, off: Int, len: Int): ByteArray =
        cipher(Cipher.ENCRYPT_MODE, key, counter, aad).doFinal(data, off, len)

    /** Returns the plaintext, or null if the frame doesn't verify under this counter and kind. */
    internal fun open(key: ByteArray, counter: Long, aad: Int, frame: ByteArray): ByteArray? = try {
        cipher(Cipher.DECRYPT_MODE, key, counter, aad).doFinal(frame)
    } catch (_: GeneralSecurityException) {
        null
    }

    /**
     * Writes frames to [out]: [writeHeader] once, then any amount of bytes through [write] (cut into 64 KiB data
     * frames), then [finish]. [close] sends what is buffered but not the end frame and leaves [out] open, so a
     * stream that failed half-way reads as truncated on the other side. A zip writer can close this stream safely.
     */
    class Writer(private val out: OutputStream, private val key: ByteArray, private val onProgress: ((Long) -> Unit)? = null) : OutputStream() {
        private val buf = ByteArray(MAX_DATA)
        private var n = 0
        private var counter = 0L
        private var finished = false

        /** Plaintext data bytes sent so far (the header is not counted). */
        var dataBytes = 0L
            private set

        fun writeHeader(header: ByteArray) {
            check(counter == 0L) { "The header is the first frame" }
            require(header.size <= MAX_HEADER) { "Header too large" }
            frame(AAD_HEADER, header, 0, header.size)
        }

        override fun write(b: Int) {
            check(!finished) { "Stream already finished" }
            buf[n++] = b.toByte()
            if (n == buf.size) flushData()
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            check(!finished) { "Stream already finished" }
            var o = off
            var left = len
            while (left > 0) {
                val k = minOf(left, buf.size - n)
                System.arraycopy(b, o, buf, n, k)
                n += k; o += k; left -= k
                if (n == buf.size) flushData()
            }
        }

        private fun flushData() {
            if (n == 0) return
            frame(AAD_DATA, buf, 0, n)
            dataBytes += n
            n = 0
            onProgress?.invoke(dataBytes)
        }

        private fun frame(aad: Int, data: ByteArray, off: Int, len: Int) {
            val sealed = seal(key, counter++, aad, data, off, len)
            out.write(ByteBuffer.allocate(4).putInt(sealed.size).array())
            out.write(sealed)
        }

        /** Sends the buffered bytes and the end frame. */
        fun finish() {
            if (finished) return
            flushData()
            frame(AAD_END, EMPTY, 0, 0)
            out.flush()
            finished = true
        }

        override fun flush() { out.flush() }

        override fun close() {
            if (!finished) flushData()
            out.flush()
        }
    }

    /**
     * Reads frames from [input]: [readHeader] first, then the data bytes through [read]. [read] returns -1 only
     * after a valid end frame; anything else throws [TransferStreamException]. [close] closes [input].
     */
    class Reader(private val input: InputStream, private val key: ByteArray) : InputStream() {
        private var counter = 0L
        private var cur = EMPTY
        private var pos = 0
        private var ended = false

        /** Frames read so far; 0 means nothing at all arrived (the other side hung up or the code had expired). */
        val framesRead: Long get() = counter

        fun readHeader(): ByteArray {
            check(counter == 0L) { "The header is the first frame" }
            val frame = readRaw(MAX_HEADER)
            val plain = open(key, 0, AAD_HEADER, frame) ?: throw TransferStreamException(StreamFault.Tampered, "The first frame did not verify")
            counter = 1
            return plain
        }

        private fun readRaw(maxPlain: Int): ByteArray {
            val lenBytes = ByteArray(4)
            readFully(lenBytes)
            val len = ByteBuffer.wrap(lenBytes).int
            if (len < TAG_BYTES || len > maxPlain + TAG_BYTES) throw TransferStreamException(StreamFault.Tampered, "Bad frame length $len")
            val frame = ByteArray(len)
            readFully(frame)
            return frame
        }

        private fun readFully(b: ByteArray) {
            var got = 0
            while (got < b.size) {
                val r = input.read(b, got, b.size - got)
                if (r < 0) throw TransferStreamException(StreamFault.Truncated, "The stream ended early", EOFException())
                got += r
            }
        }

        private fun nextFrame() {
            check(counter > 0L) { "Call readHeader first" }
            val frame = readRaw(MAX_DATA)
            val data = open(key, counter, AAD_DATA, frame)
            if (data != null) {
                counter++
                cur = data
                pos = 0
                return
            }
            val end = open(key, counter, AAD_END, frame)
            if (end != null && end.isEmpty()) {
                counter++
                ended = true
                return
            }
            throw TransferStreamException(StreamFault.Tampered, "A frame did not verify")
        }

        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xff
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            while (pos >= cur.size) {
                if (ended) return -1
                nextFrame()
            }
            val k = minOf(len, cur.size - pos)
            System.arraycopy(cur, pos, b, off, k)
            pos += k
            return k
        }

        override fun close() { input.close() }
    }
}
