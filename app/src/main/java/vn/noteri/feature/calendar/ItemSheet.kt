package vn.noteri.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.Todo
import vn.noteri.core.data.today.firstDate
import vn.noteri.core.data.today.lastDate
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.calendar.drag.DAY_MIN
import vn.noteri.feature.calendar.drag.DragItem
import vn.noteri.feature.calendar.drag.Refusal
import vn.noteri.feature.calendar.drag.refusal
import vn.noteri.feature.library.ActionRow
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.today.DateDialog
import vn.noteri.feature.today.Pill
import vn.noteri.feature.today.TextAction
import vn.noteri.feature.today.TimeDialog
import vn.noteri.feature.today.TodayField
import vn.noteri.feature.today.formatMinutes
import vn.noteri.feature.today.longVi
import java.time.LocalDate
import java.time.ZoneId

private const val OPAQUE_ARGB = 0xFF000000.toInt()
private const val DEFAULT_TIME = 9 * 60

fun Refusal.text(): Int = when (this) { Refusal.RECURRING -> R.string.cal_refuse_recurring; Refusal.READ_ONLY -> R.string.cal_refuse_read_only }

/** "Thứ Năm, 3 tháng 12, 07:30 – 09:00", or a day range for all-day events. */
fun eventWhen(e: AgendaItem, zone: ZoneId): String {
    val first = e.firstDate(zone)
    if (e.allDay) return e.lastDate(zone).let { if (it == first) first.longVi() else "${first.longVi()} – ${it.longVi()}" }
    val start = DragItem.OfEvent(e, first, zone).start ?: 0
    val end = ((start + (e.end - e.begin) / MS_PER_MIN) % DAY_MIN).toInt()
    return "${first.longVi()}, ${formatMinutes(start)} – ${formatMinutes(end)}"
}
private const val MS_PER_MIN = 60_000L

/** Tap on an event, in any view: what, when, which calendar, then Sửa, Xoá and "Mở trong Lịch". */
@Composable
fun EventSheet(e: AgendaItem, ctx: CalCtx, vm: CalendarViewModel, canWrite: Boolean, onEdit: () -> Unit, onOpenExternal: () -> Unit, onClose: () -> Unit) {
    val c = NoteriTheme.colors
    val why = DragItem.OfEvent(e, e.firstDate(ctx.zone), ctx.zone).refusal(canWrite)
    NoteriSheet(onClose) {
        Column {
            Text(e.title.ifBlank { "—" }, style = NoteriTheme.type.title, color = c.ink, maxLines = 4, overflow = TextOverflow.Ellipsis)
            Text(eventWhen(e, ctx.zone), style = NoteriTheme.type.body, color = c.ink, modifier = Modifier.padding(top = Space.s))
            e.location?.let { Text(it, style = NoteriTheme.type.body, color = c.ink2, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.xs)) }
            if (e.calendar.isNotBlank()) Row(Modifier.fillMaxWidth().padding(top = Space.s), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(Sizes.agendaDot).background(Color(e.color or OPAQUE_ARGB), CircleShape))
                Text(e.calendar, style = NoteriTheme.type.label, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = Space.s))
            }
            if (why != null) Text(stringResource(why.text()), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.m))
            Box(Modifier.padding(top = Space.m))
            if (why == null) ActionRow(NoteriIcons.Edit, stringResource(R.string.cal_edit), onEdit)
            ActionRow(NoteriIcons.Calendar, stringResource(R.string.cal_open_in_calendar), onOpenExternal)
            if (why == null) ActionRow(NoteriIcons.Trash, stringResource(R.string.cal_delete), { vm.deleteEvent(e); onClose() }, danger = true)
        }
    }
}

/** Tap on a to-do, in any view: the same sheet as an event, with done instead of a calendar. "Sửa" turns it into a form. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodoSheet(t: Todo, vm: CalendarViewModel, onClose: () -> Unit) {
    val c = NoteriTheme.colors
    val date = t.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(t.text) }
    var day by remember { mutableStateOf(date) }
    var time by remember { mutableStateOf(t.time) }
    var pickDay by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    NoteriSheet(onClose, if (editing) stringResource(R.string.cal_edit_todo) else null) {
        if (!editing) Column {
            Text(t.text, style = NoteriTheme.type.title, color = c.ink, maxLines = 6, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(date?.longVi() ?: stringResource(R.string.cal_no_date), t.time?.let(::formatMinutes)).joinToString(", "),
                style = NoteriTheme.type.body, color = c.ink, modifier = Modifier.padding(top = Space.s, bottom = Space.m),
            )
            ActionRow(NoteriIcons.Check, stringResource(if (t.done) R.string.cal_mark_open else R.string.cal_mark_done), { vm.setDone(t.id, !t.done); onClose() })
            ActionRow(NoteriIcons.Edit, stringResource(R.string.cal_edit), { editing = true })
            ActionRow(NoteriIcons.Trash, stringResource(R.string.cal_delete), { vm.deleteTodo(t); onClose() }, danger = true)
        } else Column {
            TodayField(text, { text = it }, stringResource(R.string.today_todo_hint), singleLine = false)
            FlowRow(Modifier.padding(vertical = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Pill(day?.longVi() ?: stringResource(R.string.cal_no_date), false, { pickDay = true })
                Pill(time?.let(::formatMinutes) ?: stringResource(R.string.today_pick_time), time != null, { pickTime = true })
                if (time != null) Pill(stringResource(R.string.today_task_no_time), false, { time = null })
            }
            TextAction(stringResource(R.string.save), {
                if (text.isNotBlank()) {
                    vm.saveTodo(t.copy(text = text.trim(), date = day?.toString(), time = time, reminderMinutes = t.reminderMinutes.takeIf { time != null }))
                    onClose()
                }
            })
        }
    }
    if (pickDay) DateDialog(day ?: LocalDate.now(), { day = it; pickDay = false }, { pickDay = false })
    if (pickTime) TimeDialog(time ?: DEFAULT_TIME, { time = it; pickTime = false }, { pickTime = false })
}
