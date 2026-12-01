package vn.noteri.widget

import vn.noteri.AppContainer
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.Todo
import vn.noteri.core.data.today.agendaOrder
import java.time.LocalDate
import java.time.ZoneId

/** Everything the calendar-type widgets draw, loaded off the main thread. */
data class CalendarSnapshot(val marks: Map<String, DayMark>, val labels: DayLabels)

data class AgendaLine(val todoId: Long?, val text: String, val time: String?, val done: Boolean, val color: Int?)

object WidgetData {
    /** Per-day labels: events (all-day first) then open to-dos of that day. Pure, so it is unit-tested. */
    fun labels(events: Map<LocalDate, List<AgendaItem>>, todos: List<Todo>, days: List<LocalDate>): DayLabels {
        val byDay = todos.filter { !it.done && it.date != null }.groupBy { runCatching { LocalDate.parse(it.date) }.getOrNull() }
        return days.associateWith { d ->
            events[d].orEmpty().agendaOrder().map { it.title.ifBlank { "·" } } + byDay[d].orEmpty().sortedBy { it.sort }.map { it.text }
        }.filterValues { it.isNotEmpty() }
    }

    /** Today's lines for the Hôm nay widget: events by time, then to-dos due today or undated (done ones last). */
    fun agenda(events: List<AgendaItem>, todos: List<Todo>, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<AgendaLine> {
        val ev = events.agendaOrder().map {
            val t = if (it.allDay) null else java.time.Instant.ofEpochMilli(it.begin).atZone(zone).toLocalTime().let { lt -> "%d:%02d".format(lt.hour, lt.minute) }
            AgendaLine(null, it.title, t, false, it.color)
        }
        val td = todos.filter { it.date == null || it.date == today.toString() }.sortedWith(compareBy<Todo> { it.done }.thenBy { it.time ?: Int.MAX_VALUE }.thenBy { it.sort })
            .map { AgendaLine(it.id, it.text, it.time?.let { m -> "%d:%02d".format(m / 60, m % 60) }, it.done, null) }
        return ev + td
    }

    suspend fun calendar(c: AppContainer, days: List<LocalDate>, zone: ZoneId = ZoneId.systemDefault()): CalendarSnapshot {
        val marks = c.db.dayMarks().let { dao -> runCatching { days.mapNotNull { dao.get(it.toString()) }.associateBy { it.date } }.getOrDefault(emptyMap()) }
        val events = if (c.calendar.canRead()) days.associateWith { runCatching { c.calendar.eventsOn(it, zone) }.getOrDefault(emptyList()) } else emptyMap()
        return CalendarSnapshot(marks, labels(events, c.db.todos().all(), days))
    }

    suspend fun agendaToday(c: AppContainer, today: LocalDate = LocalDate.now()): List<AgendaLine> {
        val events = if (c.calendar.canRead()) runCatching { c.calendar.eventsOn(today) }.getOrDefault(emptyList()) else emptyList()
        return agenda(events, c.db.todos().all(), today)
    }
}
