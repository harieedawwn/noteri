package vn.noteri.core.data.today

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** One calendar event instance as shown in the agenda card. */
data class AgendaItem(
    val eventId: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val location: String?,
    val color: Int,
    val recurring: Boolean,
    /** False for subscribed calendars and invitations the user may not change. */
    val writable: Boolean = false,
    val calendar: String = "",
)

/** A raw CalendarContract.Instances row (only the columns we read). */
data class InstanceRow(
    val eventId: Long, val title: String?, val begin: Long, val end: Long, val allDay: Boolean,
    val location: String?, val color: Int, val rrule: String?,
    val writable: Boolean = false, val calendar: String = "",
)

fun InstanceRow.toItem() = AgendaItem(eventId, title.orEmpty(), begin, end, allDay, location?.takeIf { it.isNotBlank() }, color, !rrule.isNullOrBlank(), writable, calendar)

/** First/last (inclusive) local date of an item. All-day events are stored as UTC midnights with an exclusive end. */
fun AgendaItem.firstDate(zone: ZoneId): LocalDate =
    if (allDay) Instant.ofEpochMilli(begin).atZone(ZoneOffset.UTC).toLocalDate() else Instant.ofEpochMilli(begin).atZone(zone).toLocalDate()

fun AgendaItem.lastDate(zone: ZoneId): LocalDate {
    if (allDay) return Instant.ofEpochMilli(end).atZone(ZoneOffset.UTC).toLocalDate().minusDays(1).let { if (it < firstDate(zone)) firstDate(zone) else it }
    // A timed event ending exactly at midnight does not spill into the next day.
    val e = Instant.ofEpochMilli(maxOf(end - 1, begin)).atZone(zone).toLocalDate()
    return e
}

fun AgendaItem.occursOn(day: LocalDate, zone: ZoneId): Boolean = day >= firstDate(zone) && day <= lastDate(zone)

/** Start of [day] in [zone], minus/plus one day of slack so the provider returns all-day instances stored in UTC. */
fun queryWindow(day: LocalDate, zone: ZoneId): Pair<Long, Long> =
    day.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() to day.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()

/** Agenda order: all-day first, then by start time, then title. */
fun List<AgendaItem>.agendaOrder(): List<AgendaItem> = sortedWith(compareByDescending<AgendaItem> { it.allDay }.thenBy { it.begin }.thenBy { it.title })

/** Month grid for [month], Monday-first: leading/trailing days from adjacent months fill whole weeks. */
/** Days before [day] back to the first day of its week (Monday, or Sunday when [monday] is false). */
fun weekOffset(day: LocalDate, monday: Boolean = true): Long =
    if (monday) (day.dayOfWeek.value - 1).toLong() else (day.dayOfWeek.value % 7).toLong()

fun monthGrid(month: java.time.YearMonth, monday: Boolean = true): List<LocalDate> {
    val first = month.atDay(1)
    val lead = weekOffset(first, monday)
    val start = first.minusDays(lead)
    val weeks = Math.ceil((lead + month.lengthOfMonth()) / 7.0).toInt()
    return List(weeks * 7) { start.plusDays(it.toLong()) }
}

fun weekOf(day: LocalDate, monday: Boolean = true): List<LocalDate> {
    val start = day.minusDays(weekOffset(day, monday))
    return List(7) { start.plusDays(it.toLong()) }
}

/** Same as [queryWindow] for a whole range of days. */
fun queryRangeWindow(from: LocalDate, to: LocalDate, zone: ZoneId): Pair<Long, Long> =
    from.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() to to.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()

/** Items per day for [from]..[to] (inclusive); an item spanning several days appears on each. Each day in agenda order. */
fun groupByDay(items: List<AgendaItem>, from: LocalDate, to: LocalDate, zone: ZoneId): Map<LocalDate, List<AgendaItem>> {
    val out = HashMap<LocalDate, MutableList<AgendaItem>>()
    for (it in items.distinctBy { i -> i.eventId to i.begin }) {
        var d = maxOf(it.firstDate(zone), from)
        val last = minOf(it.lastDate(zone), to)
        while (d <= last) { out.getOrPut(d) { ArrayList() } += it; d = d.plusDays(1) }
    }
    return out.mapValues { (_, v) -> v.agendaOrder() }
}
