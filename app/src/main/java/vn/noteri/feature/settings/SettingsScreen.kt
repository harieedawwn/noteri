package vn.noteri.feature.settings

import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.components.LargeTitleScaffold
import vn.noteri.feature.backup.BackupDialogs
import vn.noteri.feature.update.UpdateController

/** The pages of settings: [Root] lists the others (docs/DESIGN.md "Cài đặt"). */
enum class SettingsPage(val title: Int) {
    Root(R.string.settings), Write(R.string.settings_write), Look(R.string.settings_appearance), Library(R.string.settings_library),
    Today(R.string.settings_today), Widget(R.string.settings_widget), Backup(R.string.settings_backup), App(R.string.settings_app),
}

/** Settings: root with the theme picker and grouped navigation rows, plus one sub-screen per group. Back leaves a sub-screen first. */
@Composable
fun SettingsScreen(onBack: () -> Unit, onPermissions: () -> Unit, onCalibrate: () -> Unit = {}, startPage: SettingsPage = SettingsPage.Root) {
    val ctx = LocalContext.current
    val container = remember { (ctx.applicationContext as App).container }
    val prefs by container.settings.flow.collectAsState(AppPrefs())
    val scope = rememberCoroutineScope()
    val ink by container.inkPrefs.flow.collectAsState(InkSettings())
    val sort by container.libraryPrefs.sort.collectAsState(SortMode.RECENT_EDIT)
    val columns by container.libraryPrefs.columns.collectAsState(2)
    val widgets = remember { WidgetCount.placed(ctx) }
    var page by rememberSaveable { mutableStateOf(startPage) }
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
            setUiSounds = { scope.launch { container.settings.setUiSounds(it) } }, setMuteInSilent = { scope.launch { container.settings.setMuteInSilent(it) } }, setSnap = { scope.launch { container.inkPrefs.setSnap(it) } },
        )
    }
    BackHandler(page != SettingsPage.Root) { page = SettingsPage.Root }
    val fade = if (NoteriTheme.reducedMotion) androidx.compose.animation.core.snap<Float>() else Motion.standard<Float>(Motion.SHORT_MS)
    Crossfade(page, animationSpec = fade, label = "settings-page") { p ->
        val leave = if (p == SettingsPage.Root) onBack else ({ page = SettingsPage.Root })
        LargeTitleScaffold(title = stringResource(p.title), onBack = leave) {
            item(key = "page-${p.name}") {
                androidx.compose.foundation.layout.Column {
                    when (p) {
                        SettingsPage.Root -> SettingsRoot(prefs, ink, sort, columns, widgets, actions) { page = it }
                        SettingsPage.Write -> WritePage(ink, prefs, actions, onCalibrate)
                        SettingsPage.Look -> AppearancePage(prefs, actions)
                        SettingsPage.Library -> LibraryPage(sort, columns, prefs, actions)
                        SettingsPage.Today -> TodayPage(prefs, actions, onPermissions)
                        SettingsPage.Widget -> WidgetPage(widgets)
                        SettingsPage.Backup -> BackupPage(container)
                        SettingsPage.App -> AppPage(container, prefs, onPermissions)
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupPage(container: vn.noteri.AppContainer) {
    val exportPick = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { it?.let(container.backup::exportAll) }
    val openPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(container.backup::open) }
    val backupFileName = stringResource(R.string.backup_file_name, remember { java.time.LocalDate.now().toString() }) + ".noteri"
    BackupDialogs(container.backup, container.backup.ui.collectAsState().value)
    SettingsGroup {
        SettingsRow(NoteriIcons.Archive, stringResource(R.string.backup_all), onClick = { exportPick.launch(backupFileName) })
        SettingsRow(NoteriIcons.File, stringResource(R.string.backup_restore), onClick = { openPick.launch(arrayOf("*/*")) })
        SettingsRow(NoteriIcons.Folder, stringResource(R.string.backup_import_old), onClick = { openPick.launch(arrayOf("*/*")) }, last = true)
    }
}

@Composable
private fun AppPage(container: vn.noteri.AppContainer, prefs: AppPrefs, onPermissions: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = remember { ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.PackageInfoFlags.of(0)).versionName ?: "" }
    val upToDate = stringResource(R.string.update_none)
    val failed = stringResource(R.string.update_failed)
    val reported = stringResource(R.string.settings_report_done)
    val checking by container.updates.checking.collectAsState()
    SettingsGroup {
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
        SettingsRow(NoteriIcons.Bell, stringResource(R.string.settings_permissions), onClick = onPermissions)
        SettingsRow(NoteriIcons.Gear, stringResource(R.string.settings_version), value = version, chevron = false)
        SettingsRow(NoteriIcons.Copy, stringResource(R.string.settings_report), last = true, onClick = {
            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Noteri", Diagnostics.text(ctx, version, prefs)))
            Toast.makeText(ctx, reported, Toast.LENGTH_SHORT).show()
        })
    }
}
