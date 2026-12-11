package id.fauzi.vpnconnect

import android.content.ClipData
import android.content.ClipboardManager
import android.os.PersistableBundle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val FieldShape = RoundedCornerShape(16.dp)
private val OnAccent = Color(0xFF2A1602)

@Composable
fun SettingsScreen(
    draft: Profile, p: Palette, message: String?,
    onChange: (Profile) -> Unit, onImport: () -> Unit, onSave: () -> Unit, onBack: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Backdrop(p, 0.6f)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).systemBarsPadding().imePadding().padding(horizontal = 20.dp),
        ) {
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton("Kembali", p, onBack) { drawBackChevron(p.text) }
                Spacer(Modifier.width(12.dp))
                Text("Pengaturan", color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(22.dp))
            Section("File profil (opsional)", p) {
                Text(
                    if (draft.ovpn.isBlank()) "Tidak wajib. Kalau server Anda memakai sertifikat, impor file .ovpn dari admin VPN."
                    else "Profil terpasang, ${fmtBytes(draft.ovpn.length.toDouble())}. Berisi sertifikat dan kunci, disimpan hanya di HP ini.",
                    color = p.textDim, fontSize = 14.sp,
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 50.dp).glass(p, CircleShape).clickable(role = Role.Button, onClick = onImport),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (draft.ovpn.isBlank()) "Impor file .ovpn" else "Ganti file .ovpn", color = p.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(14.dp))
            Section("Akun", p) {
                Field("Username", draft.username, p) { onChange(draft.copy(username = it)) }
                Field("Password", draft.password, p, secret = true) { onChange(draft.copy(password = it)) }
                Field("TOTP seed (base32)", draft.totpSeed, p, secret = true, capitalize = true) { onChange(draft.copy(totpSeed = it)) }
                TotpNow(draft.totpSeed, p)
                Text("Kode 6 digit dibuat otomatis dari seed ini setiap kali menyambung.", color = p.textDim, fontSize = 13.sp)
            }

            Spacer(Modifier.height(14.dp))
            Section("Server", p) {
                Field("Alamat", draft.host, p, keyboard = KeyboardType.Uri) { onChange(draft.copy(host = it)) }
                Field("Port", draft.port, p, keyboard = KeyboardType.Number) { onChange(draft.copy(port = it.filter(Char::isDigit))) }
                Text("Protokol", color = p.textDim, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().glass(p, CircleShape).padding(4.dp)) {
                    listOf("TCP" to "tcp-client", "UDP" to "udp").forEach { (label, value) ->
                        val selected = draft.proto == value
                        Box(
                            Modifier.weight(1f).heightIn(min = 44.dp).clip(CircleShape)
                                .background(if (selected) Brush.horizontalGradient(listOf(AccentOrange, AccentYellow)) else SolidColor(Color.Transparent))
                                .clickable(role = Role.RadioButton) { onChange(draft.copy(proto = value)) }
                                .semantics { contentDescription = "Protokol $label" + if (selected) ", dipilih" else "" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, color = if (selected) OnAccent else p.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Alamat ini menggantikan baris remote di file .ovpn.", color = p.textDim, fontSize = 13.sp)
            }

            Spacer(Modifier.height(18.dp))
            if (message != null) {
                Text(message, color = p.danger, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 4.dp))
                Spacer(Modifier.height(10.dp))
            }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(AccentOrange, AccentYellow)))
                    .clickable(role = Role.Button, onClick = onSave),
                contentAlignment = Alignment.Center,
            ) {
                Text("Simpan", color = OnAccent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(22.dp))
            val context = LocalContext.current
            val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            Text(
                "Develop by fauzi-is-a.dev  \u00B7  v$version",
                color = p.textDim, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun Section(title: String, p: Palette, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().glass(p, CardShape).padding(20.dp)) {
        Text(title, color = p.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun Field(
    label: String, value: String, p: Palette,
    secret: Boolean = false, capitalize: Boolean = false, keyboard: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    val masked = secret && !shown
    Text(label, color = p.textDim, fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).glass(p, FieldShape).padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            // The mask dots are drawn larger than text so a hidden value is easy to see and count.
            textStyle = if (masked) TextStyle(color = p.text, fontSize = 28.sp, letterSpacing = 1.sp) else TextStyle(color = p.text, fontSize = 16.sp),
            cursorBrush = SolidColor(AccentOrange),
            visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (secret) KeyboardType.Password else keyboard,
                autoCorrectEnabled = false,
                capitalization = if (capitalize) KeyboardCapitalization.Characters else KeyboardCapitalization.None,
            ),
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
        )
        if (secret) {
            Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button) { shown = !shown }.padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (shown) "Tutup" else "Lihat", color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}

/** The code the app would send right now, with the time left before it changes. */
@Composable
private fun TotpNow(seed: String, p: Palette) {
    val context = LocalContext.current
    val unix by produceState(System.currentTimeMillis() / 1000) {
        while (true) {
            value = System.currentTimeMillis() / 1000
            delay(250)
        }
    }
    val code = remember(seed, unix / 30) { runCatching { Totp.code(seed, unix) }.getOrNull() }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    Text("Kode TOTP saat ini", color = p.textDim, fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).glass(p, FieldShape).padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (code == null) {
            Text("Isi TOTP seed yang benar untuk melihat kodenya.", color = p.textDim, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
        } else {
            Text(
                code.take(3) + " " + code.drop(3), color = p.text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                style = Tabular, letterSpacing = 2.sp,
                modifier = Modifier.semantics { contentDescription = "Kode TOTP " + code.toList().joinToString(" ") },
            )
            Spacer(Modifier.width(12.dp))
            Text("${Totp.secondsToNextWindow(unix)} dtk", color = p.textDim, fontSize = 13.sp, style = Tabular, modifier = Modifier.weight(1f))
            Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button) {
                    val clip = ClipData.newPlainText("Kode TOTP", code).apply {
                        // Keeps the code out of the clipboard preview on Android 13+.
                        description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                    }
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
                    copied = true
                }.padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (copied) "Tersalin" else "Salin", color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}
