package id.fauzi.vpnconnect

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Trouble = Regex("AUTH_FAILED|ERROR|FATAL|Gagal|ditolak|failed|rejected|error:", RegexOption.IGNORE_CASE)

@Composable
fun LogScreen(lines: List<String>, p: Palette, onCopy: (List<String>) -> Unit, onClear: () -> Unit, onBack: () -> Unit) {
    val list = rememberLazyListState()
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(lines, query) { if (query.isBlank()) lines else lines.filter { it.contains(query.trim(), ignoreCase = true) } }
    // Follow the tail while new lines arrive; a search jumps to its last match.
    LaunchedEffect(shown.size, query) { if (shown.isNotEmpty()) list.scrollToItem(shown.lastIndex) }

    Box(Modifier.fillMaxSize()) {
        Backdrop(p, 0.6f)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(stringResource(R.string.back), p, onBack) { drawBackChevron(p.text) }
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.log_title), color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                if (lines.isNotEmpty()) {
                    PillButton(stringResource(R.string.copy), p) { onCopy(shown) }
                    Spacer(Modifier.width(8.dp))
                    PillButton(stringResource(R.string.clear), p, onClear)
                }
            }
            Spacer(Modifier.height(18.dp))
            if (lines.isNotEmpty()) {
                SearchField(query, p, stringResource(R.string.log_search)) { query = it }
                Spacer(Modifier.height(8.dp))
                if (query.isNotBlank()) {
                    Text(
                        stringResource(R.string.log_matches, shown.size, lines.size),
                        color = p.textDim, fontSize = 12.sp, style = Tabular, modifier = Modifier.padding(start = 6.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).glass(p, CardShape)) {
                if (lines.isNotEmpty() && shown.isEmpty()) {
                    Text(
                        stringResource(R.string.log_no_match),
                        color = p.textDim, fontSize = 14.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(28.dp),
                    )
                } else if (lines.isEmpty()) {
                    Text(
                        stringResource(R.string.log_empty),
                        color = p.textDim, fontSize = 14.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(28.dp),
                    )
                } else {
                    LazyColumn(state = list, contentPadding = PaddingValues(16.dp)) {
                        items(shown) { line ->
                            Text(
                                highlight(line, query.trim(), p.accent),
                                color = if (Trouble.containsMatchIn(line)) p.danger else p.text,
                                fontSize = 12.sp, lineHeight = 17.sp, fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PillButton(label: String, p: Palette, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).glass(p, CircleShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
}

/** Marks every case-insensitive occurrence of [query] in [line]. */
private fun highlight(line: String, query: String, tint: Color): AnnotatedString = buildAnnotatedString {
    append(line)
    if (query.isEmpty()) return@buildAnnotatedString
    val match = SpanStyle(background = tint.copy(alpha = 0.38f), fontWeight = FontWeight.SemiBold)
    var from = 0
    while (true) {
        val at = line.indexOf(query, from, ignoreCase = true)
        if (at < 0) break
        addStyle(match, at, at + query.length)
        from = at + query.length
    }
}

@Composable
internal fun SearchField(query: String, p: Palette, hint: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).glass(p, CircleShape).padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(16.dp)) {
            val w = 1.8.dp.toPx()
            val r = size.minDimension * 0.34f
            val c = Offset(r + w, r + w)
            drawCircle(p.textDim, r, c, style = Stroke(w))
            drawLine(p.textDim, c + Offset(r * 0.72f, r * 0.72f), Offset(size.width - w / 2, size.height - w / 2), w, StrokeCap.Round)
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text(hint, color = p.textDim, fontSize = 15.sp)
            BasicTextField(
                value = query, onValueChange = onChange, singleLine = true,
                textStyle = TextStyle(color = p.text, fontSize = 15.sp),
                cursorBrush = SolidColor(p.accent),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            )
        }
        if (query.isNotEmpty()) {
            val clear = stringResource(R.string.log_search_clear)
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button) { onChange("") }
                    .semantics { contentDescription = clear },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(12.dp)) {
                    val w = 1.8.dp.toPx()
                    drawLine(p.textDim, Offset.Zero, Offset(size.width, size.height), w, StrokeCap.Round)
                    drawLine(p.textDim, Offset(size.width, 0f), Offset(0f, size.height), w, StrokeCap.Round)
                }
            }
        }
    }
}
