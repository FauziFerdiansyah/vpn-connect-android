package id.fauzi.vpnconnect

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.spring
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

/**
 * Popup for a newer release. It stays up through download and install (it cannot be tapped away mid-download),
 * and "Later" hides it until the next version.
 */
@Composable
fun UpdateDialog(
    update: UpdateUi, installedVersion: String, p: Palette,
    onUpdate: (Release) -> Unit, onLater: (Release) -> Unit, onOpenUrl: (String) -> Unit,
) {
    val release = when (update) {
        is UpdateUi.Available -> update.release
        is UpdateUi.Downloading -> update.release
        is UpdateUi.Installing -> update.release
        is UpdateUi.Failed -> update.release
        else -> null
    } ?: return
    val busy = update is UpdateUi.Downloading || update is UpdateUi.Installing
    Dialog(
        onDismissRequest = { if (!busy) onLater(release) },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = !busy, dismissOnBackPress = !busy),
    ) {
        PopupCard(
            p,
            modifier = Modifier.padding(horizontal = 24.dp),
            badge = "v${release.version}",
            badgeGlyph = { c -> drawSparkle(c) },
            title = stringResource(R.string.update_available_title, release.version),
            subtitle = stringResource(R.string.update_available_body),
            onClose = if (busy) null else ({ onLater(release) }),
        ) {
            val indonesian = LocalConfiguration.current.locales[0].language.let { it == "in" || it == "id" }
            val notes = remember(release.notes, indonesian) { Updater.notesFor(release.notes, indonesian) }
            if (notes.isNotBlank()) {
                Box(
                    Modifier.fillMaxWidth().heightIn(max = 200.dp).glass(p, RoundedCornerShape(20.dp))
                        .verticalScroll(rememberScrollState()).padding(16.dp),
                ) {
                    ReleaseNotes(notes, p)
                }
                Spacer(Modifier.height(14.dp))
            }

            when (update) {
                is UpdateUi.Downloading -> {
                    Progress(update.progress, p)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.update_downloading, (update.progress * 100).roundToInt()), color = p.textDim, fontSize = 13.sp, style = Tabular)
                }
                is UpdateUi.Installing -> {
                    Progress(1f, p)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.update_installing), color = p.textDim, fontSize = 13.sp)
                }
                is UpdateUi.Failed -> Text(stringResource(update.message), color = p.danger, fontSize = 14.sp)
                else -> {}
            }

            if (!busy) {
                PopupPrimary(stringResource(R.string.update_now), p) { onUpdate(release) }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionPill(stringResource(R.string.update_later), p, Modifier.weight(1f)) { onLater(release) }
                    ActionPill(stringResource(R.string.update_notes), p, Modifier.weight(1f)) { onOpenUrl(release.pageUrl) }
                }
            }
        }
    }
}

@Composable
private fun Progress(progress: Float, p: Palette) {
    val shown by animateFloatAsState(progress, tween(250), label = "progress")
    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(p.text.copy(alpha = 0.12f))) {
        Box(
            Modifier.fillMaxWidth(shown.coerceIn(0f, 1f)).height(8.dp).clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(AccentOrange, AccentYellow))),
        )
    }
}

private const val ARROW = "arrow"

/** Release notes as headings and bullet rows; list dashes become dots and arrow characters become arrow icons. */
@Composable
fun ReleaseNotes(notes: String, p: Palette) {
    val inline = mapOf(
        ARROW to InlineTextContent(Placeholder(14.sp, 14.sp, PlaceholderVerticalAlign.TextCenter)) { ArrowIcon(p.textDim, Modifier.fillMaxSize()) },
    )
    fun withIcons(text: String) = buildAnnotatedString {
        text.split("\u2192").forEachIndexed { i, part ->
            if (i > 0) appendInlineContent(ARROW, "\u2192")
            append(part)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        notes.lines().forEach { raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Spacer(Modifier.height(4.dp))
                line.startsWith("- ") || line.startsWith("* ") -> Row {
                    Box(Modifier.padding(top = 8.dp, end = 10.dp)) { DotIcon(AccentOrange, 6.dp) }
                    Text(withIcons(line.drop(2)), inlineContent = inline, color = p.text, fontSize = 14.sp, lineHeight = 20.sp)
                }
                else -> Text(withIcons(line), inlineContent = inline, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Shown once after the app starts on a newer version, like the macOS and Windows apps. */
@Composable
fun UpdatedDialog(version: String, notes: String?, p: Palette, onClose: () -> Unit) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val grow by animateFloatAsState(if (appeared) 1f else 0.6f, spring(dampingRatio = 0.6f, stiffness = 300f), label = "grow")
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PopupCard(
            p,
            modifier = Modifier.padding(horizontal = 24.dp).graphicsLayer { scaleX = grow; scaleY = grow },
            badge = stringResource(R.string.updated_version, version),
            badgeGlyph = { c -> drawSparkle(c) },
            title = stringResource(R.string.updated_title),
            subtitle = stringResource(R.string.updated_kept),
            onClose = onClose,
        ) {
            val indonesian = LocalConfiguration.current.locales[0].language.let { it == "in" || it == "id" }
            val shown = remember(notes, indonesian) { notes?.let { Updater.notesFor(it, indonesian) } }
            when {
                shown == null -> CircularProgressIndicator(Modifier.size(20.dp), color = AccentOrange, strokeWidth = 2.dp)
                shown.isNotBlank() -> Column(
                    Modifier.fillMaxWidth().heightIn(max = 240.dp).glass(p, RoundedCornerShape(20.dp))
                        .verticalScroll(rememberScrollState()).padding(16.dp),
                ) {
                    Text(stringResource(R.string.updated_whats_new), color = p.textDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    ReleaseNotes(shown, p)
                }
            }
            PopupPrimary(stringResource(R.string.popup_continue), p, onClick = onClose)
        }
    }
}
