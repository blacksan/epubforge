package com.epubforge.transfer

import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64

/**
 * What the QR code on the old phone says: where to connect and the session key.
 * `epubforge://move?v=1&h=192.168.1.5,10.0.0.2&p=45123&k=<base64url key, no padding>&n=<device name>`
 */
class TransferPayload(val hosts: List<String>, val port: Int, val key: ByteArray, val deviceName: String) {

    fun toUri(): String {
        val k = Base64.getUrlEncoder().withoutPadding().encodeToString(key)
        return "$PREFIX?v=1&h=${hosts.joinToString(",")}&p=$port&k=$k&n=${URLEncoder.encode(deviceName, "UTF-8")}"
    }

    companion object {
        const val PREFIX = "epubforge://move"

        /** Returns null for anything that is not a usable transfer code. */
        fun parse(text: String): TransferPayload? {
            val t = text.trim().substringBefore('#')
            if (!t.startsWith(PREFIX, ignoreCase = true)) return null
            val q = t.substringAfter('?', "")
            if (q.isEmpty()) return null
            val params = HashMap<String, String>()
            for (part in q.split('&')) {
                val i = part.indexOf('=')
                if (i <= 0) continue
                params[part.substring(0, i)] = try { URLDecoder.decode(part.substring(i + 1), "UTF-8") } catch (_: IllegalArgumentException) { return null }
            }
            if (params["v"] != "1") return null
            val hosts = params["h"]?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
            if (hosts.isEmpty() || hosts.size > 8 || !hosts.all { isPrivateIpv4(it) }) return null
            val port = params["p"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            val key = try { Base64.getUrlDecoder().decode(params["k"] ?: return null) } catch (_: IllegalArgumentException) { return null }
            if (key.size != TransferCrypto.KEY_BYTES) return null
            val name = params["n"].orEmpty().trim().take(64).ifBlank { "the other phone" }
            return TransferPayload(hosts, port, key, name)
        }

        /** Only dotted-quad addresses of home networks (10/8, 172.16/12, 192.168/16), so a code can't send the app elsewhere. */
        fun isPrivateIpv4(s: String): Boolean {
            val p = s.split('.')
            if (p.size != 4) return false
            val n = p.map { if (it.isEmpty() || it.length > 3 || !it.all(Char::isDigit)) return false else it.toInt() }
            if (n.any { it > 255 }) return false
            return n[0] == 10 || (n[0] == 172 && n[1] in 16..31) || (n[0] == 192 && n[1] == 168)
        }
    }
}
