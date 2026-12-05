package vn.noteri.feature.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.data.today.CalendarInfo
import vn.noteri.core.data.today.label
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.today.Pill
import vn.noteri.feature.today.TextAction
import vn.noteri.feature.today.TimeDialog
import vn.noteri.feature.today.TodayField
import vn.noteri.feature.today.formatMinutes
import java.time.LocalDate

private const val DEFAULT_TIME = 9 * 60
private const val DEFAULT_DURATION = 60

/** "Thêm sự kiện": title, time (or all day), duration and the Google calendar it is written to (remembered). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEventSheet(day: LocalDate, vm: CalendarViewModel, onClose: () -> Unit) {
    val c = NoteriTheme.colors
    var title by remember { mutableStateOf("") }
    var time by remember { mutableStateOf<Int?>(DEFAULT_TIME) }
    var duration by remember { mutableStateOf(DEFAULT_DURATION) }
    var calendars by remember { mutableStateOf<List<CalendarInfo>?>(null) }
    var calId by remember { mutableStateOf<Long?>(null) }
    var pickTime by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { calendars = vm.calendars().also { l -> calId = l.firstOrNull { it.id == vm.targetCalendar() }?.id ?: l.firstOrNull { it.primary }?.id ?: l.firstOrNull()?.id } }
    NoteriSheet(onClose, stringResource(R.string.today_add_event)) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            TodayField(title, { title = it }, stringResource(R.string.today_event_title_hint))
            FlowRow(Modifier.padding(top = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Pill(stringResource(R.string.today_all_day), time == null, { time = if (time == null) DEFAULT_TIME else null })
                time?.let { Pill(formatMinutes(it), true, { pickTime = true }) }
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
                list.orEmpty().forEach { Pill(list.orEmpty().label(it), calId == it.id, { calId = it.id }) }
            }
            TextAction(stringResource(R.string.save), {
                val id = calId
                if (id != null && title.isNotBlank()) { vm.addEvent(id, title.trim(), day, time, duration); onClose() }
            })
        }
    }
    if (pickTime) TimeDialog(time ?: DEFAULT_TIME, { time = it; pickTime = false }, { pickTime = false })
}
