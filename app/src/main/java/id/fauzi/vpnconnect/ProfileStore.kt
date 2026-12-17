package id.fauzi.vpnconnect

import android.content.Context
import android.util.AtomicFile
import androidx.annotation.StringRes
import java.io.File
import java.util.Properties
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class Profile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val accent: String = "",
    val username: String = "",
    val password: String = "",
    val totpSeed: String = "",
    val host: String = "",
    val port: String = "",
    val proto: String = "tcp-client",
    val ovpn: String = "",
) {
    val hasOvpn get() = ovpn.isNotBlank()

    /** Friendly name, or "username@host" when the profile has no name (same rule as the Mac app). */
    val displayName: String
        get() = when {
            name.isNotBlank() -> name
            username.isNotBlank() && host.isNotBlank() -> "$username@$host"
            host.isNotBlank() -> host
            else -> "VPN"
        }

    val subtitle: String
        get() = buildString {
            if (username.isNotBlank()) append(username).append('@')
            append(host.ifBlank { "-" })
            if (port.isNotBlank()) append(':').append(port)
        }

    val accentID get() = AccentID.of(accent.ifEmpty { null })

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

/**
 * All profiles live in `profiles.json` in the app-private dir. Before multi-profile the app kept
 * `vpn.properties` + `client.ovpn`; the first launch migrates them into one profile and keeps the old
 * files as a safety net. Secrets stay in the same app-private storage, now scoped per profile id.
 */
object ProfileStore {
    /** Crash-safe: a force-stop mid-write leaves the previous file (kept as a backup), never a torn one. */
    private fun store(ctx: Context) = AtomicFile(File(ctx.filesDir, "profiles.json"))
    private fun legacyProps(ctx: Context) = File(ctx.filesDir, "vpn.properties")
    private fun legacyOvpn(ctx: Context) = File(ctx.filesDir, "client.ovpn")

    /** All profiles plus the active id; migrates the legacy single profile on first read. */
    fun profiles(ctx: Context): Pair<List<Profile>, String> {
        val file = store(ctx)
        val hadStore = file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()
        if (hadStore) {
            runCatching {
                val root = JSONObject(file.readFully().decodeToString())
                val list = root.getJSONArray("profiles").let { a -> (0 until a.length()).map { fromJson(a.getJSONObject(it)) } }
                    .filter { it.id.isNotEmpty() }
                if (list.isNotEmpty()) {
                    val active = root.optString("active")
                    return list to (if (list.any { it.id == active }) active else list[0].id)
                }
            }
        }
        val p = Properties()
        legacyProps(ctx).takeIf(File::exists)?.reader()?.use(p::load)
        val migrated = Profile(
            username = p.getProperty("username", ""),
            password = p.getProperty("password", ""),
            totpSeed = p.getProperty("totp_seed", ""),
            host = p.getProperty("host", ""),
            port = p.getProperty("port", ""),
            proto = p.getProperty("proto", "tcp-client"),
            ovpn = legacyOvpn(ctx).takeIf(File::exists)?.readText().orEmpty(),
        )
        // Only the first launch after the single-profile format persists this; an unreadable profiles.json is left
        // untouched rather than replaced, so nothing is overwritten with an empty profile.
        if (!hadStore) saveAll(ctx, listOf(migrated), migrated.id)
        return listOf(migrated) to migrated.id
    }

    /** The active profile, the shape OvpnService already consumes. */
    fun load(ctx: Context): Profile {
        val (list, active) = profiles(ctx)
        return list.first { it.id == active }
    }

    fun saveAll(ctx: Context, list: List<Profile>, activeId: String) {
        val root = JSONObject()
            .put("version", 1)
            .put("active", if (list.any { it.id == activeId }) activeId else list.first().id)
            .put("profiles", JSONArray().apply { list.forEach { put(toJson(it)) } })
        val file = store(ctx)
        val out = file.startWrite()
        try {
            out.write(root.toString().toByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }

    /** Upserts one profile; the saved profile keeps its own id (used for the settings draft). */
    fun save(ctx: Context, profile: Profile) {
        val (list, active) = profiles(ctx)
        val next = if (list.any { it.id == profile.id }) list.map { if (it.id == profile.id) profile else it }
            else list + profile.copy(id = profile.id.ifEmpty { UUID.randomUUID().toString() })
        saveAll(ctx, next, if (next.any { it.id == active }) active else next[0].id)
    }

    private fun toJson(p: Profile): JSONObject = JSONObject()
        .put("id", p.id)
        .put("name", p.name)
        .put("accent", p.accent)
        .put("username", p.username.trim())
        .put("password", p.password)
        .put("totpSeed", p.totpSeed.filterNot(Char::isWhitespace))
        .put("host", p.host.trim())
        .put("port", p.port.trim())
        .put("proto", p.proto)
        .put("ovpn", p.ovpn)

    private fun fromJson(o: JSONObject): Profile = Profile(
        id = o.optString("id"),
        name = o.optString("name", ""),
        accent = o.optString("accent", ""),
        username = o.optString("username", ""),
        password = o.optString("password", ""),
        totpSeed = o.optString("totpSeed", ""),
        host = o.optString("host", ""),
        port = o.optString("port", ""),
        proto = o.optString("proto", "tcp-client"),
        ovpn = o.optString("ovpn", ""),
    )

    /** `remote host port [proto]` from an imported profile, used to prefill empty server fields. */
    fun firstRemote(ovpn: String): Triple<String, String, String>? =
        ovpn.lineSequence().map { it.trim().split(Regex("\\s+")) }
            .filter { it.size >= 3 && it[0] == "remote" }
            .let { remotes -> remotes.firstOrNull { it.getOrNull(3)?.startsWith("tcp") == true } ?: remotes.firstOrNull() }
            ?.let { Triple(it[1], it[2], if (it.getOrNull(3)?.startsWith("tcp") == true) "tcp-client" else "udp") }
}
