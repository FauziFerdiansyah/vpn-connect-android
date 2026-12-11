package id.fauzi.vpnconnect

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

enum class BackupMode { Export, Import }

data class BackupPrompt(val mode: BackupMode, val busy: Boolean = false, @StringRes val error: Int? = null)

private val DialogShape = RoundedCornerShape(32.dp)
private val FieldShape = RoundedCornerShape(16.dp)

/** Asks for the .vpnc passphrase: twice when exporting, once when importing. */
@Composable
fun BackupDialog(prompt: BackupPrompt, p: Palette, onSubmit: (String) -> Unit, onCancel: () -> Unit) {
    var pass by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<Int?>(null) }
    val export = prompt.mode == BackupMode.Export
    fun submit() {
        localError = when {
            export && pass.length < Backup.MIN_PASSPHRASE -> R.string.backup_too_short
            export && pass != again -> R.string.backup_mismatch
            pass.isEmpty() -> R.string.backup_too_short
            else -> null
        }
        if (localError == null) onSubmit(pass)
    }
    Dialog(
        onDismissRequest = { if (!prompt.busy) onCancel() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = !prompt.busy, dismissOnBackPress = !prompt.busy),
    ) {
        Column(
            Modifier.padding(horizontal = 24.dp).fillMaxWidth()
                .clip(DialogShape)
                .background(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom)))
                .background(Brush.radialGradient(listOf(p.blobs[0].copy(alpha = p.blobs[0].alpha * 0.55f), p.bgTop.copy(alpha = 0f)), radius = 700f))
                .border(1.dp, Brush.verticalGradient(listOf(p.edgeHi, p.edgeLo)), DialogShape)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(if (export) R.string.backup_export_title else R.string.backup_import_title),
                color = p.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(if (export) R.string.backup_export_body else R.string.backup_import_body),
                color = p.textDim, fontSize = 14.sp, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            PassField(stringResource(R.string.backup_passphrase), pass, p, enabled = !prompt.busy) { pass = it; localError = null }
            if (export) {
                Spacer(Modifier.height(10.dp))
                PassField(stringResource(R.string.backup_passphrase_again), again, p, enabled = !prompt.busy) { again = it; localError = null }
            }
            val error = localError ?: prompt.error
            if (error != null || prompt.busy) {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(error ?: if (export) R.string.backup_working else R.string.backup_opening),
                    color = if (error != null) p.danger else p.textDim, fontSize = 14.sp, textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionPill(stringResource(R.string.cancel), p, Modifier.weight(1f)) { if (!prompt.busy) onCancel() }
                ActionPill(
                    stringResource(if (export) R.string.backup_continue else R.string.backup_open), p, Modifier.weight(1f), accent = true,
                ) { if (!prompt.busy) submit() }
            }
        }
    }
}

@Composable
private fun PassField(label: String, value: String, p: Palette, enabled: Boolean, onChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = p.textDim, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).glass(p, FieldShape).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value, onValueChange = onChange, singleLine = true, enabled = enabled,
                textStyle = TextStyle(color = p.text, fontSize = if (value.isEmpty()) 16.sp else 28.sp, letterSpacing = 1.sp),
                cursorBrush = SolidColor(AccentOrange),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            )
        }
    }
}
