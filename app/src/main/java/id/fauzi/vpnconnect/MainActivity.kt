package id.fauzi.vpnconnect

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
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
import kotlin.concurrent.thread

private enum class Screen { Main, Settings, Log, Apps }

private const val KEY_SCREEN = "screen"

class MainActivity : FragmentActivity() {
    private val prefs by lazy { getSharedPreferences("ui", Context.MODE_PRIVATE) }

    private val vpnConsent = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) OvpnService.connect(this)
    }
    private var profiles by mutableStateOf(listOf<Profile>())
    private var activeId by mutableStateOf("")
    private var draft by mutableStateOf(Profile())
    private var saved by mutableStateOf(Profile())
    private var screen by mutableStateOf(Screen.Main)
    private var settingsMessage by mutableStateOf<String?>(null)
    private var language by mutableStateOf(AppLanguage.System)
    private var autoUpdate by mutableStateOf(true)
    private var dismissedUpdate by mutableStateOf<String?>(null)
    private var pendingUpdate: Release? = null
    private var themeMode by mutableIntStateOf(0)
    private var lockConnect by mutableStateOf(false)
    private var backupPrompt by mutableStateOf<BackupPrompt?>(null)
    private var exportPassphrase: String? = null
    private var importFile: String? = null
    private var excluded by mutableStateOf(setOf<String>())
    private var installedApps by mutableStateOf<List<ExcludedApps.App>?>(null)

    private val exportTarget = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val passphrase = exportPassphrase
        if (uri == null || passphrase == null) return@registerForActivityResult
        backupPrompt = backupPrompt?.copy(busy = true, error = null)
        val data = currentBackup()
        thread(name = "backup-export") {
            val ok = withMinimumDuration {
                runCatching {
                    val text = Backup.encrypt(data, passphrase)
                    contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
                }.isSuccess
            }
            runOnUiThread {
                if (ok) {
                    exportPassphrase = null
                    finishBackup(getString(R.string.backup_saved))
                } else {
                    backupPrompt = backupPrompt?.copy(busy = false, error = R.string.backup_err_write)
                }
            }
        }
    }

    private val importSource = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        val text = runCatching { contentResolver.openInputStream(uri)!!.use { it.readBytes() }.takeIf { it.size <= 4 shl 20 }!!.decodeToString() }.getOrNull()
        // Tell a wrong file apart before asking for a passphrase.
        val kind = text?.let { runCatching { Backup.check(it) }.exceptionOrNull() as? BackupException }?.kind
        if (text == null || kind == BackupException.Kind.NotBackup || kind == BackupException.Kind.Damaged) {
            Toast.makeText(this, if (kind == BackupException.Kind.Damaged) R.string.backup_err_damaged else R.string.backup_err_not, Toast.LENGTH_LONG).show()
            return@registerForActivityResult
        }
        if (kind == BackupException.Kind.Unsupported) {
            Toast.makeText(this, R.string.backup_err_unsupported, Toast.LENGTH_LONG).show()
            return@registerForActivityResult
        }
        importFile = text
        backupPrompt = BackupPrompt(BackupMode.Import)
    }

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
        reloadProfiles()
        language = AppLanguage.current(this)
        autoUpdate = Updater.autoEnabled(this)
        excluded = ExcludedApps.get(this)
        themeMode = prefs.getInt("theme", 0)
        lockConnect = prefs.getBoolean("lock_connect", false)
        dismissedUpdate = Updater.dismissed(this)
        Updater.announceIfUpdated(this)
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
            val mode = themeMode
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
            val accent = profiles.firstOrNull { it.id == activeId }?.accentID ?: AccentID.Orange
            val p = rememberAnimatedPalette(dark, accent)
            BackHandler(enabled = screen != Screen.Main) { screen = Screen.Main }
            val log by AppLog.lines.collectAsState()
            val update by Updater.state.collectAsState()
            val justUpdated by Updater.justUpdated.collectAsState()
            val popup = update.takeIf {
                when (it) {
                    is UpdateUi.Available -> it.release.version != dismissedUpdate
                    is UpdateUi.Downloading, is UpdateUi.Installing -> true
                    is UpdateUi.Failed -> it.release != null
                    else -> false
                }
            }
            if (popup != null) {
                UpdateDialog(
                    popup, Updater.installedVersion(this), p,
                    onUpdate = ::startUpdate,
                    onLater = { release ->
                        Updater.dismiss(this, release)
                        dismissedUpdate = release.version
                        if (Updater.state.value is UpdateUi.Failed) Updater.state.value = UpdateUi.Available(release)
                    },
                    onOpenUrl = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) },
                )
            }
            justUpdated?.let { (version, notes) ->
                UpdatedDialog(version, notes, p) { Updater.justUpdated.value = null }
            }
            backupPrompt?.let { prompt ->
                BackupDialog(prompt, p, onSubmit = ::submitBackupPassphrase, onCancel = {
                    backupPrompt = null
                    exportPassphrase = null
                    importFile = null
                })
            }
            Crossfade(screen, label = "screen") { current ->
                when (current) {
                    Screen.Settings -> SettingsScreen(
                        draft = draft, p = p, message = settingsMessage, language = language,
                        vpnActive = snapshot.phase != Phase.Disconnected,
                        autoUpdate = autoUpdate, update = update, installedVersion = Updater.installedVersion(this),
                        lockConnect = lockConnect,
                        onLockConnect = {
                            prefs.edit().putBoolean("lock_connect", it).apply()
                            lockConnect = it
                        },
                        onAutoUpdate = {
                            Updater.setAuto(this, it)
                            autoUpdate = it
                        },
                        onCheckUpdate = {
                            dismissedUpdate = null
                            Updater.check(this)
                        },
                        onUpdate = ::startUpdate,
                        excludedCount = excluded.size,
                        onExportBackup = {
                            exportPassphrase = null
                            backupPrompt = BackupPrompt(BackupMode.Export)
                        },
                        onImportBackup = { importSource.launch(arrayOf("*/*")) },
                        onOpenApps = {
                            if (installedApps == null) thread(name = "app-list") {
                                val list = ExcludedApps.installed(this@MainActivity)
                                runOnUiThread { installedApps = list }
                            }
                            screen = Screen.Apps
                        },
                        profiles = profiles, activeId = activeId,
                        onSelectProfile = ::selectProfile,
                        onAddProfile = ::addProfile,
                        onDeleteProfile = ::removeActiveProfile,
                        onNameChange = { name ->
                            draft = draft.copy(name = name)
                            saveActiveMeta(name = name)
                        },
                        onAccentChange = { accent ->
                            draft = draft.copy(accent = if (accent == AccentID.Orange) "" else accent.id)
                            saveActiveMeta(accent = if (accent == AccentID.Orange) "" else accent.id)
                        },
                        onLanguage = ::changeLanguage,
                        onChange = { draft = it },
                        onImport = { importOvpn.launch(arrayOf("*/*")) },
                        onSave = ::saveSettings,
                        onBack = { screen = Screen.Main },
                    )
                    Screen.Apps -> ExcludedAppsScreen(
                        apps = installedApps, selected = excluded, p = p,
                        onToggle = {
                            ExcludedApps.toggle(this, it)
                            excluded = ExcludedApps.get(this)
                        },
                        onBack = { screen = Screen.Settings },
                    )
                    Screen.Log -> LogScreen(
                        lines = log, p = p,
                        onCopy = { shown ->
                            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Log VPN Connect", shown.joinToString("\n")))
                        },
                        onClear = AppLog::clear,
                        onBack = { screen = Screen.Main },
                    )
                    Screen.Main -> VpnScreen(
                        s = snapshot, p = p, mode = ThemeMode.entries[mode], setupProblem = saved.problem()?.let { stringResource(it) },
                        profiles = profiles, activeId = activeId, onSelectProfile = ::selectProfile,
                        onCycleTheme = {
                            themeMode = (mode + 1) % ThemeMode.entries.size
                            prefs.edit().putInt("theme", themeMode).apply()
                        },
                        onOpenSettings = ::openSettings,
                        onOpenLog = { screen = Screen.Log },
                        onToggle = ::toggle,
                    )
                }
            }
        }
    }

    /** Profiles + active id from disk, refreshing the saved/draft copies the screens edit. */
    private fun reloadProfiles() {
        val (list, active) = ProfileStore.profiles(this)
        profiles = list
        activeId = active
        saved = list.first { it.id == active }
    }

    /** Only switches the stored choice; a running tunnel is restarted onto the new profile below. */
    private fun selectProfile(id: String) {
        if (id == activeId || profiles.none { it.id == id }) return
        ProfileStore.saveAll(this, profiles, id)
        reloadProfiles()
        draft = saved
        settingsMessage = null
        if (VpnState.flow.value.phase != Phase.Disconnected) {
            OvpnService.disconnect(this)
            thread(name = "profile-switch") {
                val deadline = SystemClock.elapsedRealtime() + 5000
                while (VpnState.flow.value.phase != Phase.Disconnected && SystemClock.elapsedRealtime() < deadline) Thread.sleep(120)
                runOnUiThread { requestConnect() }
            }
        }
    }

    private fun addProfile() {
        val p = Profile()
        ProfileStore.saveAll(this, profiles + p, p.id)
        reloadProfiles()
        draft = saved
        settingsMessage = null
    }

    private fun removeActiveProfile() {
        if (profiles.size <= 1) return
        val next = profiles.filter { it.id != activeId }
        ProfileStore.saveAll(this, next, next[0].id)
        reloadProfiles()
        draft = saved
        settingsMessage = null
    }

    /** Name and color persist immediately so the theme follows the moment they are picked. */
    private fun saveActiveMeta(name: String? = null, accent: String? = null) {
        val next = profiles.map {
            if (it.id == activeId) it.copy(name = name ?: it.name, accent = accent ?: it.accent) else it
        }
        ProfileStore.saveAll(this, next, activeId)
        profiles = next
        saved = next.first { it.id == activeId }
    }

    override fun onResume() {
        super.onResume()
        pendingUpdate?.takeIf { packageManager.canRequestPackageInstalls() }?.let(::startUpdate)
        pendingUpdate = null
        // Never while a tunnel is being set up; the check can wait for the next resume.
        val phase = VpnState.flow.value.phase
        if (phase == Phase.Connected || phase == Phase.Disconnected) Updater.checkIfDue(this)
    }

    /** Installing needs the one-time "install unknown apps" permission; the download starts once it is granted. */
    private fun startUpdate(release: Release) {
        if (!packageManager.canRequestPackageInstalls()) {
            pendingUpdate = release
            Toast.makeText(this, R.string.update_allow_install, Toast.LENGTH_LONG).show()
            startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        Updater.download(this, release)
    }

    private fun currentBackup() = BackupData(
        exportedAt = Backup.now(),
        host = saved.host, port = saved.port, proto = saved.proto,
        username = saved.username, password = saved.password, totpSeed = saved.totpSeed,
        displayName = saved.name, accent = saved.accent,
        profileName = "client.ovpn".takeIf { saved.hasOvpn }, profileContent = saved.ovpn.takeIf { saved.hasOvpn },
        theme = listOf("system", "light", "dark")[themeMode],
        language = language.tag.ifEmpty { "system" },
    )

    private fun submitBackupPassphrase(passphrase: String) {
        val prompt = backupPrompt ?: return
        if (prompt.mode == BackupMode.Export) {
            exportPassphrase = passphrase
            exportTarget.launch("VPN-Connect-${java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())}.${Backup.EXTENSION}")
            return
        }
        val file = importFile ?: return
        backupPrompt = prompt.copy(busy = true, error = null)
        thread(name = "backup-import") {
            val result = withMinimumDuration { runCatching { Backup.decrypt(file, passphrase) } }
            runOnUiThread {
                result.onSuccess(::restoreBackup).onFailure { e ->
                    val message = when ((e as? BackupException)?.kind) {
                        BackupException.Kind.WrongPassphrase -> R.string.backup_err_wrong
                        BackupException.Kind.Unsupported -> R.string.backup_err_unsupported
                        BackupException.Kind.NotBackup -> R.string.backup_err_not
                        else -> R.string.backup_err_damaged
                    }
                    backupPrompt = backupPrompt?.copy(busy = false, error = message)
                }
            }
        }
    }

    /** Fast phones finish in a blink; holding the working state briefly lets the loading animation register. */
    private fun <T> withMinimumDuration(block: () -> T): T {
        val start = android.os.SystemClock.elapsedRealtime()
        return block().also { Thread.sleep((900 - (android.os.SystemClock.elapsedRealtime() - start)).coerceAtLeast(0)) }
    }

    /** Shows the success state in the popup for a moment, then closes it. */
    private fun finishBackup(message: String, then: () -> Unit = {}) {
        backupPrompt = backupPrompt?.copy(busy = false, error = null, done = message)
        window.decorView.postDelayed({
            backupPrompt = null
            then()
        }, 1300)
    }

    /** Replaces the whole setup with the backup, the same way the macOS and Windows apps do. */
    private fun restoreBackup(b: BackupData) {
        importFile = null
        ProfileStore.save(
            this,
            Profile(
                id = activeId,
                name = b.displayName.ifEmpty { saved.name },
                accent = b.accent.ifEmpty { saved.accent },
                username = b.username, password = b.password, totpSeed = b.totpSeed,
                host = b.host, port = b.port, proto = if (b.proto == "udp") "udp" else "tcp-client",
                ovpn = b.profileContent.orEmpty(),
            ),
        )
        reloadProfiles()
        draft = saved
        settingsMessage = null
        themeMode = when (b.theme) { "light" -> 1; "dark" -> 2; else -> 0 }
        prefs.edit().putInt("theme", themeMode).apply()
        val source = when (b.exportedFrom) { "macos" -> "macOS"; "windows" -> "Windows"; "android" -> "Android"; else -> b.exportedFrom.ifEmpty { "VPN Connect" } }
        // The language switch can rebuild the activity on Android 12, so it waits until the popup has closed.
        finishBackup(getString(R.string.backup_restored, source)) {
            changeLanguage(AppLanguage.entries.firstOrNull { it.tag == b.language } ?: AppLanguage.System)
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
        ProfileStore.save(this, draft.copy(id = activeId))
        reloadProfiles()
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
            Phase.Disconnected -> if (saved.problem() != null) openSettings() else requestConnect()
            else -> OvpnService.disconnect(this)
        }
    }

    /** A manual connect can ask for the device unlock first; automatic flows never prompt. */
    private fun requestConnect() {
        val allowed = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (!lockConnect || BiometricManager.from(this).canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) {
            continueConnect()
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = continueConnect()
            override fun onAuthenticationError(code: Int, message: CharSequence) {
                if (code != BiometricPrompt.ERROR_USER_CANCELED && code != BiometricPrompt.ERROR_CANCELED && code != BiometricPrompt.ERROR_NEGATIVE_BUTTON)
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
            }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.lock_prompt_title))
            .setAllowedAuthenticators(allowed)
            .build())
    }

    private fun continueConnect() {
        val needsAsk = Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !prefs.getBoolean("asked_notifications", false)
        if (needsAsk) {
            prefs.edit().putBoolean("asked_notifications", true).apply()
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else prepareAndConnect()
    }

    /** prepare() is also what kicks out whichever other VPN app currently holds the tunnel. */
    private fun prepareAndConnect() {
        val consent = VpnService.prepare(this)
        if (consent != null) vpnConsent.launch(consent) else OvpnService.connect(this)
    }
}
