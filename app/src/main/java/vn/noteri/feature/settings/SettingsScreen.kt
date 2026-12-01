package vn.noteri.feature.settings

import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.LargeTitleScaffold
import vn.noteri.feature.backup.BackupDialogs
import vn.noteri.feature.update.UpdateController

/** Grouped settings list (docs/DESIGN.md). Rows owned by later phases show a "Sắp có" toast for now. */
@Composable
fun SettingsScreen(onBack: () -> Unit, onPermissions: () -> Unit, onCalibrate: () -> Unit = {}) {
    val ctx = LocalContext.current
    val container = remember { (ctx.applicationContext as App).container }
    val prefs by container.settings.flow.collectAsState(AppPrefs())
    val scope = rememberCoroutineScope()
    val soon = stringResource(R.string.soon)
    val toast = { Toast.makeText(ctx, soon, Toast.LENGTH_SHORT).show() }
    val version = remember { ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.PackageInfoFlags.of(0)).versionName ?: "" }
    val upToDate = stringResource(R.string.update_none)
    val failed = stringResource(R.string.update_failed)
    val checking by container.updates.checking.collectAsState()

    val exportPick = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { it?.let(container.backup::exportAll) }
    val openPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(container.backup::open) }
    val backupFileName = stringResource(R.string.backup_file_name, remember { java.time.LocalDate.now().toString() }) + ".noteri"
    BackupDialogs(container.backup, container.backup.ui.collectAsState().value)

    LargeTitleScaffold(title = stringResource(R.string.settings), onBack = onBack) {
        section(R.string.settings_appearance) {
            SettingsRow(NoteriIcons.Gear, stringResource(R.string.settings_theme), chevron = false) {}
            Box(Modifier.fillMaxWidth().padding(horizontal = Space.l).padding(bottom = Space.m)) {
                Segmented(
                    listOf(
                        ThemeMode.System to stringResource(R.string.theme_system),
                        ThemeMode.Light to stringResource(R.string.theme_light),
                        ThemeMode.Dark to stringResource(R.string.theme_dark),
                    ),
                    prefs.theme, { m -> scope.launch { container.settings.setTheme(m) } },
                )
            }
            SettingsDivider()
            SettingsRow(NoteriIcons.Highlighter, stringResource(R.string.settings_reduce_effects),
                modifier = Modifier, onClick = { scope.launch { container.settings.setReduceEffects(!prefs.reduceEffects) } },
                trailing = { SettingsSwitch(prefs.reduceEffects) { v -> scope.launch { container.settings.setReduceEffects(v) } } })
        }
        section(R.string.settings_write) {
            SettingsRow(NoteriIcons.Pen, stringResource(R.string.settings_calibrate), onClick = onCalibrate)
        }
        section(R.string.settings_today) {
            SettingsRow(NoteriIcons.Calendar, stringResource(R.string.settings_google_calendar), onClick = toast)
            SettingsDivider()
            SettingsRow(NoteriIcons.Bell, stringResource(R.string.settings_reminders), onClick = toast)
        }
        section(R.string.settings_widget) {
            SettingsRow(NoteriIcons.Library, stringResource(R.string.settings_widget_style), onClick = toast)
        }
        section(R.string.settings_backup) {
            SettingsRow(NoteriIcons.Archive, stringResource(R.string.backup_all), onClick = { exportPick.launch(backupFileName) })
            SettingsDivider()
            SettingsRow(NoteriIcons.File, stringResource(R.string.backup_restore), onClick = { openPick.launch(arrayOf("*/*")) })
            SettingsDivider()
            SettingsRow(NoteriIcons.Folder, stringResource(R.string.backup_import_old), onClick = { openPick.launch(arrayOf("*/*")) })
        }
        section(R.string.settings_app) {
            SettingsRow(NoteriIcons.Check, stringResource(R.string.settings_check_update),
                value = if (checking) stringResource(R.string.update_checking) else null,
                onClick = {
                    if (!checking) scope.launch {
                        when (container.updates.check(manual = true)) {
                            UpdateController.CheckResult.UpToDate -> Toast.makeText(ctx, upToDate, Toast.LENGTH_SHORT).show()
                            UpdateController.CheckResult.Failed -> Toast.makeText(ctx, failed, Toast.LENGTH_LONG).show()
                            UpdateController.CheckResult.Available -> Unit
                        }
                    }
                })
            SettingsDivider()
            SettingsRow(NoteriIcons.Bell, stringResource(R.string.settings_permissions), onClick = onPermissions)
            SettingsDivider()
            SettingsRow(NoteriIcons.Gear, stringResource(R.string.settings_version), value = version, chevron = false)
        }
    }
}

private fun LazyListScope.section(title: Int, content: @Composable () -> Unit) {
    item(key = "s$title") { SettingsSection(stringResource(title), content) }
}
