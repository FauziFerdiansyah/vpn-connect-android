package id.fauzi.vpnconnect

import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Everything needed to move VPN Connect to another device; same fields as the macOS and Windows apps. */
data class BackupData(
    val exportedFrom: String = "android",
    val exportedAt: String = "",
    val host: String = "",
    val port: String = "",
    val proto: String = "tcp-client",
    val username: String = "",
    val password: String = "",
    val totpSeed: String = "",
    val profileName: String? = null,
    val profileContent: String? = null,
    val displayName: String = "",
    val accent: String = "",
    val autoConnect: Boolean = false,
    val autoReconnect: Boolean = true,
    val theme: String = "system",
    val language: String = "system",
)

class BackupException(val kind: Kind) : Exception(kind.name) {
    enum class Kind { NotBackup, Unsupported, Damaged, WrongPassphrase }
}

/**
 * The `.vpnc` file shared with VPN Connect for macOS and Windows (spec: docs/vpnc-format.md in those repos).
 * JSON envelope; key = PBKDF2-HMAC-SHA256(UTF-8 passphrase, salt, iterations, 64 bytes); the first half encrypts the
 * payload JSON with AES-256-CBC/PKCS7, the second half authenticates "vpnc1" + salt + iv + ciphertext with HMAC-SHA256.
 */
object Backup {
    const val EXTENSION = "vpnc"
    const val DEFAULT_ITERATIONS = 150_000
    const val MIN_PASSPHRASE = 8
    private val MAC_PREFIX = "vpnc1".toByteArray(Charsets.US_ASCII)
    private val b64 = Base64.getEncoder()
    private val unb64 = Base64.getDecoder()

    fun encrypt(
        data: BackupData, passphrase: String, iterations: Int = DEFAULT_ITERATIONS,
        salt: ByteArray = random(16), iv: ByteArray = random(16),
    ): String {
        val key = pbkdf2(passphrase.toByteArray(Charsets.UTF_8), salt, iterations, 64)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, 0, 32, "AES"), IvParameterSpec(iv))
        }.doFinal(toJson(data).toString().toByteArray(Charsets.UTF_8))
        val mac = authenticate(key, salt, iv, cipher)
        return JSONObject()
            .put("format", "vpnc")
            .put("version", 1)
            .put("kdf", JSONObject().put("name", "PBKDF2-HMAC-SHA256").put("iterations", iterations).put("salt", b64.encodeToString(salt)))
            .put("cipher", JSONObject().put("name", "AES-256-CBC+HMAC-SHA256").put("iv", b64.encodeToString(iv)).put("mac", b64.encodeToString(mac)))
            .put("data", b64.encodeToString(cipher))
            .toString(2)
    }

    private class Envelope(val iterations: Int, val salt: ByteArray, val iv: ByteArray, val mac: ByteArray, val cipher: ByteArray)

    /** Checks the envelope without deriving a key (cheap), so a wrong file is reported before asking for a passphrase. */
    fun check(file: String) {
        envelope(file)
    }

    fun decrypt(file: String, passphrase: String): BackupData {
        val e = envelope(file)
        return decrypt(e.iterations, e.salt, e.iv, e.mac, e.cipher, passphrase)
    }

    private fun envelope(file: String): Envelope {
        val envelope = runCatching { JSONObject(file) }.getOrNull()
        if (envelope == null || envelope.optString("format") != "vpnc") throw BackupException(BackupException.Kind.NotBackup)
        if (envelope.optInt("version") != 1) throw BackupException(BackupException.Kind.Unsupported)
        val kdf = envelope.optJSONObject("kdf")
        val cipherInfo = envelope.optJSONObject("cipher")
        if (kdf?.optString("name") != "PBKDF2-HMAC-SHA256" || cipherInfo?.optString("name") != "AES-256-CBC+HMAC-SHA256") {
            throw BackupException(BackupException.Kind.Unsupported)
        }
        val iterations = kdf.optInt("iterations")
        if (iterations !in 1_000..10_000_000) throw BackupException(BackupException.Kind.Unsupported)
        val (salt, iv, mac, cipher) = runCatching {
            listOf(kdf.getString("salt"), cipherInfo.getString("iv"), cipherInfo.getString("mac"), envelope.getString("data")).map(unb64::decode)
        }.getOrElse { throw BackupException(BackupException.Kind.Damaged) }
        if (iv.size != 16 || mac.size != 32 || cipher.isEmpty() || cipher.size % 16 != 0) throw BackupException(BackupException.Kind.Damaged)
        return Envelope(iterations, salt, iv, mac, cipher)
    }

    private fun decrypt(iterations: Int, salt: ByteArray, iv: ByteArray, mac: ByteArray, cipher: ByteArray, passphrase: String): BackupData {
        if (passphrase.isEmpty()) throw BackupException(BackupException.Kind.WrongPassphrase)
        val key = pbkdf2(passphrase.toByteArray(Charsets.UTF_8), salt, iterations, 64)
        // A wrong passphrase and an edited file look the same here: both fail the MAC.
        if (!MessageDigest.isEqual(mac, authenticate(key, salt, iv, cipher))) throw BackupException(BackupException.Kind.WrongPassphrase)
        val plain = runCatching {
            Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
                init(Cipher.DECRYPT_MODE, SecretKeySpec(key, 0, 32, "AES"), IvParameterSpec(iv))
            }.doFinal(cipher)
        }.getOrElse { throw BackupException(BackupException.Kind.Damaged) }
        return runCatching { fromJson(JSONObject(plain.toString(Charsets.UTF_8))) }.getOrElse { throw BackupException(BackupException.Kind.Damaged) }
    }

    fun now(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())

    private fun toJson(d: BackupData): JSONObject = JSONObject()
        .put("app", "VPN Connect")
        .put("exportedFrom", d.exportedFrom)
        .put("exportedAt", d.exportedAt)
        .put("server", JSONObject().put("host", d.host).put("port", d.port).put("proto", d.proto))
        .put("account", JSONObject().put("username", d.username).put("password", d.password).put("totpSeed", d.totpSeed)
            .put("displayName", d.displayName).put("accent", d.accent))
        .put("profile", if (d.profileContent.isNullOrEmpty()) JSONObject.NULL else JSONObject().put("name", d.profileName ?: "client.ovpn").put("content", d.profileContent))
        .put(
            "preferences",
            JSONObject().put("autoConnect", d.autoConnect).put("autoReconnect", d.autoReconnect).put("theme", d.theme).put("language", d.language),
        )

    /** Unknown fields are ignored and missing preferences fall back to defaults, as the spec asks. */
    private fun fromJson(o: JSONObject): BackupData {
        val server = o.getJSONObject("server")
        val account = o.getJSONObject("account")
        val profile = o.optJSONObject("profile")
        val prefs = o.optJSONObject("preferences") ?: JSONObject()
        return BackupData(
            exportedFrom = o.optString("exportedFrom"),
            exportedAt = o.optString("exportedAt"),
            host = server.optString("host"),
            port = server.opt("port")?.toString().orEmpty(),
            proto = server.optString("proto", "tcp-client").ifEmpty { "tcp-client" },
            username = account.optString("username"),
            password = account.optString("password"),
            totpSeed = account.optString("totpSeed"),
            profileName = profile?.optString("name"),
            displayName = account.optString("displayName", ""),
            accent = account.optString("accent", ""),
            profileContent = profile?.optString("content")?.takeIf { it.isNotEmpty() },
            autoConnect = prefs.optBoolean("autoConnect", false),
            autoReconnect = prefs.optBoolean("autoReconnect", true),
            theme = prefs.optString("theme", "system"),
            language = prefs.optString("language", "system"),
        )
    }

    private fun authenticate(key: ByteArray, salt: ByteArray, iv: ByteArray, cipher: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, 32, 32, "HmacSHA256")) }
            .run {
                update(MAC_PREFIX)
                update(salt)
                update(iv)
                doFinal(cipher)
            }

    /** RFC 8018 PBKDF2 over raw bytes, so every platform derives the same key from the UTF-8 passphrase. */
    fun pbkdf2(password: ByteArray, salt: ByteArray, iterations: Int, length: Int): ByteArray {
        require(password.isNotEmpty()) { "empty passphrase" }
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(password, "HmacSHA256")) }
        val out = ByteArray(length)
        var block = 1
        var offset = 0
        while (offset < length) {
            mac.update(salt)
            var u = mac.doFinal(byteArrayOf((block ushr 24).toByte(), (block ushr 16).toByte(), (block ushr 8).toByte(), block.toByte()))
            val t = u.copyOf()
            repeat(iterations - 1) {
                u = mac.doFinal(u)
                for (i in t.indices) t[i] = (t[i].toInt() xor u[i].toInt()).toByte()
            }
            t.copyInto(out, offset, 0, minOf(t.size, length - offset))
            offset += t.size
            block++
        }
        return out
    }

    private fun random(n: Int) = ByteArray(n).also(SecureRandom()::nextBytes)
}
