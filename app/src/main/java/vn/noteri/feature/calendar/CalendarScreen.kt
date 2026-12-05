package vn.noteri.feature.calendar

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import vn.noteri.R
import vn.noteri.core.data.today.monthGrid
import vn.noteri.core.data.today.weekOf
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.UndoSnack
import vn.noteri.feature.today.TextAction
import java.time.LocalDate
import java.time.YearMonth

/** Identity of the shown period: changing it animates (slide for a new period, zoom for a new view, fade for the month style). */
data class PeriodKey(val mode: CalMode, val index: Long, val compact: Boolean) {
    /** A date inside this period (used to keep drawing the outgoing page while it animates away). */
    fun refDate(): LocalDate = when (mode) {
        CalMode.DAY, CalMode.WEEK -> LocalDate.ofEpochDay(index)
        CalMode.MONTH -> LocalDate.of((index / MONTHS).toInt(), (index % MONTHS).toInt() + 1, 1)
    }
}

private const val MONTHS = 12L

fun periodKey(mode: CalMode, anchor: LocalDate, monday: Boolean, compact: Boolean): PeriodKey = when (mode) {
    CalMode.DAY -> PeriodKey(mode, anchor.toEpochDay(), false)
    CalMode.WEEK -> PeriodKey(mode, weekOf(anchor, monday).first().toEpochDay(), false)
    CalMode.MONTH -> PeriodKey(mode, anchor.year * MONTHS + anchor.monthValue - 1, compact)
}

/** Lịch tab: header, view switcher and the current view, quick add, day sheet and timetable. Pinch = change view, swipe = change period. */
@Composable
fun CalendarScreen(vm: CalendarViewModel, onSettings: () -> Unit) {
    val mode by vm.mode.collectAsState()
    val anchor by vm.anchor.collectAsState()
    val compact by vm.compact.collectAsState()
    val monday by vm.monday.collectAsState()
    val marks by vm.marks.collectAsState()
    val todos by vm.todos.collectAsState()
    val timetable by vm.timetable.collectAsState()
    val events by vm.events.collectAsState()
    val granted by vm.calendarGranted.collectAsState()
    val canWrite by vm.canWrite.collectAsState()
    val denials by vm.permissionDenials.collectAsState()
    val undo by vm.undo.collectAsState()
    val today = vm.today
    val ctx = remember(today, monday, marks, events, todos, timetable) { CalCtx(today, monday, marks, events, todos, timetable) }
    var daySheet by remember { mutableStateOf<LocalDate?>(null) }
    var addEvent by remember { mutableStateOf<LocalDate?>(null) }
    var showTimetable by remember { mutableStateOf(false) }
    var showAccounts by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(TransformOrigin.Center) }
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        vm.onPermissionResult(r[Manifest.permission.READ_CALENDAR] == true)
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.onResume() }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
    val actions = remember(vm, context) {
        CalActions(
            onSelect = vm::select, onOpenDay = { vm.select(it); daySheet = it },
            onOpenEvent = { id -> runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, vm.eventUri(id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
            onToggleTask = { vm.setDone(it.id, !it.done) },
        )
    }
    val monthActions = remember(actions, compact, mode) {
        if (mode == CalMode.MONTH && !compact) CalActions({ actions.onOpenDay(it) }, actions.onOpenDay, actions.onOpenEvent, actions.onToggleTask)
        else if (mode == CalMode.WEEK) CalActions({ vm.select(it); vm.setMode(CalMode.DAY) }, actions.onOpenDay, actions.onOpenEvent, actions.onToggleTask)
        else actions
    }
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val bottomInset = if (imeOpen) Space.xs else Sizes.tabBarHeight + Sizes.tabBarGap * 2 + nav
    val showBar = !(mode == CalMode.MONTH && !compact)
    val c = NoteriTheme.colors
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            CalendarHeader(
                year = anchor.year, title = periodTitle(mode, anchor, monday), mode = mode, compact = compact, showToday = !inCurrentPeriod(mode, anchor, today, monday),
                onMode = vm::setMode, onToday = vm::goToday, onSettings = onSettings, onStyle = { vm.setCompact(!compact) }, onTimetable = { showTimetable = true },
                onAccounts = if (granted) ({ showAccounts = true }) else null,
            )
            if (!granted) TextAction(
                stringResource(if (denials >= 2) R.string.today_open_app_settings else R.string.cal_connect),
                {
                    if (denials >= 2) context.startActivity(
                        Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    ) else launcher.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                },
                Modifier.padding(horizontal = Space.s),
            )
            BoxWithConstraints(Modifier.weight(1f).fillMaxSize()) {
                val gutterFrac = CalendarDims.hourGutter / maxWidth
                PeriodPages(mode, anchor, compact, ctx, monthActions, origin, Modifier.fillMaxSize().calendarGestures(vm::shift) { zoomIn, fx, fy ->
                    val next = pinchTarget(mode, zoomIn)
                    if (next != mode) {
                        origin = TransformOrigin(fx, fy)
                        vm.select(dateAt(mode, anchor, monday, fx, fy, gutterFrac))
                        vm.setMode(next)
                    }
                })
            }
            if (showBar) QuickAddBar(today, anchor, monday, canWrite, { vm.quickAdd(it, anchor) })
            Box(Modifier.height(bottomInset))
        }
        val msg by vm.message.collectAsState()
        msg?.let {
            UndoSnack(
                stringResource(it), null, {}, vm::clearMessage,
                Modifier.align(Alignment.BottomCenter).padding(bottom = nav + Sizes.tabBarGap * 2 + Sizes.tabBarHeight, start = Space.screen, end = Space.screen),
            )
        }
        undo?.let {
            UndoSnack(
                stringResource(R.string.today_todo_deleted, it.todo.text), stringResource(R.string.undo), vm::undoDelete, vm::clearUndo,
                Modifier.align(Alignment.BottomCenter).padding(bottom = nav + Sizes.tabBarGap * 2 + Sizes.tabBarHeight, start = Space.screen, end = Space.screen),
            )
        }
    }
    daySheet?.let { d -> DaySheet(d, ctx, vm, marks[d.toString()], actions.onOpenEvent, { addEvent = d }) { daySheet = null } }
    addEvent?.let { AddEventSheet(it, vm) { addEvent = null } }
    if (showTimetable) TimetableEditor(vm) { showTimetable = false }
    if (showAccounts) AccountsSheet(vm) { showAccounts = false }
}

@Composable
private fun PeriodPages(mode: CalMode, anchor: LocalDate, compact: Boolean, ctx: CalCtx, actions: CalActions, origin: TransformOrigin, modifier: Modifier) {
    val reduced = NoteriTheme.reducedMotion
    val key = periodKey(mode, anchor, ctx.monday, compact)
    AnimatedContent(
        targetState = key, modifier = modifier, label = "period",
        transitionSpec = {
            when {
                reduced -> EnterTransition.None togetherWith ExitTransition.None
                initialState.mode != targetState.mode -> {
                    val zoomIn = targetState.mode.ordinal < initialState.mode.ordinal
                    (fadeIn(Motion.emphasized(Motion.MEDIUM_MS)) + scaleIn(Motion.emphasized(Motion.MEDIUM_MS), if (zoomIn) ZOOM_FROM else ZOOM_BACK, origin)) togetherWith
                        (fadeOut(Motion.exit(Motion.MEDIUM_MS)) + scaleOut(Motion.exit(Motion.MEDIUM_MS), if (zoomIn) ZOOM_BACK else ZOOM_FROM, origin))
                }
                initialState.index == targetState.index -> fadeIn(Motion.standard()) togetherWith fadeOut(Motion.standard())
                else -> {
                    val dir = if (targetState.index > initialState.index) 1 else -1
                    (slideInHorizontally(Motion.emphasized(Motion.MEDIUM_MS)) { dir * it / SLIDE_DIV } + fadeIn(Motion.standard(Motion.MEDIUM_MS))) togetherWith
                        (slideOutHorizontally(Motion.exit(Motion.MEDIUM_MS)) { -dir * it / SLIDE_DIV } + fadeOut(Motion.exit(Motion.MEDIUM_MS)))
                }
            }
        },
    ) { k ->
        val d = if (k == key) anchor else k.refDate()
        when (k.mode) {
            CalMode.MONTH -> if (k.compact) MonthCompactView(ctx, d, actions) else MonthFullView(ctx, d, actions)
            CalMode.WEEK -> WeekView(ctx, d, actions)
            CalMode.DAY -> DayView(ctx, d, actions)
        }
    }
}

private const val ZOOM_FROM = 0.9f
private const val ZOOM_BACK = 1.1f
private const val SLIDE_DIV = 4

private fun inCurrentPeriod(mode: CalMode, anchor: LocalDate, today: LocalDate, monday: Boolean): Boolean = when (mode) {
    CalMode.DAY -> anchor == today
    CalMode.WEEK -> weekOf(anchor, monday).contains(today)
    CalMode.MONTH -> YearMonth.from(anchor) == YearMonth.from(today)
}

/** The day under a pinch centre (fractions of the page) so the zoom lands on what the fingers were over. */
fun dateAt(mode: CalMode, anchor: LocalDate, monday: Boolean, fx: Float, fy: Float, gutterFrac: Float): LocalDate = when (mode) {
    CalMode.MONTH -> monthGrid(YearMonth.from(anchor), monday).let { g ->
        val rows = g.size / DAYS_IN_WEEK
        g[((fy * rows).toInt().coerceIn(0, rows - 1)) * DAYS_IN_WEEK + (fx * DAYS_IN_WEEK).toInt().coerceIn(0, DAYS_IN_WEEK - 1)]
    }
    CalMode.WEEK -> weekOf(anchor, monday)[(((fx - gutterFrac) / (1f - gutterFrac)) * DAYS_IN_WEEK).toInt().coerceIn(0, DAYS_IN_WEEK - 1)]
    CalMode.DAY -> anchor
}
