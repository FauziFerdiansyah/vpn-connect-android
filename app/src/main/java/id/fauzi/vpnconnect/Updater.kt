package id.fauzi.vpnconnect

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.annotation.StringRes
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

data class Release(
    val version: String,
    val pageUrl: String,
    val apkUrl: String,
    val apkSize: Long,
    val sha256: String,
    val notes: String,
)

sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data object UpToDate : UpdateUi
    data class Available(val release: Release) : UpdateUi
    data class Downloading(val release: Release, val progress: Float) : UpdateUi
    data class Installing(val release: Release) : UpdateUi
    data class Failed(@StringRes val message: Int, val release: Release? = null) : UpdateUi
}

/**
 * Checks GitHub Releases for a newer APK and installs it through PackageInstaller.
 * Nothing is installed without the user tapping Update, and Android itself refuses an APK
 * signed with a different key; the SHA-256 published with the release is checked as well.
 */
object Updater {
    private const val LATEST = "https://api.github.com/repos/FauziFerdiansyah/vpn-connect-android/releases/latest"
    private const val HOUR_MS = 60 * 60 * 1000L
    private const val DAY_MS = 24 * HOUR_MS
    private const val KEY_AUTO = "auto_update"
    private const val KEY_LAST = "update_checked_at"
    private const val KEY_DISMISSED = "update_dismissed"
    private const val KEY_LAST_CODE = "update_checked_code"

    val state = MutableStateFlow<UpdateUi>(UpdateUi.Idle)

    /** Set once after the app starts on a newer version: the version, and its notes (null while they load, "" if none). */
    val justUpdated = MutableStateFlow<Pair<String, String?>?>(null)
    private const val KEY_LAST_RUN = "last_run_version"
    private const val KEY_NOTES_PREFIX = "release_notes_"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE)

    fun autoEnabled(ctx: Context) = prefs(ctx).getBoolean(KEY_AUTO, true)

    fun setAuto(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean(KEY_AUTO, on).apply()

    fun dismissed(ctx: Context): String? = prefs(ctx).getString(KEY_DISMISSED, null)

    fun dismiss(ctx: Context, release: Release) = prefs(ctx).edit().putString(KEY_DISMISSED, release.version).apply()

    private fun installedCode(ctx: Context): Long = ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode

    /**
     * Compares this version with the one that ran last time, so updates installed any way (in-app or by hand) are
     * announced once. Notes come from the release downloaded in-app, else from GitHub when update checks are on.
     */
    fun announceIfUpdated(ctx: Context) {
        val app = ctx.applicationContext
        val p = prefs(app)
        val current = installedVersion(app)
        // Versions before 1.12 did not record themselves; an existing setup means this start follows an update.
        val previous = p.getString(KEY_LAST_RUN, null) ?: if (java.io.File(app.filesDir, "vpn.properties").exists()) "0" else null
        p.edit().putString(KEY_LAST_RUN, current).apply()
        if (previous == null || !isNewer(current, previous)) return
        val saved = p.getString(KEY_NOTES_PREFIX + current, null)
        p.edit().apply { p.all.keys.filter { it.startsWith(KEY_NOTES_PREFIX) }.forEach(::remove) }.apply()
        when {
            saved != null -> justUpdated.value = current to saved
            !autoEnabled(app) -> justUpdated.value = current to ""
            else -> {
                justUpdated.value = current to null
                thread(name = "update-notes") {
                    val notes = runCatching {
                        val conn = open("https://api.github.com/repos/FauziFerdiansyah/vpn-connect-android/releases/tags/v$current")
                            .apply { setRequestProperty("Accept", "application/vnd.github+json") }
                        try {
                            if (conn.responseCode != 200) "" else JSONObject(conn.inputStream.bufferedReader().readText()).optString("body")
                        } finally {
                            conn.disconnect()
                        }
                    }.getOrDefault("")
                    if (justUpdated.value?.first == current) justUpdated.value = current to notes
                }
            }
        }
    }

    fun installedVersion(ctx: Context): String = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty()

    private var checkedThisLaunch = false

    /**
     * Only while automatic checks are on; failures stay silent. A fresh install or update checks right away,
     * opening the app from scratch checks if the last check is over an hour old, otherwise once a day.
     */
    fun checkIfDue(ctx: Context) {
        val app = ctx.applicationContext
        if (!autoEnabled(app)) return
        val sameBuild = prefs(app).getLong(KEY_LAST_CODE, -1) == installedCode(app)
        val interval = if (checkedThisLaunch) DAY_MS else HOUR_MS
        checkedThisLaunch = true
        if (sameBuild && System.currentTimeMillis() - prefs(app).getLong(KEY_LAST, 0) < interval) return
        check(app, quiet = true)
    }

    fun check(ctx: Context, quiet: Boolean = false) {
        val app = ctx.applicationContext
        if (state.value is UpdateUi.Checking || state.value is UpdateUi.Downloading || state.value is UpdateUi.Installing) return
        if (!quiet) state.value = UpdateUi.Checking
        thread(name = "update-check") {
            state.value = runCatching { fetchLatest() }.fold(
                onSuccess = { release ->
                    prefs(app).edit().putLong(KEY_LAST, System.currentTimeMillis()).putLong(KEY_LAST_CODE, installedCode(app)).apply()
                    when {
                        release != null && isNewer(release.version, installedVersion(app)) -> UpdateUi.Available(release)
                        quiet -> UpdateUi.Idle
                        else -> UpdateUi.UpToDate
                    }
                },
                onFailure = { if (quiet) UpdateUi.Idle else UpdateUi.Failed(R.string.update_check_failed) },
            )
        }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", "VPN-Connect-Android")
    }

    private fun fetchLatest(): Release? {
        val conn = open(LATEST).apply { setRequestProperty("Accept", "application/vnd.github+json") }
        try {
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            return parseRelease(conn.inputStream.bufferedReader().readText())
        } finally {
            conn.disconnect()
        }
    }

    /** The release's APK and its SHA-256: GitHub's asset digest if present, else the line in the notes. */
    private fun parseRelease(json: String): Release? {
        val o = JSONObject(json)
        if (o.optBoolean("draft") || o.optBoolean("prerelease")) return null
        val assets = o.getJSONArray("assets")
        val apk = (0 until assets.length()).map(assets::getJSONObject).firstOrNull { it.getString("name").endsWith(".apk") } ?: return null
        val sha = apk.optString("digest").removePrefix("sha256:").takeIf { it.length == 64 }
            ?: shaFromNotes(o.optString("body"))
            ?: return null
        return Release(
            version = o.getString("tag_name").removePrefix("v"),
            pageUrl = o.getString("html_url"),
            apkUrl = apk.getString("browser_download_url"),
            apkSize = apk.optLong("size"),
            sha256 = sha.lowercase(),
            notes = o.optString("body"),
        )
    }

    /**
     * The part of the release notes worth showing in the app: release notes carry Indonesian first and
     * English after a `---` line; install instructions and the checksum line are left out, markdown bold is dropped.
     */
    fun notesFor(notes: String, indonesian: Boolean): String {
        val parts = notes.replace("\r", "").split(Regex("\n-{3,}\n"))
        val part = if (indonesian || parts.size < 2) parts.first() else parts[1]
        return part.split(Regex("\n\\s*\n"))
            .filterNot { block -> listOf("SHA-256", "**Instal", "**Install", "APK ini", "This APK", "Android 12").any { block.trimStart().startsWith(it) } }
            .joinToString("\n\n") { it.replace("**", "").trim() }
            .trim()
    }

    fun shaFromNotes(notes: String): String? = Regex("SHA-256:\\s*`?([0-9a-fA-F]{64})`?").find(notes)?.groupValues?.get(1)

    /** "1.10" is newer than "1.9"; missing parts count as 0. */
    fun isNewer(remote: String, installed: String): Boolean {
        val a = remote.split('.').map { it.toIntOrNull() ?: 0 }
        val b = installed.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    fun download(ctx: Context, release: Release) {
        val app = ctx.applicationContext
        if (state.value is UpdateUi.Downloading || state.value is UpdateUi.Installing) return
        state.value = UpdateUi.Downloading(release, 0f)
        thread(name = "update-download") {
            val file = File(app.cacheDir, "update.apk")
            val result = runCatching {
                val digest = MessageDigest.getInstance("SHA-256")
                val conn = open(release.apkUrl)
                try {
                    if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
                    val total = release.apkSize.takeIf { it > 0 } ?: conn.contentLengthLong
                    conn.inputStream.use { input ->
                        file.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            var done = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                digest.update(buf, 0, n)
                                done += n
                                if (total > 0) state.value = UpdateUi.Downloading(release, (done.toFloat() / total).coerceIn(0f, 1f))
                            }
                        }
                    }
                } finally {
                    conn.disconnect()
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
            when {
                result.isFailure -> {
                    file.delete()
                    state.value = UpdateUi.Failed(R.string.update_download_failed, release)
                }
                result.getOrNull() != release.sha256 -> {
                    file.delete()
                    state.value = UpdateUi.Failed(R.string.update_bad_hash, release)
                }
                else -> install(app, file, release)
            }
        }
    }

    private var installing: Release? = null

    private fun install(ctx: Context, file: File, release: Release) {
        state.value = UpdateUi.Installing(release)
        // Kept for the "update complete" popup after the restart, so it needs no network.
        prefs(ctx).edit().putString(KEY_NOTES_PREFIX + release.version, release.notes).commit()
        installing = release
        runCatching {
            val installer = ctx.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(ctx.packageName)
                setSize(file.length())
            }
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                file.inputStream().use { input ->
                    session.openWrite("update.apk", 0, file.length()).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                // Mutable: the installer fills in the status extras. The intent is explicit, so nothing else can receive it.
                val callback = PendingIntent.getBroadcast(
                    ctx, 0, Intent(ctx, UpdateReceiver::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                session.commit(callback.intentSender)
            }
        }.onFailure { state.value = UpdateUi.Failed(R.string.update_install_failed, release) }
        file.delete()
    }

    internal fun onInstallStatus(ctx: Context, intent: Intent) {
        val release = installing
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
                ctx.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PackageInstaller.STATUS_SUCCESS -> state.value = UpdateUi.Idle
            PackageInstaller.STATUS_FAILURE_ABORTED -> state.value = release?.let { UpdateUi.Available(it) } ?: UpdateUi.Idle
            else -> {
                AppLog.add("Update: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()}")
                state.value = UpdateUi.Failed(R.string.update_install_failed, release)
            }
        }
    }
}

class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Updater.onInstallStatus(context, intent)
}
