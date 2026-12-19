package com.epubforge.transfer

import com.epubforge.data.AppSettings
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferPayloadTest {
    private val key = ByteArray(32) { (it * 7).toByte() }

    @Test fun roundTrip() {
        val p = TransferPayload(listOf("192.168.1.5", "10.0.0.2"), 45123, key, "Pixel 9 & friends")
        val uri = p.toUri()
        assertTrue(uri.startsWith("epubforge://move?v=1&h=192.168.1.5,10.0.0.2&p=45123&k="))
        assertFalse(uri.contains("==")) // no base64 padding
        val back = TransferPayload.parse(uri)!!
        assertEquals(p.hosts, back.hosts)
        assertEquals(45123, back.port)
        assertArrayEquals(key, back.key)
        assertEquals("Pixel 9 & friends", back.deviceName)
    }

    @Test fun rejectsBadCodes() {
        val good = TransferPayload(listOf("192.168.1.5"), 5000, key, "x").toUri()
        assertNotNull(TransferPayload.parse(good))
        assertNull(TransferPayload.parse("https://example.com"))
        assertNull(TransferPayload.parse(good.replace("v=1", "v=2")))
        assertNull(TransferPayload.parse(good.replace("p=5000", "p=0")))
        assertNull(TransferPayload.parse(good.replace("p=5000", "p=70000")))
        assertNull(TransferPayload.parse(good.replace("h=192.168.1.5", "h=8.8.8.8")))
        assertNull(TransferPayload.parse(good.replace("h=192.168.1.5", "h=example.com")))
        assertNull(TransferPayload.parse(good.replace("h=192.168.1.5", "h=")))
        assertNull(TransferPayload.parse(good.substringBefore("&k=") + "&k=AAAA"))
        assertNull(TransferPayload.parse("epubforge://move"))
    }

    @Test fun privateRanges() {
        assertTrue(TransferPayload.isPrivateIpv4("10.1.2.3"))
        assertTrue(TransferPayload.isPrivateIpv4("172.16.0.1"))
        assertTrue(TransferPayload.isPrivateIpv4("172.31.255.255"))
        assertTrue(TransferPayload.isPrivateIpv4("192.168.43.1"))
        assertFalse(TransferPayload.isPrivateIpv4("172.32.0.1"))
        assertFalse(TransferPayload.isPrivateIpv4("192.169.0.1"))
        assertFalse(TransferPayload.isPrivateIpv4("10.1.2"))
        assertFalse(TransferPayload.isPrivateIpv4("10.1.2.256"))
        assertFalse(TransferPayload.isPrivateIpv4("10.1.2.x"))
    }

    @Test fun headerKeepsTransferableSettingsOnly() {
        val s = AppSettings(
            theme = 2, syncProvider = 1, webdavUrl = "https://dav.example/", webdavUser = "me",
            supabaseUrl = "https://x.supabase.co", supabaseKey = "anon", supabaseEmail = "a@b.c",
            autoBackupFolder = "content://tree/old-phone", autoBackupDays = 7, lastBackup = 123, lastBackupError = "boom",
            lastSync = 456, lastSyncError = "bad", lastSyncedVersion = 9,
        )
        val header = TransferHeader(device = "Old", appVersion = "1.0", settings = s.toTransfer(), secrets = mapOf("dav_password" to "pw"),
            readerPrefs = listOf(PrefEntry("fontSize", "int", "20")))
        val json = String(header.encode())
        assertFalse(json.contains("old-phone"))
        assertFalse(json.contains("boom"))
        val back = TransferHeader.decode(header.encode())
        assertEquals("Old", back.device)
        assertEquals("pw", back.secrets["dav_password"])
        assertEquals(PrefEntry("fontSize", "int", "20"), back.readerPrefs.single())

        val fresh = AppSettings(autoBackupFolder = "content://tree/new", lastSync = 1, lastBackup = 2)
        val applied = back.settings.applyTo(fresh)
        assertEquals(2, applied.theme)
        assertEquals(1, applied.syncProvider)
        assertEquals("https://dav.example/", applied.webdavUrl)
        assertEquals("me", applied.webdavUser)
        assertEquals("https://x.supabase.co", applied.supabaseUrl)
        assertEquals("anon", applied.supabaseKey)
        assertEquals("a@b.c", applied.supabaseEmail)
        // Device-specific and state fields of the receiving phone are untouched.
        assertEquals("content://tree/new", applied.autoBackupFolder)
        assertEquals(0, applied.autoBackupDays)
        assertEquals(1L, applied.lastSync)
        assertEquals(2L, applied.lastBackup)
        assertEquals(0L, applied.lastSyncedVersion)
    }

    @Test fun missingFieldsKeepTheReceiversValues() {
        val partial = TransferJson.decodeFromString(TransferSettings.serializer(), """{"theme":1,"future":"ignored"}""")
        val applied = partial.applyTo(AppSettings(libraryList = true))
        assertEquals(1, applied.theme)
        assertTrue(applied.libraryList)
    }
}
