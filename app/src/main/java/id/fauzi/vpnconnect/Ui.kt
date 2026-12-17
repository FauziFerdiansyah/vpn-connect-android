package id.fauzi.vpnconnect

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.SystemClock
import android.widget.ImageView
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.annotation.StringRes
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.math.sin

enum class ThemeMode(@StringRes val label: Int) { System(R.string.theme_auto), Light(R.string.theme_light), Dark(R.string.theme_dark) }

class Palette(
    val bgTop: Color, val bgBottom: Color,
    val blobs: List<Color>,
    val text: Color, val textDim: Color,
    val glassTop: Color, val glassBottom: Color,
    val edgeHi: Color, val edgeLo: Color,
    val down: Color, val danger: Color,
    val accent: Color, val accentEnd: Color, val onAccent: Color,
)

/** The whole palette for one profile accent; orange with these exact values is the original brand theme. */
fun paletteFor(accent: AccentID, dark: Boolean): Palette {
    val t = ThemeTokens.tokens(accent, dark)
    return Palette(
        bgTop = Color(t.background), bgBottom = Color(t.surface),
        blobs = t.blobs.map(::Color),
        text = Color(t.ink), textDim = Color(t.inkMuted),
        glassTop = if (dark) Color(0x32FFFFFF) else Color(0xD9FFFFFF),
        glassBottom = if (dark) Color(0x16FFFFFF) else Color(0xA6FFFFFF),
        edgeHi = if (dark) Color(0x66FFFFFF) else Color(0xFFFFFFFF),
        edgeLo = if (dark) Color(0x24808080) else Color(0x66808080),
        down = Color(accent.downloadTrace(dark)), danger = Color(t.danger),
        accent = Color(t.accent), accentEnd = Color(t.accentEnd), onAccent = Color(t.onAccent),
    )
}

val LightPalette = paletteFor(AccentID.Orange, dark = false)
val DarkPalette = paletteFor(AccentID.Orange, dark = true)

/** Smoothly animates between palettes when the theme mode or the profile accent changes. */
@Composable
fun rememberAnimatedPalette(dark: Boolean, accent: AccentID = AccentID.Orange): Palette {
    val target = paletteFor(accent, dark)
    val spec = tween<Color>(260)
    val bgTop by animateColorAsState(target.bgTop, spec, label = "bgTop")
    val bgBottom by animateColorAsState(target.bgBottom, spec, label = "bgBottom")
    val blob0 by animateColorAsState(target.blobs[0], spec, label = "blob0")
    val blob1 by animateColorAsState(target.blobs[1], spec, label = "blob1")
    val blob2 by animateColorAsState(target.blobs[2], spec, label = "blob2")
    val text by animateColorAsState(target.text, spec, label = "text")
    val textDim by animateColorAsState(target.textDim, spec, label = "textDim")
    val glassTop by animateColorAsState(target.glassTop, spec, label = "glassTop")
    val glassBottom by animateColorAsState(target.glassBottom, spec, label = "glassBottom")
    val edgeHi by animateColorAsState(target.edgeHi, spec, label = "edgeHi")
    val edgeLo by animateColorAsState(target.edgeLo, spec, label = "edgeLo")
    val down by animateColorAsState(target.down, spec, label = "down")
    val danger by animateColorAsState(target.danger, spec, label = "danger")
    val ac by animateColorAsState(target.accent, spec, label = "accent")
    val acEnd by animateColorAsState(target.accentEnd, spec, label = "accentEnd")
    val onAc by animateColorAsState(target.onAccent, spec, label = "onAccent")
    return Palette(bgTop, bgBottom, listOf(blob0, blob1, blob2), text, textDim, glassTop, glassBottom, edgeHi, edgeLo, down, danger, ac, acEnd, onAc)
}

val Tabular = TextStyle(fontFeatureSettings = "tnum")
val CardShape = RoundedCornerShape(30.dp)

fun Modifier.glass(p: Palette, shape: Shape) = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(p.glassTop, p.glassBottom)))
    .border(1.dp, Brush.verticalGradient(listOf(p.edgeHi, p.edgeLo)), shape)

/** 1024-based, same wording as the Mac app. */
fun fmtBytes(v: Double): String {
    val units = listOf("B", "KB", "MB", "GB", "TB")
    var value = max(v, 0.0)
    var i = 0
    while (value >= 1024 && i < units.lastIndex) {
        value /= 1024
        i++
    }
    return (if (i == 0 || value >= 100) "%.0f %s" else "%.1f %s").format(value, units[i])
}

fun fmtRate(v: Float) = fmtBytes(v.toDouble()) + "/s"

fun fmtDuration(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
}

/** Seconds of drift so far. The clock eases up to speed when [moving] starts and coasts to a stop when it ends. */
@Composable
private fun rememberDrift(moving: Boolean): FloatState {
    val phase = remember { mutableFloatStateOf(0f) }
    val speed = animateFloatAsState(if (moving) 1f else 0f, tween(1500), label = "drift speed")
    LaunchedEffect(moving) {
        var last = withFrameNanos { it }
        while (moving || speed.value > 0.001f) {
            withFrameNanos { now ->
                // A long gap (app was in the background) must not show up as a jump.
                phase.floatValue += min((now - last) / 1e9f, 0.05f) * speed.value
                last = now
            }
        }
    }
    return phase
}

/**
 * Warm blobs behind the glass. While [moving] each one wanders on its own path (two sine waves per axis with
 * random phases, so it never visibly repeats); otherwise they hold still where they are.
 */
@Composable
fun Backdrop(p: Palette, glow: Float, moving: Boolean = false) {
    val phase = rememberDrift(moving)
    val seeds = remember { FloatArray(BlobHomes.size * 5 + 1) { Random.nextFloat() * 6.2832f } }
    // Own layer: a frame of drift re-records only these four gradients, not the text and cards above.
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        drawRect(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom)))
        val t = phase.floatValue
        fun wander(i: Int, speed: Float) = (sin(t * speed + seeds[i]) + 0.45f * sin(t * speed * 1.63f + seeds[i + 1])) / 1.45f
        BlobHomes.forEachIndexed { i, home ->
            val c = Offset(
                size.width * (home.x + 0.34f * wander(i * 5, 0.36f + 0.06f * i)),
                size.height * (home.y + 0.20f * wander(i * 5 + 2, 0.31f + 0.05f * i)),
            )
            val r = size.width * (0.80f + 0.14f * wander(i * 5 + 4, 0.27f))
            val base = p.blobs[i % p.blobs.size]
            val color = base.copy(alpha = base.alpha * glow)
            drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), c, r), r, c)
        }
    }
}

private val BlobHomes = listOf(Offset(0.85f, 0.10f), Offset(0.08f, 0.42f), Offset(0.80f, 0.88f), Offset(0.25f, 0.70f))

@Composable
fun VpnScreen(
    s: VpnSnapshot, p: Palette, mode: ThemeMode, setupProblem: String?,
    profiles: List<Profile> = emptyList(), activeId: String = "", onSelectProfile: (String) -> Unit = {},
    onCycleTheme: () -> Unit, onOpenSettings: () -> Unit, onOpenLog: () -> Unit, onToggle: () -> Unit,
) {
    val on = s.phase != Phase.Disconnected && s.phase != Phase.Disconnecting
    val busy = s.phase != Phase.Disconnected && s.phase != Phase.Connected
    val glow by animateFloatAsState(if (s.phase == Phase.Connected) 1f else if (on) 0.7f else 0.45f, tween(700), label = "glow")

    Box(Modifier.fillMaxSize()) {
        Backdrop(p, glow, moving = s.phase == Phase.Connected)
        Column(
            Modifier.fillMaxSize().graphicsLayer().verticalScroll(rememberScrollState()).systemBarsPadding().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                HeaderLogo(active = s.phase == Phase.Connected)
                Spacer(Modifier.width(8.dp))
                Text("VPN Connect", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                ThemeButton(mode, p, onCycleTheme)
                Spacer(Modifier.width(8.dp))
                IconButton(stringResource(R.string.settings), p, onOpenSettings) { drawSliders(p.text) }
            }

            // Only multi-profile users see the switcher; a single VPN keeps the panel exactly as before.
            if (profiles.size > 1) {
                Spacer(Modifier.height(12.dp))
                ProfileSwitcher(profiles, activeId, p, onSelectProfile)
            }

            Spacer(Modifier.height(36.dp))
            Text(
                stringResource(
                    when (s.phase) {
                        Phase.Disconnected -> R.string.phase_disconnected
                        Phase.Connecting -> R.string.phase_connecting
                        Phase.Connected -> R.string.phase_connected
                        Phase.Reconnecting -> R.string.phase_reconnecting
                        Phase.Disconnecting -> R.string.phase_disconnecting
                    },
                ),
                color = p.text, fontSize = 36.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            val now by produceState(SystemClock.elapsedRealtime(), s.connectedAt) {
                while (true) {
                    value = SystemClock.elapsedRealtime()
                    delay(1000)
                }
            }
            val error = s.error.takeIf { s.phase == Phase.Disconnected }
            Text(
                text = when {
                    error != null -> error
                    s.phase == Phase.Connected && s.connectedAt != null -> fmtDuration(now - s.connectedAt)
                    s.phase == Phase.Disconnected && setupProblem != null -> stringResource(R.string.setup_problem, setupProblem)
                    s.phase == Phase.Disconnected -> stringResource(R.string.takeover_hint)
                    else -> s.step ?: stringResource(R.string.preparing)
                },
                color = if (error != null) p.danger else p.textDim,
                fontSize = if (s.phase == Phase.Connected) 22.sp else 15.sp,
                style = Tabular, textAlign = TextAlign.Center,
                modifier = Modifier.heightIn(min = 44.dp).padding(horizontal = 12.dp),
            )

            Spacer(Modifier.height(18.dp))
            PowerToggle(on, busy, enabled = s.phase != Phase.Disconnecting, p = p, onClick = onToggle)
            Spacer(Modifier.height(14.dp))
            Text(stringResource(if (on) R.string.tap_disconnect else if (setupProblem != null) R.string.tap_settings else R.string.tap_connect), color = p.textDim, fontSize = 13.sp)

            Spacer(Modifier.height(30.dp))
            TrafficCard(s, p)
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth().glass(p, CardShape).padding(horizontal = 20.dp, vertical = 8.dp)) {
                DetailRow(stringResource(R.string.detail_server), s.server ?: stringResource(R.string.not_connected), p)
                DetailRow(stringResource(R.string.detail_ip), s.localIp ?: stringResource(R.string.none_yet), p)
                DetailRow(stringResource(R.string.total_down), fmtBytes(s.rxTotal.toDouble()), p)
                DetailRow(stringResource(R.string.total_up), fmtBytes(s.txTotal.toDouble()), p)
            }
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).glass(p, CircleShape).clickable(role = Role.Button, onClick = onOpenLog),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.app_log), color = p.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** Which VPN to connect: name on top, user@host:port below, drop-down tinted with the profile's accent. */
@Composable
private fun ProfileSwitcher(profiles: List<Profile>, activeId: String, p: Palette, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val active = profiles.firstOrNull { it.id == activeId } ?: profiles[0]
    Box {
        Row(
            Modifier.fillMaxWidth().glass(p, RoundedCornerShape(20.dp))
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.profile_pick_cd)) { open = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(active.displayName, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(active.subtitle, color = p.textDim, fontSize = 12.sp, style = Tabular, maxLines = 1)
            }
            Canvas(Modifier.size(16.dp)) {
                val w = size.width
                val stroke = Stroke(w * 0.14f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
                drawPath(Path().apply { moveTo(w * 0.2f, w * 0.34f); lineTo(w * 0.5f, w * 0.66f); lineTo(w * 0.8f, w * 0.34f) }, p.accent, style = stroke)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            profiles.forEach { prof ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(prof.displayName, fontWeight = if (prof.id == activeId) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                                Text(prof.subtitle, fontSize = 12.sp, maxLines = 1)
                            }
                            if (prof.id == activeId) {
                                Spacer(Modifier.width(10.dp))
                                Canvas(Modifier.size(14.dp)) {
                                    val w = size.width
                                    val stroke = Stroke(w * 0.14f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
                                    drawPath(Path().apply { moveTo(w * 0.18f, w * 0.52f); lineTo(w * 0.42f, w * 0.74f); lineTo(w * 0.82f, w * 0.28f) }, p.accent, style = stroke)
                                }
                            }
                        }
                    },
                    onClick = { open = false; onSelect(prof.id) },
                )
            }
        }
    }
}

/** Rounded button: glass by default, accent gradient when it is the main action. */
@Composable
fun ActionPill(
    label: String, p: Palette, modifier: Modifier = Modifier, accent: Boolean = false,
    icon: (DrawScope.(Color) -> Unit)? = null, onClick: () -> Unit,
) {
    val ink = if (accent) p.onAccent else p.text
    Box(
        modifier.heightIn(min = 46.dp).clip(CircleShape)
            .then(if (accent) Modifier.background(Brush.horizontalGradient(listOf(p.accent, p.accentEnd))) else Modifier.glass(p, CircleShape))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Canvas(Modifier.size(17.dp)) { icon(ink) }
                Spacer(Modifier.width(8.dp))
            }
            Text(label, color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** The snail logo; while the VPN is up it swaps to the animated turbo snail (same framing, so nothing shifts). */
@Composable
private fun HeaderLogo(active: Boolean) {
    Crossfade(active, animationSpec = tween(400), label = "logo") { on ->
        if (on) {
            TurboSnail(Modifier.size(46.dp))
        } else {
            Image(painterResource(R.drawable.snail), contentDescription = null, modifier = Modifier.size(46.dp))
        }
    }
}

/** Right-pointing arrow drawn as an icon, used wherever text would otherwise carry an arrow character. */
fun DrawScope.drawArrowRight(color: Color) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(w * 0.12f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    drawLine(color, Offset(w * 0.1f, h * 0.5f), Offset(w * 0.88f, h * 0.5f), w * 0.12f, StrokeCap.Round)
    drawPath(Path().apply { moveTo(w * 0.56f, h * 0.2f); lineTo(w * 0.88f, h * 0.5f); lineTo(w * 0.56f, h * 0.8f) }, color, style = stroke)
}

@Composable
fun ArrowIcon(color: Color, modifier: Modifier = Modifier.size(14.dp)) {
    Canvas(modifier) { drawArrowRight(color) }
}

@Composable
fun DotIcon(color: Color, size: androidx.compose.ui.unit.Dp = 4.dp) {
    Box(Modifier.size(size).background(color, CircleShape))
}

/** The animated turbo snail; it only plays while on screen. */
@Composable
fun TurboSnail(modifier: Modifier) {
    val context = LocalContext.current
    val drawable = remember {
        ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.resources, R.raw.snail_turbo)) as AnimatedImageDrawable
    }
    AndroidView(
        factory = { ImageView(it).apply { setImageDrawable(drawable.apply { start() }) } },
        onRelease = { drawable.stop() },
        modifier = modifier,
    )
}

@Composable
private fun DetailRow(label: String, value: String, p: Palette) {
    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = p.textDim, fontSize = 15.sp)
        Text(value, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, style = Tabular)
    }
}

@Composable
private fun ThemeButton(mode: ThemeMode, p: Palette, onClick: () -> Unit) {
    val label = stringResource(mode.label)
    val description = stringResource(R.string.theme_cd, label)
    Row(
        Modifier.glass(p, CircleShape)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.theme_change), onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 16.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val c = center
            val r = size.minDimension / 2
            when (mode) {
                ThemeMode.System -> {
                    drawCircle(p.text, r - 1.dp.toPx(), c, style = Stroke(1.8.dp.toPx()))
                    drawArc(p.text, -90f, 180f, true, Offset(c.x - r + 1.dp.toPx(), c.y - r + 1.dp.toPx()), Size(2 * r - 2.dp.toPx(), 2 * r - 2.dp.toPx()))
                }
                ThemeMode.Light -> {
                    drawCircle(p.text, r * 0.42f, c)
                    for (i in 0 until 8) {
                        val a = Math.toRadians(i * 45.0)
                        val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                        drawLine(p.text, c + dir * (r * 0.68f), c + dir * r, 1.8.dp.toPx(), StrokeCap.Round)
                    }
                }
                ThemeMode.Dark -> {
                    val moon = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r * 0.92f)) }
                    val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(r * 0.45f, -r * 0.35f), r * 0.78f)) }
                    drawPath(Path.combine(PathOperation.Difference, moon, bite), p.text)
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(label, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PowerToggle(on: Boolean, busy: Boolean, enabled: Boolean, p: Palette, onClick: () -> Unit) {
    val t by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.72f, stiffness = 260f), label = "thumb")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "press")
    val haptics = LocalHapticFeedback.current
    val pill = RoundedCornerShape(50)

    val toggleLabel = stringResource(R.string.vpn_toggle_cd)
    val toggleState = stringResource(if (on) R.string.state_on else R.string.state_off)
    Box(
        Modifier.size(212.dp, 112.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .toggleable(on, interaction, indication = null, enabled = enabled, role = Role.Switch) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .semantics {
                contentDescription = toggleLabel
                stateDescription = toggleState
            },
    ) {
        Box(Modifier.matchParentSize().glass(p, pill))
        Box(
            Modifier.matchParentSize().graphicsLayer { alpha = t.coerceIn(0f, 1f) }.clip(pill)
                .background(Brush.horizontalGradient(listOf(p.accent, p.accentEnd)))
                .border(1.dp, Brush.verticalGradient(listOf(Color(0x99FFFFFF), Color(0x1AFFFFFF))), pill),
        )
        Box(
            Modifier.padding(10.dp)
                .offset { IntOffset((t * 100.dp.toPx()).roundToInt(), 0) }
                .size(92.dp).shadow(10.dp, CircleShape).background(Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val glyph = lerp(Color(0xFF8A8076), p.down, t.coerceIn(0f, 1f))
            Canvas(Modifier.size(38.dp)) {
                val stroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
                val inset = 4.dp.toPx()
                drawArc(glyph, -55f, 290f, false, Offset(inset, inset), Size(size.width - 2 * inset, size.height - 2 * inset), style = stroke)
                drawLine(glyph, Offset(center.x, 1.dp.toPx()), Offset(center.x, center.y - 1.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
            }
            if (busy) {
                val angle by rememberInfiniteTransition(label = "spin")
                    .animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "angle")
                Canvas(Modifier.size(78.dp).rotate(angle)) {
                    drawArc(p.accent, 0f, 100f, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
    }
}

@Composable
private fun TrafficCard(s: VpnSnapshot, p: Palette) {
    val live = s.phase == Phase.Connected
    Column(Modifier.fillMaxWidth().glass(p, CardShape).padding(vertical = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RateTile(stringResource(R.string.download), s.rxRate.takeIf { live }, p.down, false, p, Modifier.weight(1f))
            RateTile(stringResource(R.string.upload), s.txRate.takeIf { live }, p.textDim, true, p, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        if (s.history.isEmpty()) {
            Column(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(p.text.copy(alpha = 0.14f)))
                Spacer(Modifier.height(14.dp))
                Text(
                    stringResource(if (live) R.string.waiting_traffic else R.string.chart_empty),
                    color = p.textDim, fontSize = 13.sp, textAlign = TextAlign.Center,
                )
            }
        } else {
            val peak = max(s.history.maxOf { max(it.rx, it.tx) }, 1024f)
            val chartDescription = stringResource(R.string.chart_cd, fmtRate(peak))
            val scale = animateFloatAsState(peak, tween(700), label = "peak")
            // The clock is read only while drawing, so a frame redraws the chart without recomposing the card.
            val sweeping = live || s.phase == Phase.Reconnecting
            val clock = remember { mutableLongStateOf(SystemClock.elapsedRealtimeNanos()) }
            LaunchedEffect(sweeping) {
                while (sweeping) withFrameNanos { clock.longValue = SystemClock.elapsedRealtimeNanos() }
            }
            val history = s.history
            val draw: DrawScope.() -> Unit = {
                val now = if (sweeping) clock.longValue else history.last().at + ChartMath.DELAY_NANOS
                drawTraffic(history, scale.value, p, now, sweeping)
            }
            // Edge to edge of the card: sharp in the middle, a blurred copy fading out at both ends.
            Box(
                Modifier.fillMaxWidth().height(124.dp).semantics { contentDescription = chartDescription },
            ) {
                Canvas(Modifier.matchParentSize().edgeMask(SharpStops), draw)
                Canvas(Modifier.matchParentSize().edgeMask(SoftStops).blur(5.dp), draw)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.last_60), color = p.textDim, fontSize = 12.sp)
                Text(stringResource(R.string.peak, fmtRate(peak)), color = p.textDim, fontSize = 12.sp, style = Tabular)
            }
        }
    }
}

private val SharpStops = arrayOf(
    0f to Color.Transparent, 0.03f to Color.Transparent, 0.15f to Color.Black,
    0.89f to Color.Black, 0.985f to Color.Transparent, 1f to Color.Transparent,
)
private val SoftStops = arrayOf(
    0f to Color.Transparent, 0.07f to Color.Black.copy(alpha = 0.75f), 0.2f to Color.Transparent,
    0.84f to Color.Transparent, 0.95f to Color.Black.copy(alpha = 0.75f), 1f to Color.Transparent,
)

/** Keeps only the parts of the content under the opaque stops of a left-to-right gradient. */
private fun Modifier.edgeMask(stops: Array<Pair<Float, Color>>) = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(Brush.horizontalGradient(*stops), blendMode = BlendMode.DstIn)
    }

private val TileShape = RoundedCornerShape(20.dp)

@Composable
private fun RateTile(label: String, rate: Float?, tint: Color, up: Boolean, p: Palette, modifier: Modifier) {
    val parts = fmtRate(rate ?: 0f).split(' ')
    Row(
        modifier.clip(TileShape).background(p.text.copy(alpha = 0.06f)).border(1.dp, p.text.copy(alpha = 0.08f), TileShape)
            .padding(12.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(tint.copy(alpha = tint.alpha * 0.2f), CircleShape), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(16.dp)) {
                val w = 2.dp.toPx()
                val tip = if (up) w / 2 else size.height - w / 2
                val tail = if (up) size.height - w / 2 else w / 2
                val wing = if (up) tip + size.width * 0.34f else tip - size.width * 0.34f
                drawLine(tint, Offset(center.x, tail), Offset(center.x, tip), w, StrokeCap.Round)
                drawLine(tint, Offset(center.x, tip), Offset(center.x - size.width * 0.34f, wing), w, StrokeCap.Round)
                drawLine(tint, Offset(center.x, tip), Offset(center.x + size.width * 0.34f, wing), w, StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, color = p.textDim, fontSize = 12.sp)
            Row(Modifier.graphicsLayer { alpha = if (rate == null) 0.45f else 1f }, verticalAlignment = Alignment.Bottom) {
                Text(parts[0], color = p.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, style = Tabular, maxLines = 1)
                Spacer(Modifier.width(4.dp))
                Text(parts[1], color = p.textDim, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(bottom = 3.dp))
            }
        }
    }
}

/** The last minute as a strip that slides left at a steady pace: download rises from the baseline, upload hangs below it.
 *  Every sample is a bar spanning the time it covers, so bars come out from under the right edge instead of popping in.
 *  A solid line runs along the baseline, so an idle tunnel is one unbroken line and only real traffic shows as bars. */
private fun DrawScope.drawTraffic(history: List<Sample>, peak: Float, p: Palette, now: Long, sweeping: Boolean) {
    val w = size.width
    val baseline = (size.height * 0.62f).roundToInt().toFloat()
    val edge = now - ChartMath.DELAY_NANOS
    val gap = 1.dp.toPx()
    val line = 2.dp.toPx()
    val space = 1.5.dp.toPx()
    val radius = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx())
    drawRect(p.text.copy(alpha = 0.14f), Offset(0f, baseline - 0.5.dp.toPx()), Size(w, 1.dp.toPx()))

    val first = history.first()
    val lineStart = (w * ChartMath.lens(ChartMath.position(first.at - first.periodNanos, edge))).coerceIn(0f, w)
    val lineEnd = if (sweeping) w else (w * ChartMath.lens(ChartMath.position(history.last().at, edge))).coerceIn(0f, w)
    if (lineEnd > lineStart) {
        drawRect(p.down, Offset(lineStart, baseline - gap - line), Size(lineEnd - lineStart, line))
        drawRect(p.textDim, Offset(lineStart, baseline + gap), Size(lineEnd - lineStart, line))
    }

    val roomDown = baseline - gap - line
    val roomUp = size.height - baseline - gap - line
    // Square-root heights keep ordinary traffic visible next to a single burst.
    fun height(rate: Float, room: Float, shape: Float) = kotlin.math.sqrt(max(rate, 0f) / peak).coerceAtMost(1f) * room * shape
    for (sample in history) {
        val f0 = ChartMath.position(sample.at - sample.periodNanos, edge)
        val f1 = ChartMath.position(sample.at, edge)
        if (f1 <= 0f || f0 >= 1f) continue
        val mid = (f0 + f1) / 2
        val shape = ChartMath.envelope(mid) * ChartMath.gain(mid) / ChartMath.MAX_GAIN
        val x = w * ChartMath.lens(f0)
        val width = max(w * ChartMath.lens(f1) - x - space, 1f)
        val down = height(sample.rx, roomDown, shape)
        val up = height(sample.tx, roomUp, shape)
        if (down > 0.5f) drawRoundRect(p.down, Offset(x, baseline - gap - line - down), Size(width, down + line), radius)
        if (up > 0.5f) drawRoundRect(p.textDim, Offset(x, baseline + gap), Size(width, up + line), radius)
    }
}

@Composable
fun IconButton(description: String, p: Palette, onClick: () -> Unit, glyph: DrawScope.() -> Unit) {
    Box(
        Modifier.size(48.dp).glass(p, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Canvas(Modifier.size(20.dp), onDraw = glyph) }
}

private fun DrawScope.drawSliders(color: Color) {
    val w = 1.8.dp.toPx()
    listOf(0.2f to 0.68f, 0.5f to 0.3f, 0.8f to 0.6f).forEach { (yf, knob) ->
        val y = size.height * yf
        drawLine(color, Offset(0f, y), Offset(size.width, y), w, StrokeCap.Round)
        drawCircle(color, 3.2.dp.toPx(), Offset(size.width * knob, y))
    }
}

fun DrawScope.drawBackChevron(color: Color) {
    val path = Path().apply {
        moveTo(size.width * 0.62f, size.height * 0.15f)
        lineTo(size.width * 0.28f, size.height * 0.5f)
        lineTo(size.width * 0.62f, size.height * 0.85f)
    }
    drawPath(path, color, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
}
