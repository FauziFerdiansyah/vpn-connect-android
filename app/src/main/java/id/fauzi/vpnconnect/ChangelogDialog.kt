package id.fauzi.vpnconnect

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** The app's release history from Settings, as the shared popup card; works offline. */
@Composable
fun ChangelogDialog(version: String, p: Palette, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        PopupCard(
            p,
            modifier = Modifier.padding(horizontal = 24.dp),
            badge = stringResource(R.string.updated_version, version),
            badgeGlyph = { c -> drawSparkle(c) },
            title = stringResource(R.string.changelog_title),
            subtitle = null,
            onClose = onClose,
        ) {
            val indonesian = LocalConfiguration.current.locales[0].language.let { it == "in" || it == "id" }
            Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                Changelog.entries.forEach { entry ->
                    Text("v${entry.version}", color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(5.dp))
                    entry.lines(indonesian).forEach { line ->
                        Row(Modifier.padding(top = 4.dp)) {
                            Box(Modifier.padding(top = 7.dp, end = 9.dp)) { DotIcon(AccentOrange, 5.dp) }
                            Text(line, color = p.text, fontSize = 13.5.sp, lineHeight = 19.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            PopupPrimary(stringResource(R.string.popup_close), p, onClick = onClose)
        }
    }
}
