package com.epubforge.transfer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Random

class TransferCryptoTest {
    private val key = ByteArray(32) { it.toByte() }

    private fun payload(n: Int) = ByteArray(n).also { Random(7).nextBytes(it) }

    private fun encode(header: ByteArray, data: ByteArray, finish: Boolean = true): ByteArray {
        val raw = ByteArrayOutputStream()
        val w = TransferCrypto.Writer(raw, key)
        w.writeHeader(header)
        w.write(data)
        if (finish) w.finish() else w.close()
        return raw.toByteArray()
    }

    private fun decode(bytes: ByteArray, k: ByteArray = key): Pair<ByteArray, ByteArray> {
        val r = TransferCrypto.Reader(ByteArrayInputStream(bytes), k)
        val h = r.readHeader()
        return h to r.readBytes()
    }

    private fun assertFault(fault: StreamFault, block: () -> Unit) {
        try {
            block()
            fail("expected $fault")
        } catch (e: TransferStreamException) {
            assertEquals(fault, e.fault)
        }
    }

    @Test fun roundTripSmallAndEmpty() {
        for (n in listOf(0, 1, 100)) {
            val (h, d) = decode(encode("head".toByteArray(), payload(n)))
            assertEquals("head", String(h))
            assertArrayEquals(payload(n), d)
        }
    }

    @Test fun roundTripAcrossFrameBoundaries() {
        for (n in listOf(TransferCrypto.MAX_DATA - 1, TransferCrypto.MAX_DATA, TransferCrypto.MAX_DATA + 1, 5 * TransferCrypto.MAX_DATA + 123)) {
            val (_, d) = decode(encode(byteArrayOf(1), payload(n)))
            assertArrayEquals("size $n", payload(n), d)
        }
    }

    @Test fun byteAtATimeWritesAndReads() {
        val raw = ByteArrayOutputStream()
        val w = TransferCrypto.Writer(raw, key)
        w.writeHeader(byteArrayOf())
        payload(1000).forEach { w.write(it.toInt()) }
        w.finish()
        val r = TransferCrypto.Reader(ByteArrayInputStream(raw.toByteArray()), key)
        r.readHeader()
        val out = ByteArrayOutputStream()
        while (true) { val b = r.read(); if (b < 0) break; out.write(b) }
        assertArrayEquals(payload(1000), out.toByteArray())
    }

    @Test fun ciphertextDoesNotContainPlaintext() {
        val text = "super secret password hunter2 ".repeat(20).toByteArray()
        val wire = encode("h".toByteArray(), text)
        assertEquals(-1, String(wire, Charsets.ISO_8859_1).indexOf("hunter2"))
    }

    @Test fun flippedBitIsDetectedEverywhere() {
        val wire = encode("header".toByteArray(), payload(200_000))
        for (pos in listOf(0, 3, 4, 20, wire.size / 2, wire.size - 1)) {
            val bad = wire.copyOf().also { it[pos] = (it[pos].toInt() xor 1).toByte() }
            try {
                decode(bad)
                fail("change at $pos went unnoticed")
            } catch (e: TransferStreamException) {
                // A changed length prefix can also look like a short stream.
                assertTrue(e.fault == StreamFault.Tampered || e.fault == StreamFault.Truncated)
            }
        }
    }

    @Test fun changedCiphertextByteIsTampered() {
        val wire = encode("header".toByteArray(), payload(1000))
        val bad = wire.copyOf().also { it[10] = (it[10].toInt() xor 0x40).toByte() }
        assertFault(StreamFault.Tampered) { decode(bad) }
    }

    @Test fun missingEndFrameIsTruncated() {
        assertFault(StreamFault.Truncated) { decode(encode("h".toByteArray(), payload(70_000), finish = false)) }
    }

    @Test fun cutAnywhereIsTruncated() {
        val wire = encode("h".toByteArray(), payload(150_000))
        for (cut in listOf(0, 2, 5, 40, wire.size / 3, wire.size - 20, wire.size - 1)) {
            assertFault(StreamFault.Truncated) { decode(wire.copyOf(cut)) }
        }
    }

    @Test fun droppingAFrameFromTheMiddleIsDetected() {
        val wire = encode("h".toByteArray(), payload(3 * TransferCrypto.MAX_DATA))
        // Frame 0 is the header (4 + 1 + 16 bytes); then full data frames of 4 + 65536 + 16.
        val headerLen = 4 + 1 + 16
        val dataLen = 4 + TransferCrypto.MAX_DATA + 16
        val cut = wire.copyOfRange(0, headerLen) + wire.copyOfRange(headerLen + dataLen, wire.size)
        assertFault(StreamFault.Tampered) { decode(cut) }
    }

    @Test fun swappingTwoFramesIsDetected() {
        val wire = encode("h".toByteArray(), payload(3 * TransferCrypto.MAX_DATA))
        val headerLen = 4 + 1 + 16
        val dataLen = 4 + TransferCrypto.MAX_DATA + 16
        val f1 = wire.copyOfRange(headerLen, headerLen + dataLen)
        val f2 = wire.copyOfRange(headerLen + dataLen, headerLen + 2 * dataLen)
        val swapped = wire.copyOfRange(0, headerLen) + f2 + f1 + wire.copyOfRange(headerLen + 2 * dataLen, wire.size)
        assertFault(StreamFault.Tampered) { decode(swapped) }
    }

    @Test fun wrongKeyFails() {
        val wire = encode("h".toByteArray(), payload(500))
        val other = ByteArray(32) { 99 }
        assertFault(StreamFault.Tampered) { decode(wire, other) }
    }

    @Test fun nothingReceivedMeansNoFrames() {
        val r = TransferCrypto.Reader(ByteArrayInputStream(ByteArray(0)), key)
        assertFault(StreamFault.Truncated) { r.readHeader() }
        assertEquals(0L, r.framesRead)
    }

    @Test fun oversizedLengthIsRejected() {
        val bad = byteArrayOf(0x7f, 0, 0, 0) + ByteArray(64)
        assertFault(StreamFault.Tampered) { decode(bad) }
    }

    @Test fun authTokenIsStableHexAndKeyDependent() {
        val t = TransferCrypto.authToken(key)
        assertEquals(32, t.length)
        assertTrue(t.all { it in "0123456789abcdef" })
        assertEquals(t, TransferCrypto.authToken(key))
        assertNotEquals(t, TransferCrypto.authToken(ByteArray(32) { 1 }))
        assertTrue(TransferCrypto.tokenMatches(key, t))
        assertFalse(TransferCrypto.tokenMatches(key, t.dropLast(1) + (if (t.last() == '0') '1' else '0')))
        assertFalse(TransferCrypto.tokenMatches(key, ""))
    }

    @Test fun newKeysDiffer() {
        val a = TransferCrypto.newKey()
        assertEquals(32, a.size)
        assertFalse(a.contentEquals(TransferCrypto.newKey()))
    }
}
