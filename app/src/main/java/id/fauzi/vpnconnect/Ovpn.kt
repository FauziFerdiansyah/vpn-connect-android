package id.fauzi.vpnconnect

import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object Totp {
    fun base32Decode(input: String): ByteArray {
        var bits = 0L
        var count = 0
        val out = ArrayList<Byte>(input.length * 5 / 8)
        for (ch in input.uppercase()) {
            if (ch == '=' || ch.isWhitespace()) continue
            val v = when (ch) {
                in 'A'..'Z' -> ch - 'A'
                in '2'..'7' -> ch - '2' + 26
                else -> throw IllegalArgumentException("TOTP seed bukan base32")
            }
            bits = (bits shl 5) or v.toLong()
            count += 5
            if (count >= 8) {
                count -= 8
                out += ((bits shr count) and 0xFF).toByte()
            }
        }
        return out.toByteArray()
    }

    fun code(seed: String, unixSecs: Long): String {
        val mac = Mac.getInstance("HmacSHA1").apply { init(SecretKeySpec(base32Decode(seed), "HmacSHA1")) }
        val digest = mac.doFinal(java.nio.ByteBuffer.allocate(8).putLong(unixSecs / 30).array())
        val off = digest[19].toInt() and 0x0F
        val raw = ((digest[off].toInt() and 0x7F) shl 24) or
            ((digest[off + 1].toInt() and 0xFF) shl 16) or
            ((digest[off + 2].toInt() and 0xFF) shl 8) or
            (digest[off + 3].toInt() and 0xFF)
        return "%06d".format(raw % 1_000_000)
    }

    fun scrv1(password: String, otp: String): String {
        val b64 = Base64.getEncoder()
        return "SCRV1:${b64.encodeToString(password.toByteArray())}:${b64.encodeToString(otp.toByteArray())}"
    }

    fun secondsToNextWindow(unixSecs: Long): Long = 30 - unixSecs % 30
}

data class NeedOk(val what: String, val extra: String)
data class Cidr(val addr: String, val prefix: Int)

object Ovpn {
    private val overridden = listOf("remote ", "verb ", "management", "auth-retry", "ping ", "ping-restart ")

    /** Same overrides the CLI passes on the command line, plus the Android management-socket plumbing. */
    fun buildConfig(profile: String, host: String, port: String, proto: String, mgmtPath: String): String {
        val base = profile.ifBlank { BARE_CLIENT }
        val kept = base.lineSequence().filterNot { line -> overridden.any { line.trimStart().startsWith(it) } }
        return kept.joinToString("\n") + """

remote $host $port $proto
management $mgmtPath unix
management-client
management-query-passwords
management-hold
machine-readable-output
allow-recursive-routing
ifconfig-nowarn
auth-retry interact
auth-nocache
persist-tun
resolv-retry infinite
connect-retry 2 10
ping 5
ping-restart 15
verb 3
"""
    }

    /** Used when no .ovpn was imported; servers that need a CA or client certificate will refuse it. */
    const val BARE_CLIENT = "client\ndev tun\nnobind\nauth-user-pass\nremote-cert-tls server\n"

    /** `Need 'IFCONFIG' confirmation MSG:10.8.0.2 255.255.255.0 1500 subnet` */
    fun parseNeedOk(arg: String): NeedOk? {
        val start = arg.indexOf('\'')
        val end = arg.indexOf('\'', start + 1)
        if (start < 0 || end < 0) return null
        return NeedOk(arg.substring(start + 1, end), arg.substringAfter("MSG:", ""))
    }

    fun ipToInt(ip: String): Int = ip.split('.').fold(0) { acc, part -> (acc shl 8) or part.toInt() }

    private fun intToIp(v: Int) = "${v ushr 24}.${(v ushr 16) and 0xFF}.${(v ushr 8) and 0xFF}.${v and 0xFF}"

    fun maskToPrefix(mask: String): Int = Integer.bitCount(ipToInt(mask))

    /** VpnService.Builder.addRoute rejects host bits, so the destination is masked down. */
    fun route(dest: String, mask: String): Cidr {
        val m = ipToInt(mask)
        return Cidr(intToIp(ipToInt(dest) and m), Integer.bitCount(m))
    }

    fun sameSubnet(a: String, b: String, mask: String): Boolean {
        val m = ipToInt(mask)
        return ipToInt(a) and m == ipToInt(b) and m
    }

    fun quote(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}
