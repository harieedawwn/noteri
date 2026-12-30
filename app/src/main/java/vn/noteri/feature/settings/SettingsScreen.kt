package vn.noteri.feature.settings

import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.AppContainer
import vn.noteri.R
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.Desk
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.SettingsBento
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.LargeTitleScaffold
import vn.noteri.feature.backup.BackupDialogs
import java.time.LocalDate

/** Settings: a live bento home and one page per tile. Back leaves a page (or the search) first. */
@Composable
fun SettingsScreen(onBack: () -> Unit, onPermissions: () -> Unit, onCalibrate: () -> Unit = {}, startPage: SettingsPage = SettingsPage.Root) {
    val ctx = LocalContext.current
    val container = remember { (ctx.applicationContext as App).container }
    val prefs by container.settings.flow.collectAsState(AppPrefs())
    val scope = rememberCoroutineScope()
    val ink by container.inkPrefs.flow.collectAsState(InkSettings())
    val sort by container.libraryPrefs.sort.collectAsState(SortMode.RECENT_EDIT)
    val columns by container.libraryPrefs.columns.collectAsState(2)
    val list by container.libraryPrefs.list.collectAsState(container.libraryPrefs.listNow)
    val paper by container.libraryPrefs.paper.collectAsState(vn.noteri.core.model.Paper())
    val widgets = remember { WidgetCount.placed(ctx) }
    val version = remember { (if (Build.VERSION.SDK_INT >= 33) ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.PackageInfoFlags.of(0)) else @Suppress("DEPRECATION") ctx.packageManager.getPackageInfo(ctx.packageName, 0)).versionName ?: "" }
    val week = remember { weekOf(LocalDate.now()) }
    val marks by container.today.marks(week.first(), week.last()).collectAsState(emptyList())
    val capsule = vn.noteri.feature.update.rememberUpdateCapsule()
    val recognizeState by container.recognition.state.collectAsState()
    val calPrefs = remember { vn.noteri.core.data.today.CalendarPrefs.of(ctx) }
    val hidden by calPrefs.hiddenCalendars.collectAsState()
    val target by calPrefs.targetCalendar.collectAsState()
    var resumes by remember { mutableStateOf(0) }
    val lifeOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifeOwner) {
        val o = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumes++ }
        lifeOwner.lifecycle.addObserver(o); onDispose { lifeOwner.lifecycle.removeObserver(o) }
    }
    val calendars by androidx.compose.runtime.produceState(emptyList<vn.noteri.core.data.today.CalendarInfo>(), resumes) { value = container.calendar.allCalendars() }
    val model = SettingsModel(
        calendars = calendars, hiddenCalendars = hidden, targetCalendar = target,
        prefs = prefs, ink = ink, sort = sort, columns = columns, list = list, paper = paper, widgets = widgets, version = version,
        weekColors = week.map { d -> marks.firstOrNull { it.date == d.toString() }?.color }, todayIndex = LocalDate.now().dayOfWeek.value - 1,
        calendarLinked = container.calendar.canRead(), recognizeState = recognizeState,
        autoBackupFolder = vn.noteri.feature.backup.auto.AutoBackup.folderName(prefs.autoBackupUri), updateAvailable = capsule != vn.noteri.feature.update.UpdateCapsule.None,
    )
    val s = container.settings; val ip = container.inkPrefs; val lp = container.libraryPrefs
    val actions = remember(container) {
        SettingsActions(
            setMode = { scope.launch { s.setMode(it) } }, setPalette = { scope.launch { s.setPalette(it) } }, setHue = { h, st -> scope.launch { s.setHue(h, st) } },
            setDesk = { scope.launch { s.setDesk(it) } },
            setReduce = { scope.launch { s.setReduceEffects(it) } },
            setSort = { scope.launch { lp.setSort(it) } }, setColumns = { scope.launch { lp.setColumns(it) } }, setShowRecent = { scope.launch { s.setShowRecent(it) } },
            setList = { scope.launch { lp.setList(it) } }, setPaper = { scope.launch { lp.setPaper(it) } }, setFolderPages = { scope.launch { s.setFolderPages(it) } },
            setStartOn = { scope.launch { s.setStartOn(it) } }, setIntro = { scope.launch { s.setIntro(it) } }, setHaptics = { scope.launch { s.setHaptics(it) } },
            setDockSize = { scope.launch { s.setDockSize(it) } },
            setPalm = { scope.launch { ip.setPalmRejection(it) } }, setFinger = { scope.launch { ip.setDrawWithFinger(it) } },
            setSmoothing = { scope.launch { ip.setSmoothing(it) } }, setSmoothMode = { scope.launch { ip.setSmoothMode(it) } }, setHoldShape = { scope.launch { ip.setHoldToShape(it) } }, setKeepOn = { scope.launch { s.setKeepScreenOn(it) } },
            setNoteTyping = { scope.launch { s.setNoteTypingFirst(it) } }, setSnap = { scope.launch { ip.setSnap(it) } },
            setGestureMap = { scope.launch { ip.setGestureMap(it) } },
            setWeekMonday = { scope.launch { s.setWeekStartsMonday(it) } }, setReminder = { scope.launch { s.setDefaultReminderMin(it); container.alarms.rescheduleAll() } },
            setUiSounds = { scope.launch { s.setUiSounds(it) } }, setMuteInSilent = { scope.launch { s.setMuteInSilent(it) } },
            onPermissions = onPermissions, onCalibrate = onCalibrate,
            setRecognize = { if (it) container.recognition.enable() else container.recognition.disable() },
            retryRecognize = { container.recognition.retryDownload() },
            setCalendarShown = { id, on -> calPrefs.setCalendarShown(id, on) }, setCalendarTarget = { calPrefs.setTarget(it) },
            setSmartReminders = { scope.launch { s.setSmartReminders(it); container.alarms.rescheduleAll() } },
            pickAutoBackup = {}, stopAutoBackup = { scope.launch { container.autoBackup.stop() } },
        )
    }
    SettingsContent(model, actions, onBack, startPage, backup = { BackupPage(container) }, app = { AppPage(model, actions, container) })
}

/** Monday-first dates of the week containing [d]. */
internal fun weekOf(d: LocalDate): List<LocalDate> = d.minusDays((d.dayOfWeek.value - 1).toLong()).let { mon -> List(7) { mon.plusDays(it.toLong()) } }

/** Stateless settings UI (screenshot tests drive this directly). [backup] and [app] hold the pages that need the app container. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SettingsContent(
    m: SettingsModel, a: SettingsActions, onBack: () -> Unit, startPage: SettingsPage = SettingsPage.Root,
    backup: @Composable () -> Unit = {}, app: @Composable () -> Unit = {},
) {
    val c = NoteriTheme.colors
    var page by rememberSaveable { mutableStateOf(startPage) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var highlight by remember { mutableStateOf<String?>(null) }
    var lastDown by remember { mutableStateOf(Offset.Zero) }
    var reveal by remember { mutableStateOf<Reveal?>(null) }
    val reduced = NoteriTheme.reducedMotion
    var revealId by remember { mutableStateOf(0) }
    val actions = a.copy(setMode = { mode ->
        if (!reduced && mode != m.prefs.mode) reveal = Reveal(lastDown, c.bg, ++revealId)
        a.setMode(mode)
    })
    val jump: (SettingsEntry) -> Unit = { e -> highlight = e.id; searching = false; query = ""; page = e.page }
    BackHandler(page != SettingsPage.Root || searching) { if (searching && page == SettingsPage.Root) { searching = false; query = "" } else page = SettingsPage.Root }
    Desk(Modifier.fillMaxSize().pointerInput(Unit) {
        awaitEachGesture { lastDown = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position }
    }) {
        SharedTransitionLayout {
            AnimatedContent(
                page, label = "settings-page",
                transitionSpec = {
                    if (reduced) (androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None)
                    else fadeIn(Motion.standard(Motion.MEDIUM_MS)) togetherWith fadeOut(Motion.exit(Motion.SHORT_MS))
                },
            ) { p ->
                val scopes = if (reduced) null else SettingsScopes(this@SharedTransitionLayout, this)
                CompositionLocalProvider(LocalSettingsScopes provides scopes, LocalHighlight provides highlight) {
                    val leave = { if (p == SettingsPage.Root) onBack() else { page = SettingsPage.Root; highlight = null } }
                    LargeTitleScaffold(
                        title = stringResource(p.title), onBack = leave,
                    ) {
                        item(key = "page-${p.name}") {
                            Column(Modifier.fillMaxWidth()) {
                                if (p == SettingsPage.Root) {
                                    if (searching) SettingsSearch(query, { query = it }, onPick = jump)
                                    else { SettingsSearchField { searching = true }; SettingsHome(m, actions) { page = it; highlight = null } }
                                } else {
                                    if (p != SettingsPage.Gestures) PageHeader(p, m)
                                    val more = highlight?.let { id -> SettingsIndex.all.any { it.id == id && it.more } } == true
                                    when (p) {
                                        SettingsPage.Look -> LookPage(m, actions, more)
                                        SettingsPage.Library -> LibraryPage(m, actions)
                                        SettingsPage.Write -> WritePage(m, actions, more)
                                        SettingsPage.Gestures -> GesturesPage(m, actions)
                                        SettingsPage.Today -> TodayPage(m, actions)
                                        SettingsPage.Sound -> SoundPage(m, actions)
                                        SettingsPage.Widget -> WidgetPage(m)
                                        SettingsPage.Backup -> backup()
                                        SettingsPage.App -> app()
                                        SettingsPage.Root -> Unit
                                    }
                                    LookingFor(SettingsIndex.related(p), jump)
                                }
                            }
                        }
                    }
                }
            }
        }
        ThemeReveal(reveal, c.bg) { reveal = null }
    }
}

/** The tile's live preview, enlarged on top of its page (shares bounds with the tile for the container transform). */
@Composable
private fun PageHeader(page: SettingsPage, m: SettingsModel) {
    Box(Modifier.fillMaxWidth().padding(top = Space.s).settingsBounds(page).clip(Shapes.card).background(NoteriTheme.colors.surface).padding(Space.m)) {
        SettingsPreview(page, m, height = SettingsBento.headerHeight)
    }
}

@Composable
private fun BackupPage(container: AppContainer) {
    val exportPick = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { it?.let(container.backup::exportAll) }
    val openPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(container.backup::open) }
    val backupFileName = stringResource(R.string.backup_file_name, remember { LocalDate.now().toString() }) + ".noteri"
    BackupDialogs(container.backup, container.backup.ui.collectAsState().value)
    val scope = rememberCoroutineScope()
    val prefs by container.settings.flow.collectAsState(AppPrefs())
    val treePick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { it?.let { u -> scope.launch { container.autoBackup.setFolder(u) } } }
    val folder = vn.noteri.feature.backup.auto.AutoBackup.folderName(prefs.autoBackupUri)
    SettingsGroup {
        SettingsRow(NoteriIcons.Archive, stringResource(R.string.backup_all), onClick = { exportPick.launch(backupFileName) }, id = SettingsId.BACKUP)
        SettingsRow(NoteriIcons.File, stringResource(R.string.backup_restore), onClick = { openPick.launch(arrayOf("*/*")) }, id = SettingsId.RESTORE)
        SettingsRow(NoteriIcons.Folder, stringResource(R.string.backup_import_old), onClick = { openPick.launch(arrayOf("*/*")) }, last = true, id = SettingsId.IMPORT_OLD)
    }
    SettingsGroup {
        SettingsRow(NoteriIcons.Archive, stringResource(R.string.auto_backup), onClick = { treePick.launch(null) }, id = SettingsId.AUTO_BACKUP,
            value = if (folder.isEmpty()) stringResource(R.string.auto_backup_off) else folder, last = folder.isEmpty())
        if (folder.isNotEmpty()) SettingsRow(NoteriIcons.Close, stringResource(R.string.auto_backup_stop), chevron = false,
            onClick = { scope.launch { container.autoBackup.stop() } }, last = true)
    }
    Text(stringResource(R.string.auto_backup_desc), style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2,
        modifier = Modifier.padding(top = Space.m, start = Space.s, end = Space.s))
}
