package id.fauzi.vpnconnect

import android.content.Context
import androidx.annotation.StringRes
import java.io.File
import java.util.Properties

data class Profile(
    val username: String = "",
    val password: String = "",
    val totpSeed: String = "",
    val host: String = "",
    val port: String = "",
    val proto: String = "tcp-client",
    val ovpn: String = "",
) {
    val hasOvpn get() = ovpn.isNotBlank()

    /** First problem that would stop a connection, as a message for the settings screen; null when ready. */
    @StringRes
    fun problem(): Int? = when {
        // The .ovpn file is optional: without one the app builds a plain client config from the fields below.
        username.isBlank() -> R.string.problem_username
        password.isEmpty() -> R.string.problem_password
        runCatching { Totp.base32Decode(totpSeed).isNotEmpty() }.getOrDefault(false).not() ->
            R.string.problem_seed
        host.isBlank() -> R.string.problem_host
        (port.toIntOrNull() ?: 0) !in 1..65535 -> R.string.problem_port
        else -> null
    }
}

/** Kept as two files in the app-private dir (never in the APK, excluded from backup). */
object ProfileStore {
    private fun props(ctx: Context) = File(ctx.filesDir, "vpn.properties")
    private fun ovpn(ctx: Context) = File(ctx.filesDir, "client.ovpn")

    fun load(ctx: Context): Profile {
        val p = Properties()
        props(ctx).takeIf(File::exists)?.reader()?.use(p::load)
        return Profile(
            username = p.getProperty("username", ""),
            password = p.getProperty("password", ""),
            totpSeed = p.getProperty("totp_seed", ""),
            host = p.getProperty("host", ""),
            port = p.getProperty("port", ""),
            proto = p.getProperty("proto", "tcp-client"),
            ovpn = ovpn(ctx).takeIf(File::exists)?.readText().orEmpty(),
        )
    }

    fun save(ctx: Context, profile: Profile) {
        val p = Properties()
        p["username"] = profile.username.trim()
        p["password"] = profile.password
        p["totp_seed"] = profile.totpSeed.filterNot(Char::isWhitespace)
        p["host"] = profile.host.trim()
        p["port"] = profile.port.trim()
        p["proto"] = profile.proto
        props(ctx).writer().use { p.store(it, null) }
        ovpn(ctx).writeText(profile.ovpn)
    }

    /** `remote host port [proto]` from an imported profile, used to prefill empty server fields. */
    fun firstRemote(ovpn: String): Triple<String, String, String>? =
        ovpn.lineSequence().map { it.trim().split(Regex("\\s+")) }
            .filter { it.size >= 3 && it[0] == "remote" }
            .let { remotes -> remotes.firstOrNull { it.getOrNull(3)?.startsWith("tcp") == true } ?: remotes.firstOrNull() }
            ?.let { Triple(it[1], it[2], if (it.getOrNull(3)?.startsWith("tcp") == true) "tcp-client" else "udp") }
}
