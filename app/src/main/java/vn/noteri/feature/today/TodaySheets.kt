package vn.noteri.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import vn.noteri.core.data.today.CalendarInfo
import vn.noteri.core.data.today.CardType
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.today.cards.CardRegistry
import java.time.LocalDate

private val REMINDER_OPTIONS = listOf(null to R.string.today_reminder_none, 0 to R.string.today_reminder_0, 10 to R.string.today_reminder_10, 30 to R.string.today_reminder_30, 60 to R.string.today_reminder_60)

/** Long-press on a day: colour, note, and a task with optional time + reminder. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DaySheet(day: LocalDate, vm: TodayViewModel, mark: DayMark?, onClose: () -> Unit) {
    val c = NoteriTheme.colors
    var color by remember(day) { mutableStateOf(mark?.color) }
    var note by remember(day) { mutableStateOf(mark?.note.orEmpty()) }
    var task by remember { mutableStateOf("") }
    var time by remember { mutableStateOf<Int?>(null) }
    var reminder by remember { mutableStateOf<Int?>(null) }
    var pickTime by remember { mutableStateOf(false) }
    NoteriSheet({ vm.setMark(day, color, note); onClose() }, day.longVi()) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.today_day_color), style = NoteriTheme.type.label, color = c.ink2)
            FlowRow(Modifier.padding(vertical = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Pill(stringResource(R.string.today_day_color_none), color == null, { color = null })
                DayColors.all.forEachIndexed { i, col ->
                    Box(
                        Modifier.size(Sizes.touchMin).background(col, CircleShape).then(if (color == i) Modifier.border(Sizes.ringBold, c.accent, CircleShape) else Modifier)
                            .clickable { color = i }.semantics { contentDescription = "#${i + 1}" },
                    )
                }
            }
            Text(stringResource(R.string.today_day_note), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.s))
            TodayField(note, { note = it }, stringResource(R.string.today_day_note_hint), Modifier.padding(vertical = Space.s), singleLine = false)
            Text(stringResource(R.string.today_day_tasks), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.s))
            TodayField(task, { task = it }, stringResource(R.string.today_todo_hint), Modifier.padding(vertical = Space.s))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Pill(time?.let(::formatMinutes) ?: stringResource(R.string.today_task_no_time), time != null, { pickTime = true })
                if (time != null) REMINDER_OPTIONS.forEach { (m, res) -> Pill(stringResource(res), reminder == m, { reminder = m }) }
            }
            TextAction(stringResource(R.string.today_todo_add), {
                if (task.isNotBlank()) { vm.addTodo(task, day, time, reminder); task = ""; time = null; reminder = null }
            })
            TextAction(stringResource(R.string.save), { vm.setMark(day, color, note); onClose() })
        }
    }
    val defaultReminder by vm.defaultReminder.collectAsState()
    if (pickTime) TimeDialog(time ?: DEFAULT_TIME, { if (time == null) reminder = defaultReminder; time = it; pickTime = false }, { pickTime = false })
}

private const val DEFAULT_TIME = 9 * 60

/** "+" on the agenda card: title, time (or all day), duration, writable calendar. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AddEventSheet(day: LocalDate, vm: TodayViewModel, onClose: () -> Unit) {
    val c = NoteriTheme.colors
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf<Int?>(DEFAULT_TIME) }
    var duration by remember { mutableStateOf(60) }
    var calendars by remember { mutableStateOf<List<CalendarInfo>?>(null) }
    var calId by remember { mutableStateOf<Long?>(null) }
    var pickTime by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { calendars = vm.calendars().also { if (calId == null) calId = it.firstOrNull()?.id } }
    NoteriSheet(onClose, stringResource(R.string.today_add_event)) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            TodayField(title, { title = it }, stringResource(R.string.today_event_title_hint))
            FlowRow(Modifier.padding(top = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Pill(stringResource(R.string.today_all_day), time == null, { time = if (time == null) DEFAULT_TIME else null })
                if (time != null) Pill(formatMinutes(time!!), true, { pickTime = true })
            }
            if (time != null) {
                Text(stringResource(R.string.today_event_duration), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.m))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    listOf(30 to R.string.today_duration_30, 60 to R.string.today_duration_60, 120 to R.string.today_duration_120)
                        .forEach { (m, r) -> Pill(stringResource(r), duration == m, { duration = m }) }
                }
            }
            Text(stringResource(R.string.today_event_calendar), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.m))
            val list = calendars
            if (list != null && list.isEmpty()) Text(stringResource(R.string.today_event_no_calendar), style = NoteriTheme.type.body, color = c.ink2)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                list.orEmpty().forEach { Pill(it.name, calId == it.id, { calId = it.id }) }
            }
            TextAction(stringResource(R.string.save), {
                val id = calId
                if (id != null && title.isNotBlank()) { vm.addEvent(id, title.trim(), day, time, duration); onClose() }
            })
        }
    }
    if (pickTime) TimeDialog(time ?: DEFAULT_TIME, { time = it; pickTime = false }, { pickTime = false })
}

@Composable
fun AddCardSheet(types: List<CardType>, onPick: (CardType) -> Unit, onClose: () -> Unit) {
    NoteriSheet(onClose, stringResource(R.string.today_add_card)) {
        Column {
            types.forEach { t ->
                Text(
                    stringResource(CardRegistry.getValue(t).titleRes), style = NoteriTheme.type.body, color = NoteriTheme.colors.ink,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(t) }.padding(vertical = Space.m).semantics { },
                )
            }
        }
    }
}
