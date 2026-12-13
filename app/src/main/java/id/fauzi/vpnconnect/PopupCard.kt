package id.fauzi.vpnconnect

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PopupShape = RoundedCornerShape(30.dp)
private val PopupInk = Color(0xFF1F140A)

/** True when the palette is the dark one (its text is light). */
private val Palette.isDark get() = text.luminance() > 0.5f

/**
 * The shared popup look across the apps: a soft rounded card over the warm backdrop, a small badge top left, a
 * round close button top right, a left-aligned title and description, optional content, and a wide light button
 * with an arrow (`PopupPrimary`).
 */
@Composable
fun PopupCard(
    p: Palette,
    title: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    badgeGlyph: (DrawScope.(Color) -> Unit)? = null,
    subtitle: String? = null,
    onClose: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val dark = p.isDark
    val badgeInk = if (dark) Color(0xFFFFD98C) else Color(0xFF6B3805)
    Column(
        modifier.fillMaxWidth()
            .clip(PopupShape)
            .background(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom)))
            .background(Brush.radialGradient(listOf(p.blobs[0].copy(alpha = p.blobs[0].alpha * 0.55f), p.bgTop.copy(alpha = 0f)), radius = 700f))
            .border(1.dp, Brush.verticalGradient(listOf(p.edgeHi, p.edgeLo)), PopupShape)
            .padding(22.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            if (badge != null) {
                Row(
                    Modifier.clip(CircleShape)
                        .background(if (dark) AccentOrange.copy(alpha = 0.22f) else Color(0xFFFFE09E))
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (badgeGlyph != null) {
                        Canvas(Modifier.size(12.dp)) { badgeGlyph(badgeInk) }
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(badge, color = badgeInk, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.weight(1f))
            if (onClose != null) {
                val closeLabel = stringResource(R.string.popup_close)
                Box(
                    Modifier.size(36.dp).clip(CircleShape)
                        .background(if (dark) Color.White.copy(alpha = 0.12f) else Color.White)
                        .clickable(role = Role.Button, onClick = onClose)
                        .semantics { contentDescription = closeLabel },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(13.dp)) { drawX(p.text.copy(alpha = 0.75f)) }
                }
            }
        }
        Text(title, color = p.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
        if (subtitle != null) {
            Text(subtitle, color = p.textDim, fontSize = 14.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Column(Modifier.padding(top = 16.dp), content = content)
    }
}

/** The wide light button at the bottom of a PopupCard, with an arrow pointing onward. */
@Composable
fun PopupPrimary(label: String, p: Palette, busy: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val dark = p.isDark
    val ink = if (dark) Color.White else PopupInk
    Box(
        Modifier.padding(top = 18.dp).fillMaxWidth().height(50.dp).clip(CircleShape)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .background(if (dark) Color.White.copy(alpha = 0.14f) else Color.White)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(16.dp), color = ink, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(label, color = ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (!busy) {
                Spacer(Modifier.width(10.dp))
                ArrowIcon(ink, Modifier.size(15.dp))
            }
        }
    }
}

private fun DrawScope.drawX(c: Color) {
    val w = size.width
    drawLine(c, Offset(w * 0.15f, w * 0.15f), Offset(w * 0.85f, w * 0.85f), w * 0.13f, StrokeCap.Round)
    drawLine(c, Offset(w * 0.85f, w * 0.15f), Offset(w * 0.15f, w * 0.85f), w * 0.13f, StrokeCap.Round)
}

/** Four-point star for "what's new" badges. */
fun DrawScope.drawSparkle(c: Color) {
    val w = size.width
    drawPath(
        Path().apply {
            moveTo(w * 0.5f, 0f)
            lineTo(w * 0.62f, w * 0.38f)
            lineTo(w, w * 0.5f)
            lineTo(w * 0.62f, w * 0.62f)
            lineTo(w * 0.5f, w)
            lineTo(w * 0.38f, w * 0.62f)
            lineTo(0f, w * 0.5f)
            lineTo(w * 0.38f, w * 0.38f)
            close()
        },
        c,
    )
}
