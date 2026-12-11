package id.fauzi.vpnconnect

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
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
import androidx.compose.ui.res.stringResource

private enum class Screen { Main, Settings, Log }

private const val KEY_SCREEN = "screen"

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("ui", Context.MODE_PRIVATE) }

    private val vpnConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) OvpnService.connect(this)
    }
    private var draft by mutableStateOf(Profile())
    private var saved by mutableStateOf(Profile())
    private var screen by mutableStateOf(Screen.Main)
    private var settingsMessage by mutableStateOf<String?>(null)
    private var language by mutableStateOf(AppLanguage.System)

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    private val importOvpn = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        val text = runCatching {
            contentResolver.openInputStream(uri)!!.use { it.readBytes() }.takeIf { it.size <= 1 shl 20 }!!.decodeToString()
        }.getOrNull()
        if (text == null || ("<ca>" !in text && "remote " !in text && "client" !in text)) {
            settingsMessage = getString(R.string.import_not_ovpn)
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
        language = AppLanguage.current(this)
        // Android 12 rebuilds the activity to switch language; come back to the screen the user was on.
        if (savedInstanceState?.getString(KEY_SCREEN) == Screen.Settings.name) openSettings()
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
                        draft = draft, p = p, message = settingsMessage, language = language,
                        onLanguage = ::changeLanguage,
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
                        s = snapshot, p = p, mode = ThemeMode.entries[mode], setupProblem = saved.problem()?.let { stringResource(it) },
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
        settingsMessage = draft.problem()?.let(::getString)
        if (settingsMessage != null) return
        ProfileStore.save(this, draft)
        saved = ProfileStore.load(this)
        screen = Screen.Main
        val active = VpnState.flow.value.phase != Phase.Disconnected
        Toast.makeText(this, if (active) R.string.saved_next else R.string.saved, Toast.LENGTH_SHORT).show()
    }

    private fun changeLanguage(choice: AppLanguage) {
        if (choice == language) return
        AppLanguage.set(this, choice)
        language = choice
        settingsMessage = null
        if (AppLanguage.needsRecreate) recreate()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The language can also be changed from the system "App languages" screen.
        language = AppLanguage.current(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SCREEN, screen.name)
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
