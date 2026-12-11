package id.fauzi.vpnconnect

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

enum class BackupMode { Export, Import }

data class BackupPrompt(val mode: BackupMode, val busy: Boolean = false, @StringRes val error: Int? = null)

private val DialogShape = RoundedCornerShape(32.dp)
private val FieldShape = RoundedCornerShape(14.dp)
private val OnAccent = Color(0xFF2A1602)

/** Passphrase popup for .vpnc export/import; same layout and wording as the macOS and Windows apps. */
@Composable
fun BackupDialog(prompt: BackupPrompt, p: Palette, onSubmit: (String) -> Unit, onCancel: () -> Unit) {
    var pass by remember { mutableStateOf("") }
    val export = prompt.mode == BackupMode.Export
    val longEnough = pass.length >= Backup.MIN_PASSPHRASE
    val ready = !prompt.busy && pass.length >= (if (export) Backup.MIN_PASSPHRASE else 1)
    val submit = { if (ready) onSubmit(pass) }
    Dialog(
        onDismissRequest = { if (!prompt.busy) onCancel() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = !prompt.busy, dismissOnBackPress = !prompt.busy),
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth()
                .clip(DialogShape)
                .background(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom)))
                .background(Brush.radialGradient(listOf(p.blobs[0].copy(alpha = p.blobs[0].alpha * 0.55f), p.bgTop.copy(alpha = 0f)), radius = 700f))
                .border(1.dp, Brush.verticalGradient(listOf(p.edgeHi, p.edgeLo)), DialogShape)
                .padding(24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(46.dp).shadow(10.dp, CircleShape, ambientColor = AccentOrange, spotColor = AccentOrange)
                        .background(Brush.linearGradient(listOf(AccentOrange, AccentYellow)), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(22.dp)) { if (export) drawLock(OnAccent) else drawTrayDown(OnAccent) }
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        stringResource(if (export) R.string.backup_export_title else R.string.backup_import_title),
                        color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(if (export) R.string.backup_export_sub else R.string.backup_import_sub),
                        color = p.textDim, fontSize = 14.sp,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            PassphraseField(
                pass, stringResource(if (export) R.string.backup_create_pass else R.string.backup_file_pass), p,
                enabled = !prompt.busy, onDone = submit,
            ) { pass = it }
            Spacer(Modifier.height(8.dp))
            if (export) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val tint by animateColorAsState(if (longEnough) AccentOrange else p.textDim, label = "tick")
                    Canvas(Modifier.size(14.dp)) {
                        if (longEnough) {
                            drawCircle(tint)
                            drawPath(
                                Path().apply {
                                    moveTo(size.width * 0.28f, size.height * 0.52f)
                                    lineTo(size.width * 0.44f, size.height * 0.67f)
                                    lineTo(size.width * 0.73f, size.height * 0.36f)
                                },
                                OnAccent, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        } else {
                            drawCircle(tint, style = Stroke(1.3.dp.toPx()))
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.backup_export_hint), color = p.textDim, fontSize = 12.sp)
                }
            } else {
                Text(stringResource(R.string.backup_import_hint), color = p.textDim, fontSize = 12.sp)
            }
            AnimatedVisibility(prompt.error != null, enter = fadeIn(), exit = fadeOut()) {
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(14.dp)) { drawWarning(p.danger) }
                    Spacer(Modifier.width(6.dp))
                    Text(prompt.error?.let { stringResource(it) }.orEmpty(), color = p.danger, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionPill(stringResource(R.string.cancel), p, Modifier.weight(1f)) { if (!prompt.busy) onCancel() }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(CircleShape)
                        .graphicsLayer { alpha = if (ready || prompt.busy) 1f else 0.5f }
                        .background(Brush.horizontalGradient(listOf(AccentOrange, AccentYellow)))
                        .clickable(enabled = ready, role = Role.Button, onClick = submit),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (prompt.busy) {
                            CircularProgressIndicator(Modifier.size(14.dp), color = OnAccent, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            stringResource(
                                when {
                                    prompt.busy && export -> R.string.backup_working
                                    prompt.busy -> R.string.backup_opening
                                    export -> R.string.backup_do_export
                                    else -> R.string.backup_do_import
                                },
                            ),
                            color = OnAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** One field, a key icon, an eye button to show what was typed, and an accent ring while focused. */
@Composable
private fun PassphraseField(
    value: String, placeholder: String, p: Palette, enabled: Boolean, onDone: () -> Unit, onChange: (String) -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val ring = if (focused) Brush.horizontalGradient(listOf(AccentOrange, AccentYellow)) else SolidColor(p.text.copy(alpha = 0.14f))
    Row(
        Modifier.fillMaxWidth().height(52.dp).clip(FieldShape).background(p.glassTop)
            .border(if (focused) 2.dp else 1.dp, ring, FieldShape)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(16.dp)) { drawKey(if (focused) AccentOrange else p.textDim) }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(placeholder, color = p.textDim, fontSize = 15.sp)
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true, enabled = enabled,
                interactionSource = interaction,
                textStyle = TextStyle(
                    color = p.text,
                    fontSize = if (visible || value.isEmpty()) 15.sp else 22.sp,
                    fontFamily = if (visible) FontFamily.Monospace else FontFamily.Default,
                    letterSpacing = if (visible) 0.sp else 1.sp,
                ),
                cursorBrush = SolidColor(AccentOrange),
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (visible) KeyboardType.Text else KeyboardType.Password,
                    autoCorrectEnabled = false, imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = placeholder },
            )
        }
        val eyeLabel = stringResource(if (visible) R.string.pass_hide else R.string.pass_show)
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .clickable(role = Role.Button) { visible = !visible; focus.requestFocus() }
                .semantics { contentDescription = eyeLabel },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(20.dp)) { drawEye(p.textDim, crossed = visible) }
        }
    }
}

private fun DrawScope.drawLock(c: Color) {
    val w = size.width
    val h = size.height
    drawArc(c, 180f, 180f, false, Offset(w * 0.28f, h * 0.08f), Size(w * 0.44f, h * 0.5f), style = Stroke(w * 0.11f, cap = StrokeCap.Round))
    drawRoundRect(c, Offset(w * 0.16f, h * 0.4f), Size(w * 0.68f, h * 0.52f), CornerRadius(w * 0.12f))
}

private fun DrawScope.drawTrayDown(c: Color) {
    val w = size.width
    val h = size.height
    val s = Stroke(w * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawLine(c, Offset(w * 0.5f, h * 0.08f), Offset(w * 0.5f, h * 0.55f), w * 0.1f, StrokeCap.Round)
    drawPath(Path().apply { moveTo(w * 0.32f, h * 0.38f); lineTo(w * 0.5f, h * 0.56f); lineTo(w * 0.68f, h * 0.38f) }, c, style = s)
    drawPath(Path().apply { moveTo(w * 0.1f, h * 0.6f); lineTo(w * 0.1f, h * 0.9f); lineTo(w * 0.9f, h * 0.9f); lineTo(w * 0.9f, h * 0.6f) }, c, style = s)
}

private fun DrawScope.drawKey(c: Color) {
    val w = size.width
    val s = w * 0.12f
    drawCircle(c, w * 0.22f, Offset(w * 0.3f, w * 0.5f), style = Stroke(s))
    drawLine(c, Offset(w * 0.52f, w * 0.5f), Offset(w * 0.95f, w * 0.5f), s, StrokeCap.Round)
    drawLine(c, Offset(w * 0.8f, w * 0.5f), Offset(w * 0.8f, w * 0.72f), s, StrokeCap.Round)
}

private fun DrawScope.drawEye(c: Color, crossed: Boolean) {
    val w = size.width
    val h = size.height
    val s = Stroke(w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(
        Path().apply {
            moveTo(w * 0.05f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.02f, w * 0.95f, h * 0.5f)
            quadraticTo(w * 0.5f, h * 0.98f, w * 0.05f, h * 0.5f)
        },
        c, style = s,
    )
    drawCircle(c, w * 0.13f, Offset(w * 0.5f, h * 0.5f))
    if (crossed) drawLine(c, Offset(w * 0.12f, h * 0.12f), Offset(w * 0.88f, h * 0.88f), w * 0.09f, StrokeCap.Round)
}

private fun DrawScope.drawWarning(c: Color) {
    val w = size.width
    drawPath(Path().apply { moveTo(w * 0.5f, 0f); lineTo(w, w * 0.92f); lineTo(0f, w * 0.92f); close() }, c)
    drawLine(Color.White, Offset(w * 0.5f, w * 0.34f), Offset(w * 0.5f, w * 0.6f), w * 0.11f, StrokeCap.Round)
    drawCircle(Color.White, w * 0.06f, Offset(w * 0.5f, w * 0.76f))
}
