package id.fauzi.vpnconnect

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PersistableBundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

private val FieldShape = RoundedCornerShape(16.dp)

@Composable
fun SettingsScreen(
    draft: Profile, p: Palette, message: String?, language: AppLanguage, vpnActive: Boolean,
    autoUpdate: Boolean, update: UpdateUi, installedVersion: String, excludedCount: Int,
    lockConnect: Boolean, onLockConnect: (Boolean) -> Unit,
    onAutoUpdate: (Boolean) -> Unit, onCheckUpdate: () -> Unit, onUpdate: (Release) -> Unit,
    onExportBackup: () -> Unit, onImportBackup: () -> Unit, onOpenApps: () -> Unit,
    profiles: List<Profile>, activeId: String,
    onSelectProfile: (String) -> Unit, onAddProfile: () -> Unit, onDeleteProfile: () -> Unit,
    onNameChange: (String) -> Unit, onAccentChange: (AccentID) -> Unit,
    onLanguage: (AppLanguage) -> Unit, onChange: (Profile) -> Unit, onImport: () -> Unit, onSave: () -> Unit, onBack: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Backdrop(p, 0.6f, moving = vpnActive)
        Column(
            Modifier.fillMaxSize().graphicsLayer().verticalScroll(rememberScrollState()).systemBarsPadding().imePadding().padding(horizontal = 20.dp),
        ) {
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(stringResource(R.string.back), p, onBack) { drawBackChevron(p.text) }
                Spacer(Modifier.width(12.dp))
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(R.drawable.snail),
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.settings), color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(22.dp))
            Section(stringResource(R.string.section_profiles), p, icon = { drawProfiles(it) }) {
                profiles.forEach { prof ->
                    val selected = prof.id == activeId
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (selected) p.accent.copy(alpha = 0.12f) else Color.Transparent)
                            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.profile_pick_cd)) { onSelectProfile(prof.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(prof.displayName, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(prof.subtitle, color = p.textDim, fontSize = 12.sp, style = Tabular, maxLines = 1)
                        }
                        if (selected) Canvas(Modifier.size(16.dp)) { drawCheckCircle(p.accent, p.onAccent) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Field(stringResource(R.string.profile_name), draft.name, p) { onNameChange(it) }
                Text(stringResource(R.string.profile_name_hint), color = p.textDim, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.profile_color), color = p.textDim, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val accentNames = mapOf(
                        AccentID.Orange to R.string.accent_orange, AccentID.Blue to R.string.accent_blue,
                        AccentID.Purple to R.string.accent_purple, AccentID.Red to R.string.accent_red,
                        AccentID.Yellow to R.string.accent_yellow, AccentID.Green to R.string.accent_green,
                        AccentID.Gray to R.string.accent_gray,
                    )
                    AccentID.entries.forEach { accent ->
                        val t = ThemeTokens.tokens(accent, dark = false)
                        val chosen = draft.accentID == accent
                        Box(
                            Modifier.size(30.dp).clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(t.accent), Color(t.accentEnd))))
                                .border(1.5.dp, if (chosen) p.accent else p.text.copy(alpha = 0.14f), CircleShape)
                                .clickable(role = Role.Button, onClickLabel = stringResource(accentNames.getValue(accent))) { onAccentChange(accent) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.profile_hint), color = p.textDim, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionPill(stringResource(R.string.profile_add), p, Modifier.weight(1f), onClick = onAddProfile)
                    ActionPill(
                        stringResource(R.string.profile_delete), p,
                        Modifier.weight(1f).graphicsLayer { alpha = if (profiles.size > 1) 1f else 0.4f },
                    ) { if (profiles.size > 1) onDeleteProfile() }
                }
            }

            Spacer(Modifier.height(16.dp))
            Section(stringResource(R.string.section_language), p, icon = { drawGlobe(it) }) {
                LanguagePicker(language, p, onLanguage)
            }

            Spacer(Modifier.height(16.dp))
            Section(stringResource(R.string.section_profile), p, icon = { drawDoc(it) }) {
                Text(
                    if (draft.ovpn.isBlank()) stringResource(R.string.profile_none)
                    else stringResource(R.string.profile_installed, fmtBytes(draft.ovpn.length.toDouble())),
                    color = p.textDim, fontSize = 14.sp,
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 50.dp).glass(p, CircleShape).clickable(role = Role.Button, onClick = onImport),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(if (draft.ovpn.isBlank()) R.string.import_ovpn else R.string.replace_ovpn), color = p.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(16.dp))
            Section(stringResource(R.string.section_account), p, icon = { drawPerson(it) }) {
                Field(stringResource(R.string.field_username), draft.username, p) { onChange(draft.copy(username = it)) }
                Field(stringResource(R.string.field_password), draft.password, p, secret = true) { onChange(draft.copy(password = it)) }
                Field(stringResource(R.string.field_seed), draft.totpSeed, p, secret = true, capitalize = true) { onChange(draft.copy(totpSeed = it)) }
                TotpNow(draft.totpSeed, p)
                Text(stringResource(R.string.totp_hint), color = p.textDim, fontSize = 13.sp)
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.lock_to_connect), color = p.text, fontSize = 16.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(R.string.lock_to_connect_hint), color = p.textDim, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = lockConnect, onCheckedChange = onLockConnect,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White, checkedTrackColor = p.accent, checkedBorderColor = Color.Transparent,
                            uncheckedThumbColor = p.textDim, uncheckedTrackColor = p.text.copy(alpha = 0.10f), uncheckedBorderColor = p.text.copy(alpha = 0.25f),
                        ),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Section(stringResource(R.string.section_server), p, icon = { drawServer(it) }) {
                Field(stringResource(R.string.field_host), draft.host, p, keyboard = KeyboardType.Uri) { onChange(draft.copy(host = it)) }
                Field(stringResource(R.string.field_port), draft.port, p, keyboard = KeyboardType.Number) { onChange(draft.copy(port = it.filter(Char::isDigit))) }
                Text(stringResource(R.string.protocol), color = p.textDim, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Segmented(listOf("TCP" to "tcp-client", "UDP" to "udp"), draft.proto, p, describe = { label, selected ->
                    stringResource(if (selected) R.string.protocol_cd_selected else R.string.protocol_cd, label)
                }) { onChange(draft.copy(proto = it)) }
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.remote_hint), color = p.textDim, fontSize = 13.sp)
            }

            Spacer(Modifier.height(16.dp))
            Section(stringResource(R.string.section_apps), p, icon = { drawApps(it) }) {
                Text(stringResource(R.string.apps_section_hint), color = p.textDim, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.apps_selected_count, excludedCount),
                        color = if (excludedCount > 0) p.text else p.textDim, fontSize = 14.sp, modifier = Modifier.weight(1f),
                    )
                    ActionPill(stringResource(R.string.apps_choose), p, onClick = onOpenApps)
                }
            }

            Spacer(Modifier.height(16.dp))
            Section(stringResource(R.string.section_backup), p, icon = { drawLock(it) }) {
                Text(stringResource(R.string.backup_hint), color = p.textDim, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionPill(stringResource(R.string.backup_import), p, Modifier.weight(1f), icon = { drawTrayDown(it) }, onClick = onImportBackup)
                    ActionPill(stringResource(R.string.backup_export), p, Modifier.weight(1f), icon = { drawTrayUp(it) }, onClick = onExportBackup)
                }
            }

            Spacer(Modifier.height(16.dp))
            Section(stringResource(R.string.section_network), p, icon = { drawWifi(it) }) {
                Text(stringResource(R.string.net_repair_title), color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.net_repair_hint), color = p.textDim, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                NetworkRepairRow(vpnActive, p)
            }

            Spacer(Modifier.height(16.dp))
            Section(stringResource(R.string.section_updates), p, icon = { drawTrayDown(it) }) {
                UpdatesSection(autoUpdate, update, installedVersion, p, onAutoUpdate, onCheckUpdate, onUpdate)
            }

            var showChangelog by rememberSaveable { mutableStateOf(false) }
            Spacer(Modifier.height(16.dp))
            Section(stringResource(R.string.section_changelog), p, icon = { drawDoc(it) }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.updated_version, installedVersion), color = p.text, fontSize = 14.sp, style = Tabular, modifier = Modifier.weight(1f))
                    ActionPill(stringResource(R.string.changelog_open), p) { showChangelog = true }
                }
            }
            if (showChangelog) ChangelogDialog(installedVersion, p) { showChangelog = false }

            Spacer(Modifier.height(16.dp))
            val context = LocalContext.current
            Section(stringResource(R.string.section_help), p, icon = { drawInfo(it) }) {
                Text(stringResource(R.string.help_hint), color = p.textDim, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionPill("FAQ", p, Modifier.weight(1f), icon = { drawInfo(it) }) { openHelp(context, "faq.html") }
                    ActionPill(stringResource(R.string.help_privacy), p, Modifier.weight(1f), icon = { drawLock(it) }) { openHelp(context, "privacy.html") }
                    ActionPill(stringResource(R.string.help_terms), p, Modifier.weight(1f), icon = { drawDoc(it) }) { openHelp(context, "terms.html") }
                }
            }

            Spacer(Modifier.height(18.dp))
            if (message != null) {
                Text(message, color = p.danger, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 4.dp))
                Spacer(Modifier.height(10.dp))
            }
            Box(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(p.accent, p.accentEnd)))
                    .clickable(role = Role.Button, onClick = onSave),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.save), color = p.onAccent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(22.dp))
            val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.footer), color = p.textDim, fontSize = 12.sp)
                Spacer(Modifier.width(8.dp))
                DotIcon(p.textDim, 3.dp)
                Spacer(Modifier.width(8.dp))
                Text("v${version.orEmpty()}", color = p.textDim, fontSize = 12.sp, style = Tabular)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

private enum class RepairState { Idle, Working, Ok, Failed }

/** "Restore internet": re-validates the current network, then confirms the internet answers. */
@Composable
private fun NetworkRepairRow(vpnActive: Boolean, p: Palette) {
    var state by remember { mutableStateOf(RepairState.Idle) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        when (state) {
            RepairState.Working -> {
                CircularProgressIndicator(Modifier.size(14.dp), color = p.accent, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.net_repair_working), color = p.textDim, fontSize = 13.sp, modifier = Modifier.weight(1f))
            }
            RepairState.Ok, RepairState.Failed -> {
                val ok = state == RepairState.Ok
                Canvas(Modifier.size(14.dp)) { if (ok) drawCheckCircle(p.accent, p.onAccent) else drawWarning(p.danger) }
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(if (ok) R.string.net_repair_ok else R.string.net_repair_fail),
                    color = if (ok) p.text else p.danger, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f),
                )
            }
            RepairState.Idle -> {
                if (vpnActive) {
                    Canvas(Modifier.size(14.dp)) { drawInfo(p.textDim) }
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.net_repair_disconnect), color = p.textDim, fontSize = 13.sp, modifier = Modifier.weight(1f))
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        val enabled = !vpnActive && state != RepairState.Working
        ActionPill(
            stringResource(R.string.net_repair_button), p,
            Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.5f },
            accent = true,
        ) {
            if (enabled) {
                state = RepairState.Working
                scope.launch { state = if (NetRepair.run(context)) RepairState.Ok else RepairState.Failed }
            }
        }
    }
}

private fun DrawScope.drawCheckCircle(c: Color, mark: Color) {
    drawCircle(c)
    drawPath(
        Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.52f)
            lineTo(size.width * 0.44f, size.height * 0.68f)
            lineTo(size.width * 0.74f, size.height * 0.34f)
        },
        mark, style = Stroke(size.width * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawInfo(c: Color) {
    val w = size.width
    drawCircle(c, style = Stroke(w * 0.1f))
    drawLine(c, Offset(w * 0.5f, w * 0.44f), Offset(w * 0.5f, w * 0.72f), w * 0.1f, StrokeCap.Round)
    drawCircle(c, w * 0.06f, Offset(w * 0.5f, w * 0.26f))
}

private fun DrawScope.drawWarning(c: Color) {
    val w = size.width
    drawPath(Path().apply { moveTo(w * 0.5f, 0f); lineTo(w, w * 0.92f); lineTo(0f, w * 0.92f); close() }, c)
    drawLine(Color.White, Offset(w * 0.5f, w * 0.34f), Offset(w * 0.5f, w * 0.6f), w * 0.11f, StrokeCap.Round)
    drawCircle(Color.White, w * 0.06f, Offset(w * 0.5f, w * 0.76f))
}

@Composable
private fun Section(
    title: String,
    p: Palette,
    icon: (DrawScope.(Color) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth().glass(p, CardShape).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(p.accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(16.dp)) { icon(p.down) }
                }
                Spacer(Modifier.width(10.dp))
            }
            Text(title, color = p.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

private fun DrawScope.drawGlobe(c: Color) {
    val s = Stroke(size.width * 0.11f, cap = StrokeCap.Round)
    drawCircle(c, radius = size.minDimension * 0.44f, style = s)
    drawLine(c, Offset(size.width * 0.08f, size.height * 0.5f), Offset(size.width * 0.92f, size.height * 0.5f), strokeWidth = size.width * 0.1f)
    drawOval(c, topLeft = Offset(size.width * 0.28f, size.height * 0.06f), size = androidx.compose.ui.geometry.Size(size.width * 0.44f, size.height * 0.88f), style = s)
}

private fun DrawScope.drawProfiles(c: Color) {
    val s = Stroke(size.width * 0.10f, cap = StrokeCap.Round)
    val r = androidx.compose.ui.geometry.CornerRadius(size.width * 0.14f)
    drawRoundRect(c, topLeft = Offset(size.width * 0.34f, size.height * 0.06f), size = androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.68f), cornerRadius = r, style = s)
    drawRoundRect(c, topLeft = Offset(size.width * 0.10f, size.height * 0.26f), size = androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.68f), cornerRadius = r, style = s)
}

private fun DrawScope.drawPerson(c: Color) {
    val s = Stroke(size.width * 0.11f, cap = StrokeCap.Round)
    drawCircle(c, radius = size.width * 0.20f, center = Offset(size.width * 0.5f, size.height * 0.30f), style = s)
    drawArc(c, startAngle = 200f, sweepAngle = 140f, useCenter = false,
        topLeft = Offset(size.width * 0.14f, size.height * 0.56f),
        size = androidx.compose.ui.geometry.Size(size.width * 0.72f, size.height * 0.56f), style = s)
}

private fun DrawScope.drawServer(c: Color) {
    val s = Stroke(size.width * 0.10f)
    val r = androidx.compose.ui.geometry.CornerRadius(size.width * 0.12f)
    drawRoundRect(c, topLeft = Offset(size.width * 0.08f, size.height * 0.14f), size = androidx.compose.ui.geometry.Size(size.width * 0.84f, size.height * 0.30f), cornerRadius = r, style = s)
    drawRoundRect(c, topLeft = Offset(size.width * 0.08f, size.height * 0.56f), size = androidx.compose.ui.geometry.Size(size.width * 0.84f, size.height * 0.30f), cornerRadius = r, style = s)
    drawCircle(c, radius = size.width * 0.055f, center = Offset(size.width * 0.24f, size.height * 0.29f))
    drawCircle(c, radius = size.width * 0.055f, center = Offset(size.width * 0.24f, size.height * 0.71f))
}

private fun DrawScope.drawApps(c: Color) {
    val s = Stroke(size.width * 0.10f)
    val box = androidx.compose.ui.geometry.Size(size.width * 0.34f, size.height * 0.34f)
    val r = androidx.compose.ui.geometry.CornerRadius(size.width * 0.10f)
    drawRoundRect(c, Offset(size.width * 0.10f, size.height * 0.10f), box, r, style = s)
    drawRoundRect(c, Offset(size.width * 0.56f, size.height * 0.10f), box, r, style = s)
    drawRoundRect(c, Offset(size.width * 0.10f, size.height * 0.56f), box, r, style = s)
    drawRoundRect(c, Offset(size.width * 0.56f, size.height * 0.56f), box, r, style = s)
}

private fun DrawScope.drawWifi(c: Color) {
    val s = Stroke(size.width * 0.11f, cap = StrokeCap.Round)
    drawArc(c, 220f, 100f, false, Offset(size.width * 0.04f, size.height * 0.18f), androidx.compose.ui.geometry.Size(size.width * 0.92f, size.height * 0.92f), style = s)
    drawArc(c, 225f, 90f, false, Offset(size.width * 0.22f, size.height * 0.38f), androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.56f), style = s)
    drawCircle(c, radius = size.width * 0.08f, center = Offset(size.width * 0.50f, size.height * 0.78f))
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
            cursorBrush = SolidColor(p.accent),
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
                Text(stringResource(if (shown) R.string.hide else R.string.show), color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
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
    Text(stringResource(R.string.totp_now), color = p.textDim, fontSize = 13.sp)
    Spacer(Modifier.height(6.dp))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).glass(p, FieldShape).padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (code == null) {
            Text(stringResource(R.string.totp_invalid), color = p.textDim, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
        } else {
            val codeDescription = stringResource(R.string.totp_cd, code.toList().joinToString(" "))
            val totpLabel = stringResource(R.string.totp_now)
            Text(
                code.take(3) + " " + code.drop(3), color = p.text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                style = Tabular, letterSpacing = 2.sp,
                modifier = Modifier.semantics { contentDescription = codeDescription },
            )
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.seconds_left, Totp.secondsToNextWindow(unix).toInt()), color = p.textDim, fontSize = 13.sp, style = Tabular, modifier = Modifier.weight(1f))
            Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button) {
                    val clip = ClipData.newPlainText(totpLabel, code).apply {
                        // Keeps the code out of the clipboard preview on Android 13+.
                        description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
                    }
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
                    copied = true
                }.padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(if (copied) R.string.copied else R.string.copy), color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}

/** Pill row of mutually exclusive options; the selected one gets the accent gradient. */
@Composable
private fun <T> Segmented(
    options: List<Pair<String, T>>, selected: T, p: Palette,
    describe: @Composable (label: String, selected: Boolean) -> String = { label, _ -> label },
    onSelect: (T) -> Unit,
) {
    Row(Modifier.fillMaxWidth().glass(p, CircleShape).padding(4.dp)) {
        options.forEach { (label, value) ->
            val isSelected = selected == value
            val description = describe(label, isSelected)
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(CircleShape)
                    .background(if (isSelected) Brush.horizontalGradient(listOf(p.accent, p.accentEnd)) else SolidColor(Color.Transparent))
                    .clickable(role = Role.RadioButton) { onSelect(value) }
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (isSelected) p.onAccent else p.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

/** One row showing the current language; tapping it opens a small popup menu with the choices. */
@Composable
private fun LanguagePicker(selected: AppLanguage, p: Palette, onSelect: (AppLanguage) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).glass(p, FieldShape)
                .clickable(role = Role.DropdownList) { open = true }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(selected.label), color = p.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Canvas(Modifier.size(14.dp)) {
                val chevron = Path().apply {
                    moveTo(size.width * 0.15f, size.height * 0.35f)
                    lineTo(size.width * 0.5f, size.height * 0.7f)
                    lineTo(size.width * 0.85f, size.height * 0.35f)
                }
                drawPath(chevron, p.textDim, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = FieldShape,
            containerColor = p.bgTop,
            border = BorderStroke(1.dp, p.edgeHi),
        ) {
            AppLanguage.entries.forEach { language ->
                val isSelected = language == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(language.label), color = p.text, fontSize = 16.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    trailingIcon = {
                        if (isSelected) Canvas(Modifier.size(16.dp)) {
                            val check = Path().apply {
                                moveTo(size.width * 0.12f, size.height * 0.52f)
                                lineTo(size.width * 0.38f, size.height * 0.76f)
                                lineTo(size.width * 0.88f, size.height * 0.24f)
                            }
                            drawPath(check, p.accent, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    },
                    onClick = {
                        open = false
                        onSelect(language)
                    },
                    modifier = Modifier.widthIn(min = 220.dp),
                )
            }
        }
    }
}

@Composable
private fun UpdatesSection(
    auto: Boolean, update: UpdateUi, installedVersion: String, p: Palette,
    onAuto: (Boolean) -> Unit, onCheck: () -> Unit, onUpdate: (Release) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.auto_update), color = p.text, fontSize = 16.sp)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.auto_update_hint), color = p.textDim, fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = auto, onCheckedChange = onAuto,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = p.accent, checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = p.textDim, uncheckedTrackColor = p.text.copy(alpha = 0.10f), uncheckedBorderColor = p.text.copy(alpha = 0.25f),
            ),
        )
    }
    Spacer(Modifier.height(14.dp))
    val release = (update as? UpdateUi.Available)?.release ?: (update as? UpdateUi.Failed)?.release
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            when (update) {
                UpdateUi.Checking -> stringResource(R.string.update_checking)
                UpdateUi.UpToDate -> stringResource(R.string.update_latest)
                is UpdateUi.Available -> stringResource(R.string.update_available_title, update.release.version)
                is UpdateUi.Downloading -> stringResource(R.string.update_downloading, (update.progress * 100).toInt())
                is UpdateUi.Installing -> stringResource(R.string.update_installing)
                is UpdateUi.Failed -> stringResource(update.message)
                UpdateUi.Idle -> stringResource(R.string.installed_version, installedVersion)
            },
            color = if (update is UpdateUi.Failed) p.danger else p.textDim, fontSize = 14.sp,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        when {
            release != null -> ActionPill(stringResource(R.string.update_now), p, accent = true) { onUpdate(release) }
            update !is UpdateUi.Downloading && update !is UpdateUi.Installing && update != UpdateUi.Checking ->
                ActionPill(stringResource(R.string.check_now), p, onClick = onCheck)
        }
    }
}

private fun DrawScope.drawDoc(c: Color) {
    val w = size.width
    drawRoundRect(c, Offset(w * 0.22f, w * 0.1f), androidx.compose.ui.geometry.Size(w * 0.56f, w * 0.8f), androidx.compose.ui.geometry.CornerRadius(w * 0.1f), style = Stroke(w * 0.09f))
    drawLine(c, Offset(w * 0.36f, w * 0.38f), Offset(w * 0.64f, w * 0.38f), w * 0.08f, StrokeCap.Round)
    drawLine(c, Offset(w * 0.36f, w * 0.55f), Offset(w * 0.64f, w * 0.55f), w * 0.08f, StrokeCap.Round)
    drawLine(c, Offset(w * 0.36f, w * 0.72f), Offset(w * 0.56f, w * 0.72f), w * 0.08f, StrokeCap.Round)
}

private fun openHelp(context: Context, page: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://fauzi.is-a.dev/vpn-connect/$page")))
    }
}
