package id.fauzi.vpnconnect

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

private enum class Screen { Main, Settings, Log }

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("ui", Context.MODE_PRIVATE) }

    private val vpnConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) OvpnService.connect(this)
    }
    private var draft by mutableStateOf(Profile())
    private var saved by mutableStateOf(Profile())
    private var screen by mutableStateOf(Screen.Main)
    private var settingsMessage by mutableStateOf<String?>(null)

    private val importOvpn = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        val text = runCatching {
            contentResolver.openInputStream(uri)!!.use { it.readBytes() }.takeIf { it.size <= 1 shl 20 }!!.decodeToString()
        }.getOrNull()
        if (text == null || ("<ca>" !in text && "remote " !in text && "client" !in text)) {
            settingsMessage = "File itu bukan profil OpenVPN. Pilih file berakhiran .ovpn."
            return@registerForActivityResult
        }
        settingsMessage = null
        val remote = ProfileStore.firstRemote(text).takeIf { draft.host.isBlank() }
        draft = draft.copy(
            ovpn = text,
            host = remote?.first ?: draft.host, port = remote?.second ?: draft.port, proto = remote?.third ?: draft.proto,
        )
    }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        prepareAndConnect()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        saved = ProfileStore.load(this)
        // Ask for the panel's fastest mode (90/120 Hz); some OEM skins hold unknown apps at 60 Hz otherwise.
        display?.let { d ->
            d.supportedModes
                .filter { it.physicalWidth == d.mode.physicalWidth && it.physicalHeight == d.mode.physicalHeight }
                .maxByOrNull { it.refreshRate }
                ?.let { best -> window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId } }
        }
        setContent {
            var mode by remember { mutableIntStateOf(prefs.getInt("theme", 0)) }
            val dark = when (ThemeMode.entries[mode]) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                else SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                enableEdgeToEdge(style, style)
                onDispose {}
            }
            val snapshot by VpnState.flow.collectAsState()
            val p = if (dark) DarkPalette else LightPalette
            BackHandler(enabled = screen != Screen.Main) { screen = Screen.Main }
            val log by AppLog.lines.collectAsState()
            Crossfade(screen, label = "screen") { current ->
                when (current) {
                    Screen.Settings -> SettingsScreen(
                        draft = draft, p = p, message = settingsMessage,
                        onChange = { draft = it },
                        onImport = { importOvpn.launch(arrayOf("*/*")) },
                        onSave = ::saveSettings,
                        onBack = { screen = Screen.Main },
                    )
                    Screen.Log -> LogScreen(
                        lines = log, p = p,
                        onCopy = {
                            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Log VPN Connect", log.joinToString("\n")))
                        },
                        onClear = AppLog::clear,
                        onBack = { screen = Screen.Main },
                    )
                    Screen.Main -> VpnScreen(
                        s = snapshot, p = p, mode = ThemeMode.entries[mode], setupProblem = saved.problem(),
                        onCycleTheme = {
                            mode = (mode + 1) % ThemeMode.entries.size
                            prefs.edit().putInt("theme", mode).apply()
                        },
                        onOpenSettings = ::openSettings,
                        onOpenLog = { screen = Screen.Log },
                        onToggle = ::toggle,
                    )
                }
            }
        }
    }

    private fun openSettings() {
        draft = saved
        settingsMessage = null
        screen = Screen.Settings
    }

    private fun saveSettings() {
        settingsMessage = draft.problem()
        if (settingsMessage != null) return
        ProfileStore.save(this, draft)
        saved = ProfileStore.load(this)
        screen = Screen.Main
        val active = VpnState.flow.value.phase != Phase.Disconnected
        Toast.makeText(this, if (active) "Tersimpan. Berlaku di sambungan berikutnya." else "Pengaturan tersimpan.", Toast.LENGTH_SHORT).show()
    }

    private fun toggle() {
        when (VpnState.flow.value.phase) {
            Phase.Disconnecting -> Unit
            Phase.Disconnected -> if (saved.problem() != null) openSettings() else {
                val needsAsk = Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                    !prefs.getBoolean("asked_notifications", false)
                if (needsAsk) {
                    prefs.edit().putBoolean("asked_notifications", true).apply()
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else prepareAndConnect()
            }
            else -> OvpnService.disconnect(this)
        }
    }

    /** prepare() is also what kicks out whichever other VPN app currently holds the tunnel. */
    private fun prepareAndConnect() {
        val consent = VpnService.prepare(this)
        if (consent != null) vpnConsent.launch(consent) else OvpnService.connect(this)
    }
}
