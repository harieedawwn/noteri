package vn.noteri.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import vn.noteri.R
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.settings.SettingsSwitch
import vn.noteri.feature.today.Pill
import vn.noteri.feature.today.TextAction
import vn.noteri.feature.today.TimeDialog
import vn.noteri.feature.today.TodayField
import vn.noteri.feature.today.formatMinutes
import vn.noteri.feature.today.longVi
import vn.noteri.feature.today.todosFor
import java.time.LocalDate

private val REMINDER_OPTIONS = listOf(null to R.string.today_reminder_none, 0 to R.string.today_reminder_0, 10 to R.string.today_reminder_10, 30 to R.string.today_reminder_30, 60 to R.string.today_reminder_60)
private const val DEFAULT_TIME = 9 * 60

/** Long-press on a day: colour, "Ngày quan trọng", note, the day's events and tasks, quick add and "Thêm sự kiện". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DaySheet(day: LocalDate, ctx: CalCtx, vm: CalendarViewModel, mark: DayMark?, onOpenEvent: (Long) -> Unit, onAddEvent: () -> Unit, onClose: () -> Unit) {
    val c = NoteriTheme.colors
    var color by remember(day) { mutableStateOf(mark?.color) }
    var important by remember(day) { mutableStateOf(mark?.important == true) }
    var note by remember(day) { mutableStateOf(mark?.note.orEmpty()) }
    var task by remember { mutableStateOf("") }
    var time by remember { mutableStateOf<Int?>(null) }
    var reminder by remember { mutableStateOf<Int?>(null) }
    var pickTime by remember { mutableStateOf(false) }
    val defaultReminder by vm.defaultReminder.collectAsState()
    val canWrite by vm.canWrite.collectAsState()
    val tasks = remember(ctx, day) { todosFor(ctx.allTodos, day, ctx.today) }
    val events = ctx.eventsOn(day)
    fun close() { vm.setMark(day, color, note, important); onClose() }
    NoteriSheet(::close, day.longVi()) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            QuickAddBar(ctx.today, day, ctx.monday, canWrite, { vm.quickAdd(it, day) }, Modifier.background(c.surface))
            Text(stringResource(R.string.today_day_color), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.s))
            FlowRow(Modifier.padding(vertical = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Pill(stringResource(R.string.today_day_color_none), color == null, { color = null })
                DayColors.all.forEachIndexed { i, col ->
                    Box(
                        Modifier.size(Sizes.touchMin).background(col, CircleShape).then(if (color == i) Modifier.border(Sizes.ringBold, c.accent, CircleShape) else Modifier)
                            .clickable { color = i }.semantics { contentDescription = "#${i + 1}" },
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.cal_important_switch), style = NoteriTheme.type.body, color = c.ink)
                    Text(stringResource(R.string.cal_important_hint), style = NoteriTheme.type.caption, color = c.ink2)
                }
                SettingsSwitch(important) { important = it }
            }
            Text(stringResource(R.string.today_day_note), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.s))
            TodayField(note, { note = it }, stringResource(R.string.today_day_note_hint), Modifier.padding(vertical = Space.s), singleLine = false)
            Text(stringResource(R.string.cal_sheet_events), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.s))
            if (events.isEmpty()) Text(stringResource(R.string.cal_sheet_no_events), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(vertical = Space.xs))
            events.forEach { EventRow(it, ctx.zone, { onOpenEvent(it.eventId) }) }
            TextAction(stringResource(R.string.today_add_event), onAddEvent)
            Text(stringResource(R.string.cal_sheet_tasks), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.s))
            tasks.forEach { t ->
                TaskRow(t, { vm.setDone(t.id, !t.done) }, trailing = {
                    Icon(NoteriIcons.Trash, stringResource(R.string.cal_delete), tint = c.ink2, modifier = Modifier.size(Sizes.touch).clickable { vm.deleteTodo(t) }.padding(Space.m))
                })
            }
            TodayField(task, { task = it }, stringResource(R.string.today_todo_hint), Modifier.padding(vertical = Space.s))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Pill(time?.let(::formatMinutes) ?: stringResource(R.string.today_task_no_time), time != null, { pickTime = true })
                if (time != null) REMINDER_OPTIONS.forEach { (m, res) -> Pill(stringResource(res), reminder == m, { reminder = m }) }
            }
            TextAction(stringResource(R.string.today_todo_add), {
                if (task.isNotBlank()) { vm.addTodo(task, day, time, reminder); task = ""; time = null; reminder = null }
            })
            TextAction(stringResource(R.string.save), ::close)
        }
    }
    if (pickTime) TimeDialog(time ?: DEFAULT_TIME, { if (time == null) reminder = defaultReminder; time = it; pickTime = false }, { pickTime = false })
}
