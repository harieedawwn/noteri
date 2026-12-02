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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.today.Pill
import vn.noteri.feature.today.TextAction
import vn.noteri.feature.today.TimeDialog
import vn.noteri.feature.today.TodayField
import vn.noteri.feature.today.formatMinutes
import vn.noteri.feature.today.weekdayLabels

private const val FIRST_START = 7 * 60
private const val DEFAULT_LESSON = 90
private const val MINUTES_PER_DAY = 24 * 60

/** Slot as edited in the form: [id] 0 = new. The end is kept after the start (never before). */
fun TimetableSlot.normalized(): TimetableSlot = if (end > start) this else copy(end = minOf(start + DEFAULT_LESSON, MINUTES_PER_DAY - 1))

/** Thời khoá biểu: pick a weekday, see its lessons, add or edit one (subject, room, time, colour). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimetableEditor(vm: CalendarViewModel, onClose: () -> Unit) {
    val c = NoteriTheme.colors
    val slots by vm.timetable.collectAsState()
    val monday by vm.monday.collectAsState()
    val labels = weekdayLabels(monday)
    // weekday 1 = Monday; labels follow the user's week start, so map label index → weekday number.
    val order = if (monday) (1..7).toList() else listOf(7) + (1..6).toList()
    var weekday by remember { mutableIntStateOf(java.time.LocalDate.now().dayOfWeek.value) }
    var editing by remember { mutableStateOf<TimetableSlot?>(null) }
    NoteriSheet(onClose, stringResource(R.string.cal_tt_title)) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.cal_tt_hint), style = NoteriTheme.type.caption, color = c.ink2, modifier = Modifier.padding(bottom = Space.s))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                order.forEachIndexed { i, w -> Pill(labels[i], weekday == w, { weekday = w; editing = null }) }
            }
            val day = slots.filter { it.weekday == weekday }
            if (day.isEmpty() && editing == null) Text(stringResource(R.string.cal_tt_empty), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(vertical = Space.m))
            day.forEach { s -> SlotRow(s) { editing = s } }
            val e = editing
            if (e != null) SlotForm(e, vm, { editing = null }) else TextAction(
                stringResource(R.string.cal_tt_add),
                { editing = TimetableSlot(weekday = weekday, start = day.maxOfOrNull { it.end } ?: FIRST_START, end = (day.maxOfOrNull { it.end } ?: FIRST_START) + DEFAULT_LESSON, subject = "", room = null, colorIndex = day.size % DayColors.all.size) },
            )
        }
    }
}

@Composable
private fun SlotRow(s: TimetableSlot, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Row(Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clickable(onClick = onClick).padding(vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(CalendarDims.eventBarWidth).height(Sizes.touchMin).background(DayColors.all.getOrElse(s.colorIndex) { c.ink2 }, RoundedCornerShape(CalendarDims.chipRadius)))
        Text(formatMinutes(s.start) + "–" + formatMinutes(s.end), style = NoteriTheme.type.label, color = c.ink2, maxLines = 1, modifier = Modifier.width(Sizes.agendaTime + Space.l).padding(start = Space.m))
        Column(Modifier.weight(1f)) {
            Text(s.subject.ifBlank { "—" }, style = NoteriTheme.type.body, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            s.room?.let { Text(it, style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotForm(initial: TimetableSlot, vm: CalendarViewModel, onDone: () -> Unit) {
    val c = NoteriTheme.colors
    var subject by remember(initial) { mutableStateOf(initial.subject) }
    var room by remember(initial) { mutableStateOf(initial.room.orEmpty()) }
    var start by remember(initial) { mutableIntStateOf(initial.start) }
    var end by remember(initial) { mutableIntStateOf(initial.end) }
    var color by remember(initial) { mutableIntStateOf(initial.colorIndex) }
    var pick by remember { mutableIntStateOf(0) }
    Column(Modifier.padding(top = Space.s)) {
        TodayField(subject, { subject = it }, stringResource(R.string.cal_tt_subject))
        TodayField(room, { room = it }, stringResource(R.string.cal_tt_room), Modifier.padding(top = Space.s))
        FlowRow(Modifier.padding(top = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Pill(stringResource(R.string.cal_tt_start) + " " + formatMinutes(start), true, { pick = 1 })
            Pill(stringResource(R.string.cal_tt_end) + " " + formatMinutes(end), true, { pick = 2 })
        }
        Text(stringResource(R.string.cal_tt_color), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.s))
        FlowRow(Modifier.padding(vertical = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            DayColors.all.forEachIndexed { i, col ->
                Box(
                    Modifier.size(Sizes.touchMin).background(col, CircleShape).then(if (color == i) Modifier.border(Sizes.ringBold, c.accent, CircleShape) else Modifier)
                        .clickable { color = i }.semantics { contentDescription = "#${i + 1}" },
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextAction(stringResource(R.string.cal_tt_save), {
                if (subject.isNotBlank()) vm.saveSlot(initial.copy(subject = subject.trim(), room = room.trim().ifEmpty { null }, start = start, end = end, colorIndex = color).normalized())
                onDone()
            })
            if (initial.id != 0L) TextAction(stringResource(R.string.cal_tt_delete), { vm.deleteSlot(initial.id); onDone() }, danger = true)
            TextAction(stringResource(R.string.cancel), onDone)
        }
    }
    if (pick != 0) TimeDialog(if (pick == 1) start else end, { m -> if (pick == 1) start = m else end = m; pick = 0 }, { pick = 0 })
}
