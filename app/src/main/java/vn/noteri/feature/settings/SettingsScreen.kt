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
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.settings.InkSettings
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
    val version = remember { ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.PackageInfoFlags.of(0)).versionName ?: "" }
    val upToDate = stringResource(R.string.update_none)
    val failed = stringResource(R.string.update_failed)
    val checking by container.updates.checking.collectAsState()
    val ink by container.inkPrefs.flow.collectAsState(InkSettings())
    val sort by container.libraryPrefs.sort.collectAsState(SortMode.RECENT_EDIT)
    val columns by container.libraryPrefs.columns.collectAsState(2)
    val widgets = remember { WidgetCount.placed(ctx) }
    val reported = stringResource(R.string.settings_report_done)
    val actions = remember(container) {
        SettingsActions(
            setTheme = { scope.launch { container.settings.setTheme(it) } }, setReduce = { scope.launch { container.settings.setReduceEffects(it) } },
            setAccent = { i, c -> scope.launch { container.settings.setAccent(i, c) } },
            setSort = { scope.launch { container.libraryPrefs.setSort(it) } }, setColumns = { scope.launch { container.libraryPrefs.setColumns(it) } },
            setShowRecent = { scope.launch { container.settings.setShowRecent(it) } },
            setPalm = { scope.launch { container.inkPrefs.setPalmRejection(it) } }, setFinger = { scope.launch { container.inkPrefs.setDrawWithFinger(it) } },
            setSmoothing = { scope.launch { container.inkPrefs.setSmoothing(it) } },
            setKeepOn = { scope.launch { container.settings.setKeepScreenOn(it) } }, setNoteTyping = { scope.launch { container.settings.setNoteTypingFirst(it) } },
            setWeekMonday = { scope.launch { container.settings.setWeekStartsMonday(it) } }, setReminder = { scope.launch { container.settings.setDefaultReminderMin(it) } },
            setUiSounds = { scope.launch { container.settings.setUiSounds(it) } },
        )
    }

    val exportPick = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { it?.let(container.backup::exportAll) }
    val openPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(container.backup::open) }
    val backupFileName = stringResource(R.string.backup_file_name, remember { java.time.LocalDate.now().toString() }) + ".noteri"
    BackupDialogs(container.backup, container.backup.ui.collectAsState().value)

    LargeTitleScaffold(title = stringResource(R.string.settings), onBack = onBack) {
        section(R.string.settings_appearance) { AppearanceSection(prefs, actions) }
        section(R.string.settings_library) { LibrarySection(sort, columns, prefs, actions) }
        section(R.string.settings_write) { WriteSection(ink, prefs, actions, onCalibrate) }
        section(R.string.settings_today) { TodaySection(prefs, actions, onPermissions) }
        section(R.string.settings_widget) {
            SettingsRow(NoteriIcons.Library, stringResource(R.string.settings_widget_style), chevron = false,
                value = if (widgets == 0) stringResource(R.string.settings_widget_none) else stringResource(R.string.settings_widget_count, widgets))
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
            SettingsDivider()
            SettingsRow(NoteriIcons.Copy, stringResource(R.string.settings_report), onClick = {
                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Noteri", Diagnostics.text(ctx, version, prefs)))
                Toast.makeText(ctx, reported, Toast.LENGTH_SHORT).show()
            })
        }
    }
}

private fun LazyListScope.section(title: Int, content: @Composable () -> Unit) {
    item(key = "s$title") { SettingsSection(stringResource(title), content) }
}
