package vn.noteri.feature.backup

import androidx.compose.runtime.LaunchedEffect
import vn.noteri.core.sound.UiSound
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Every dialog of the backup flow, driven by [BackupController.ui]. */
@Composable
fun BackupDialogs(ctl: BackupController, state: BackupUi) {
    when (state) {
        BackupUi.Idle -> Unit
        is BackupUi.Working -> AlertDialog(
            onDismissRequest = {}, shape = Shapes.dialog, containerColor = NoteriTheme.colors.surface,
            title = { Text(stringResource(state.label), style = NoteriTheme.type.title) },
            text = { LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth(), color = NoteriTheme.colors.accent) },
            confirmButton = { TextButton(onClick = ctl::cancel) { Text(stringResource(R.string.backup_cancel)) } },
        )
        is BackupUi.Choose -> ChooseSheet(ctl, state.file)
        is BackupUi.Done -> { LaunchedEffect(state) { UiSound.Success.play() }; AlertDialog(
            onDismissRequest = ctl::dismiss, shape = Shapes.dialog, containerColor = NoteriTheme.colors.surface,
            text = { Text(state.text, style = NoteriTheme.type.body) },
            confirmButton = { TextButton(onClick = ctl::dismiss) { Text(stringResource(R.string.backup_ok)) } },
        ) }
        is BackupUi.Error -> AlertDialog(
            onDismissRequest = ctl::dismiss, shape = Shapes.dialog, containerColor = NoteriTheme.colors.surface,
            text = { Text(stringResource(state.message), style = NoteriTheme.type.body) },
            confirmButton = { TextButton(onClick = ctl::dismiss) { Text(stringResource(R.string.backup_ok)) } },
        )
    }
}

@Composable
private fun ChooseSheet(ctl: BackupController, p: PreparedBackup) {
    val c = NoteriTheme.colors
    val v = p.preview
    var mode by remember { mutableStateOf(RestoreMode.Add) }
    var confirm by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val date = remember(v.createdAt) { if (v.createdAt > 0) DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale("vi", "VN")).format(Date(v.createdAt)) else "" }
    NoteriSheet(ctl::dismiss, stringResource(R.string.backup_restore_title)) {
        Text(
            if (v.allScope) stringResource(R.string.backup_scope_all)
            else v.rootName?.let { stringResource(R.string.backup_scope_folder, it) } ?: stringResource(R.string.backup_scope_folder_plain),
            style = NoteriTheme.type.headline, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(stringResource(R.string.backup_info, date, v.docs, v.folders, Formatter.formatFileSize(ctx, v.sizeBytes)),
            style = NoteriTheme.type.caption, color = c.ink2, modifier = Modifier.padding(top = Space.xs, bottom = Space.l))
        if (v.allScope) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m), modifier = Modifier.fillMaxWidth()) {
                ModeChip(R.string.backup_mode_add, mode == RestoreMode.Add, Modifier.weight(1f)) { mode = RestoreMode.Add }
                ModeChip(R.string.backup_mode_replace, mode == RestoreMode.Replace, Modifier.weight(1f)) { mode = RestoreMode.Replace }
            }
        }
        val replace = v.allScope && mode == RestoreMode.Replace
        Text(stringResource(if (replace) R.string.backup_mode_replace_hint else R.string.backup_mode_add_hint),
            style = NoteriTheme.type.caption, color = if (replace) c.danger else c.ink2, modifier = Modifier.padding(top = Space.m))
        Button(
            onClick = { if (replace) confirm = true else ctl.restore(p, RestoreMode.Add) },
            shape = Shapes.button, modifier = Modifier.fillMaxWidth().padding(top = Space.xl).heightIn(min = Sizes.touch),
            colors = if (replace) ButtonDefaults.buttonColors(containerColor = c.danger) else ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
        ) { Text(stringResource(R.string.backup_do_restore), style = NoteriTheme.type.headline) }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false }, shape = Shapes.dialog, containerColor = c.surface,
        text = { Text(stringResource(R.string.backup_confirm_replace), style = NoteriTheme.type.body) },
        confirmButton = { TextButton(onClick = { confirm = false; ctl.restore(p, RestoreMode.Replace) }) { Text(stringResource(R.string.backup_confirm_replace_do), color = c.danger) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.backup_cancel)) } },
    )
}

@Composable
private fun ModeChip(label: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Row(
        modifier.heightIn(min = Sizes.touch).background(if (selected) c.accent else c.surface2, Shapes.chip).clickable(onClick = onClick)
            .semantics { role = Role.RadioButton; this.selected = selected }.padding(horizontal = Space.m),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(label), style = NoteriTheme.type.label, color = if (selected) c.onAccent else c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
