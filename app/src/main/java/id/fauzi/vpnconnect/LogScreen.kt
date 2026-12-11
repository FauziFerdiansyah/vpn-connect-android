package id.fauzi.vpnconnect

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
fun LogScreen(lines: List<String>, p: Palette, onCopy: () -> Unit, onClear: () -> Unit, onBack: () -> Unit) {
    val list = rememberLazyListState()
    // Follow the tail while new lines arrive.
    LaunchedEffect(lines.size) { if (lines.isNotEmpty()) list.scrollToItem(lines.lastIndex) }

    Box(Modifier.fillMaxSize()) {
        Backdrop(p, 0.6f)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(stringResource(R.string.back), p, onBack) { drawBackChevron(p.text) }
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.log_title), color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                if (lines.isNotEmpty()) {
                    PillButton(stringResource(R.string.copy), p, onCopy)
                    Spacer(Modifier.width(8.dp))
                    PillButton(stringResource(R.string.clear), p, onClear)
                }
            }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().weight(1f).glass(p, CardShape)) {
                if (lines.isEmpty()) {
                    Text(
                        stringResource(R.string.log_empty),
                        color = p.textDim, fontSize = 14.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(28.dp),
                    )
                } else {
                    LazyColumn(state = list, contentPadding = PaddingValues(16.dp)) {
                        items(lines) { line ->
                            Text(
                                line,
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
