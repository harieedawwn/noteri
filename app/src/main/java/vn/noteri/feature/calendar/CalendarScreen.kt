package vn.noteri.feature.calendar

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import vn.noteri.R
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.Todo
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.UndoSnack
import vn.noteri.feature.calendar.drag.DragItem
import vn.noteri.feature.calendar.drag.Draft
import vn.noteri.feature.calendar.drag.Landing
import vn.noteri.feature.calendar.drag.landing
import vn.noteri.feature.calendar.drag.landingLabel
import vn.noteri.feature.today.TextAction
import java.time.LocalDate
import java.time.ZoneId

/** The sheet that is open over the calendar, at most one. */
private sealed interface CalSheet {
    data class Day(val day: LocalDate) : CalSheet
    data class Event(val event: AgendaItem) : CalSheet
    data class ToDo(val todo: Todo) : CalSheet
    data class Form(val seed: EventSeed) : CalSheet
    data object Timetable : CalSheet
    data object Accounts : CalSheet
}

/** Lịch tab: header, view switcher and the current view, quick add and the sheets. Gestures: [CalendarBody]. */
@Composable
fun CalendarScreen(vm: CalendarViewModel, onSettings: () -> Unit) {
    val mode by vm.mode.collectAsState()
    val anchor by vm.anchor.collectAsState()
    val compact by vm.compact.collectAsState()
    val monday by vm.monday.collectAsState()
    val local by vm.local.collectAsState()
    val events by vm.events.collectAsState()
    val today by vm.today.collectAsState()
    val granted by vm.calendarGranted.collectAsState()
    val canWrite by vm.canWrite.collectAsState()
    val denials by vm.permissionDenials.collectAsState()
    val ctx = remember(today, events, local) { local?.let { CalCtx(today, it.monday, it.marks, events, it.todos, it.timetable) } }
    var sheet by remember { mutableStateOf<CalSheet?>(null) }
    // The agenda half sheet over Tháng (Đủ) and Tuần.
    var peek by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        vm.onPermissionResult(r[Manifest.permission.READ_CALENDAR] == true)
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.onResume() else if (e == Lifecycle.Event.ON_STOP) vm.onStop() }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
    val hasAgenda = mode == CalMode.MONTH && compact
    val actions = remember(vm, hasAgenda) {
        CalActions(
            onTapDay = { d ->
                val again = d == vm.anchor.value && (hasAgenda || peek)
                vm.select(d)
                if (vm.mode.value != CalMode.DAY) { if (again) { peek = false; vm.setMode(CalMode.DAY) } else if (!hasAgenda) peek = true }
            },
            onOpenDay = { vm.select(it); sheet = CalSheet.Day(it) },
            onAnchor = vm::select,
            onOpenEvent = { sheet = CalSheet.Event(it) },
            onOpenTodo = { sheet = CalSheet.ToDo(it) },
            onToggleTask = { vm.setDone(it.id, !it.done) },
        )
    }
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val bottomInset = if (imeOpen) Space.xs else Sizes.tabBarHeight + Sizes.tabBarGap * 2 + nav
    val c = NoteriTheme.colors
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            CalendarHeader(
                year = anchor.year, title = periodTitle(mode, anchor, monday), mode = mode, compact = compact, showToday = !inCurrentPeriod(mode, anchor, today, monday),
                onMode = { peek = false; vm.setMode(it) }, onToday = vm::goToday, onSettings = onSettings, onStyle = { peek = false; vm.setCompact(!compact) },
                onTimetable = { sheet = CalSheet.Timetable }, onAccounts = if (granted) ({ sheet = CalSheet.Accounts }) else null,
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
            Box(Modifier.weight(1f)) {
                if (ctx != null) CalendarBody(
                    ctx, mode, anchor, compact, actions, vm, peek = peek && !hasAgenda && mode != CalMode.DAY, onPeek = { peek = it },
                    formOpen = sheet is CalSheet.Form, onDraft = { d -> vm.select(d.day); sheet = CalSheet.Form(d.seed()) },
                )
            }
            // The bar belongs to the calendar, so a sideways swipe on it must not reach the tab pager.
            if (mode != CalMode.MONTH || compact) Box(Modifier.draggable(rememberDraggableState { }, Orientation.Horizontal)) {
                QuickAddBar(today, anchor, monday, canWrite, { vm.quickAdd(it, anchor) })
            }
            Box(Modifier.height(bottomInset))
        }
        Snacks(vm, ctx?.zone, Modifier.align(Alignment.BottomCenter).padding(bottom = nav + Sizes.tabBarGap * 2 + Sizes.tabBarHeight, start = Space.screen, end = Space.screen))
    }
    if (ctx != null) Sheets(sheet, ctx, vm, canWrite, { sheet = it }) { id ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, vm.eventUri(id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

private fun Draft.seed() = EventSeed(day, start, end - start)

@Composable
private fun Sheets(sheet: CalSheet?, ctx: CalCtx, vm: CalendarViewModel, canWrite: Boolean, show: (CalSheet?) -> Unit, openExternal: (Long) -> Unit) {
    when (sheet) {
        null -> Unit
        is CalSheet.Day -> DaySheet(sheet.day, ctx, vm, ctx.markOn(sheet.day), { show(CalSheet.Event(it)) }, { show(CalSheet.Form(EventSeed(sheet.day))) }) { show(null) }
        is CalSheet.Event -> key(sheet) {
            EventSheet(sheet.event, ctx, vm, canWrite, onEdit = { show(CalSheet.Form(sheet.event.seed(ctx.zone))) }, onOpenExternal = { openExternal(sheet.event.eventId); show(null) }) { show(null) }
        }
        is CalSheet.ToDo -> TodoSheet(sheet.todo, vm) { show(null) }
        is CalSheet.Form -> AddEventSheet(sheet.seed, vm) { show(null) }
        CalSheet.Timetable -> TimetableEditor(vm) { show(null) }
        CalSheet.Accounts -> AccountsSheet(vm) { show(null) }
    }
}

private fun AgendaItem.seed(zone: ZoneId): EventSeed {
    val at = landing(zone)
    return EventSeed(at.day, at.start, if (allDay) EventSeed(at.day).duration else DragItem.OfEvent(this, at.day, zone).duration, this)
}

/** One line at the bottom: a message, or what just changed with "Hoàn tác". */
@Composable
private fun Snacks(vm: CalendarViewModel, zone: ZoneId?, modifier: Modifier) {
    val msg by vm.message.collectAsState()
    val undo by vm.undo.collectAsState()
    val u = undo
    val m = msg
    if (m != null) UndoSnack(stringResource(m), null, {}, vm::clearMessage, modifier)
    else if (u != null) key(u) {
        val text = when (u) {
            is CalUndo.DeletedTodo -> stringResource(R.string.today_todo_deleted, u.todo.text)
            is CalUndo.DeletedEvent -> stringResource(R.string.cal_event_deleted, u.event.title)
            is CalUndo.MovedTodo -> stringResource(R.string.cal_moved, landingLabel(Landing(LocalDate.parse(u.after.date), u.after.time), null))
            is CalUndo.MovedEvent -> stringResource(R.string.cal_moved, landingLabel(u.after.landing(zone ?: ZoneId.systemDefault()), null))
        }
        UndoSnack(text, stringResource(R.string.undo), vm::undoLast, vm::clearUndo, modifier)
    }
}
