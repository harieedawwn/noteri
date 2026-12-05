package vn.noteri.widget

import vn.noteri.AppContainer
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.Todo
import vn.noteri.core.data.today.agendaOrder
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

/** Everything the calendar-type widgets draw, loaded off the main thread. */
data class CalendarSnapshot(val marks: Map<String, DayMark>, val labels: DayLabels)

/** One line of the Hôm nay widget. [overdue] = the to-do's day ("d/M") when it is past due. */
data class AgendaLine(val todoId: Long?, val text: String, val time: String?, val done: Boolean, val color: Int?, val overdue: String? = null)

/** Today's lines split the way the widget draws them: events, to-dos due today or undated, and open to-dos of earlier days. */
data class AgendaSections(val events: List<AgendaLine>, val todos: List<AgendaLine>, val overdue: List<AgendaLine>) {
    val isEmpty get() = events.isEmpty() && todos.isEmpty() && overdue.isEmpty()
}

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

    /** [agenda] grouped into sections, plus open to-dos dated before [today] (oldest first). Pure, so it is unit-tested. */
    fun sections(events: List<AgendaItem>, todos: List<Todo>, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): AgendaSections {
        val lines = agenda(events, todos, today, zone)
        val late = todos.filter { !it.done }.mapNotNull { t -> runCatching { LocalDate.parse(t.date) }.getOrNull()?.takeIf { it < today }?.let { t to it } }
            .sortedBy { it.second }.map { (t, d) -> AgendaLine(t.id, t.text, null, false, null, "${d.dayOfMonth}/${d.monthValue}") }
        return AgendaSections(lines.filter { it.todoId == null }, lines.filter { it.todoId != null }, late)
    }

    suspend fun agendaSections(c: AppContainer, today: LocalDate = LocalDate.now()): AgendaSections {
        val events = if (c.calendar.canRead()) runCatching { c.calendar.eventsOn(today) }.getOrDefault(emptyList()) else emptyList()
        return sections(events, c.db.todos().all(), today)
    }

    /** Marks and labels of [days] from one range query each (the old code asked the calendar once per day). */
    suspend fun calendar(c: AppContainer, days: List<LocalDate>, zone: ZoneId = ZoneId.systemDefault()): CalendarSnapshot {
        val marks = if (days.isEmpty()) emptyMap() else runCatching { c.db.dayMarks().observeRange(days.min().toString(), days.max().toString()).first().associateBy { it.date } }.getOrDefault(emptyMap())
        val events = if (c.calendar.canRead() && days.isNotEmpty()) runCatching { c.calendar.eventsBetween(days.min(), days.max(), zone) }.getOrDefault(emptyMap()) else emptyMap()
        return CalendarSnapshot(marks, labels(events, c.db.todos().all(), days))
    }

    /** Ticker lines of the month widget: important days of the next [WidgetAttention.SOFT_DAYS] days plus today's timed items. */
    suspend fun ticker(c: AppContainer, today: LocalDate, attention: Boolean): List<TickerItem> {
        val dao = c.db.dayMarks()
        val marks = if (!attention) emptyList() else runCatching {
            (0..WidgetAttention.SOFT_DAYS).mapNotNull { dao.get(today.plusDays(it.toLong()).toString()) }
        }.getOrDefault(emptyList())
        return WidgetAttention.ticker(today, marks, agendaToday(c, today), attention)
    }

    suspend fun agendaToday(c: AppContainer, today: LocalDate = LocalDate.now()): List<AgendaLine> {
        val events = if (c.calendar.canRead()) runCatching { c.calendar.eventsOn(today) }.getOrDefault(emptyList()) else emptyList()
        return agenda(events, c.db.todos().all(), today)
    }
}
