package id.fauzi.vpnconnect

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val OnAccent = Color(0xFF2A1602)

/**
 * Per-app exclusions: checked apps bypass the VPN and use the normal connection. The set is saved per toggle and
 * applied the next time the tunnel is established (OvpnService reads it when building the interface).
 */
@Composable
fun ExcludedAppsScreen(
    apps: List<ExcludedApps.App>?, selected: Set<String>, p: Palette,
    onToggle: (String) -> Unit, onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(apps, query) {
        val list = apps ?: emptyList()
        if (query.isBlank()) list else list.filter { it.name.contains(query.trim(), ignoreCase = true) || it.pkg.contains(query.trim(), ignoreCase = true) }
    }
    Box(Modifier.fillMaxSize()) {
        Backdrop(p, 0.6f)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(stringResource(R.string.back), p, onBack) { drawBackChevron(p.text) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(stringResource(R.string.apps_title), color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.apps_count, selected.size), color = p.textDim, fontSize = 13.sp, style = Tabular)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.apps_hint), color = p.textDim, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(14.dp))
            SearchField(query, p, stringResource(R.string.apps_search)) { query = it }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().weight(1f).glass(p, CardShape)) {
                if (apps == null) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp), color = AccentOrange, strokeWidth = 3.dp)
                } else if (shown.isEmpty()) {
                    Text(
                        stringResource(R.string.apps_none_shown),
                        color = p.textDim, fontSize = 14.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(28.dp),
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(10.dp)) {
                        items(shown, key = { it.pkg }) { app ->
                            val on = app.pkg in selected
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                    .clickable(role = Role.Checkbox) { onToggle(app.pkg) }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Canvas(Modifier.size(24.dp)) {
                                    val w = size.width
                                    if (on) {
                                        drawRoundRect(Brush.horizontalGradient(listOf(AccentOrange, AccentYellow)), size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.28f))
                                        drawPath(
                                            Path().apply {
                                                moveTo(w * 0.24f, w * 0.52f)
                                                lineTo(w * 0.43f, w * 0.7f)
                                                lineTo(w * 0.78f, w * 0.3f)
                                            },
                                            OnAccent, style = Stroke(w * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                        )
                                    } else {
                                        drawRoundRect(p.textDim, size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.28f), style = Stroke(w * 0.08f))
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(app.name, color = p.text, fontSize = 15.sp, maxLines = 1)
                                    Text(app.pkg, color = p.textDim, fontSize = 11.5.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.apps_apply_hint), color = p.textDim, fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
        }
    }
}
