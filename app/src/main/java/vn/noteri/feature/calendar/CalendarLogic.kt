package vn.noteri.feature.calendar

import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.data.today.Todo
import vn.noteri.core.data.today.firstDate
import vn.noteri.core.data.today.lastDate
import vn.noteri.core.data.today.monthGrid
import vn.noteri.core.data.today.weekOf
import vn.noteri.feature.today.VI
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields

enum class CalMode { DAY, WEEK, MONTH }

enum class ChipKind { EVENT, TASK, NOTE }

/** One line in a month cell / compact agenda. [argb] is the calendar colour for events (null = theme ink). */
data class DayChip(val kind: ChipKind, val text: String, val argb: Int?, val done: Boolean, val time: Int?)

/** Chips of one day in reading order: events (all-day first, then by start), open tasks, done tasks, the day note. */
fun dayChips(events: List<AgendaItem>, tasks: List<Todo>, mark: DayMark?, zone: ZoneId): List<DayChip> {
    val out = ArrayList<DayChip>()
    events.forEach { e ->
        val t = if (e.allDay) null else Instant.ofEpochMilli(e.begin).atZone(zone).let { it.hour * 60 + it.minute }
        out += DayChip(ChipKind.EVENT, e.title.ifBlank { "—" }, e.color, false, t)
    }
    tasks.sortedWith(compareBy<Todo> { it.done }.thenBy { it.time ?: Int.MAX_VALUE }.thenBy { it.sort })
        .forEach { out += DayChip(ChipKind.TASK, it.text.lineSequence().first(), null, it.done, it.time) }
    mark?.note?.let { out += DayChip(ChipKind.NOTE, it.lineSequence().first(), null, false, null) }
    return out
}

/** Days from [today] until [date] (0 = today); null when it is already past. */
fun countdownDays(today: LocalDate, date: LocalDate): Int? =
    java.time.temporal.ChronoUnit.DAYS.between(today, date).toInt().takeIf { it >= 0 }

/** The nearest upcoming important day (today included) from [marks], or null. */
fun nextImportant(marks: Collection<DayMark>, today: LocalDate): Pair<LocalDate, DayMark>? =
    marks.filter { it.important }.mapNotNull { m -> runCatching { LocalDate.parse(m.date) }.getOrNull()?.takeIf { it >= today }?.let { it to m } }
        .minByOrNull { it.first }

/** ISO-style week number (weeks start Monday or Sunday, the first week has ≥ 4 days). */
fun weekNumber(day: LocalDate, monday: Boolean): Int =
    day.get(WeekFields.of(if (monday) DayOfWeek.MONDAY else DayOfWeek.SUNDAY, 4).weekOfWeekBasedYear())

/** First and last day shown for [mode] around [anchor] (month = whole grid including spill-over days). */
fun visibleRange(mode: CalMode, anchor: LocalDate, monday: Boolean): Pair<LocalDate, LocalDate> = when (mode) {
    CalMode.DAY -> weekOf(anchor, monday).let { it.first() to it.last() }
    CalMode.WEEK -> weekOf(anchor, monday).let { it.first() to it.last() }
    CalMode.MONTH -> monthGrid(YearMonth.from(anchor), monday).let { it.first() to it.last() }
}

/** Moves [anchor] one period: a day, a week or a month (day-of-month clamped). */
fun shiftPeriod(mode: CalMode, anchor: LocalDate, delta: Int): LocalDate = when (mode) {
    CalMode.DAY -> anchor.plusDays(delta.toLong())
    CalMode.WEEK -> anchor.plusWeeks(delta.toLong())
    CalMode.MONTH -> anchor.plusMonths(delta.toLong())
}

/** Pinch out zooms in on a day (Tháng → Tuần → Ngày), pinch in goes back; clamps at the ends. */
fun pinchTarget(mode: CalMode, zoomIn: Boolean): CalMode = when {
    zoomIn && mode == CalMode.MONTH -> CalMode.WEEK
    zoomIn && mode == CalMode.WEEK -> CalMode.DAY
    !zoomIn && mode == CalMode.DAY -> CalMode.WEEK
    !zoomIn && mode == CalMode.WEEK -> CalMode.MONTH
    else -> mode
}

private val LONG_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d 'tháng' M", VI)

/** Big header title: "Tháng 12", "Tuần 49" or "Thứ Tư, 2 tháng 12". */
fun periodTitle(mode: CalMode, anchor: LocalDate, monday: Boolean): String = when (mode) {
    CalMode.MONTH -> "Tháng ${anchor.monthValue}"
    CalMode.WEEK -> "Tuần ${weekNumber(anchor, monday)}"
    CalMode.DAY -> anchor.format(LONG_DAY).replaceFirstChar { it.uppercase(VI) }
}

/** Slots of the weekly timetable that fall on [day]. */
fun slotsOn(slots: List<TimetableSlot>, day: LocalDate): List<TimetableSlot> = slots.filter { it.weekday == day.dayOfWeek.value }.sortedBy { it.start }

/** A block on a day timeline: minutes since midnight of [day], clipped to the day. */
data class Block(val key: String, val start: Int, val end: Int)

/** Start/end minutes of [e] on [day] (clipped), at least [MIN_BLOCK_MIN] long. Null for all-day events. */
fun minutesOn(e: AgendaItem, day: LocalDate, zone: ZoneId): Pair<Int, Int>? {
    if (e.allDay) return null
    val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
    val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val s = ((maxOf(e.begin, dayStart) - dayStart) / MS_PER_MIN).toInt()
    val en = ((minOf(e.end, dayEnd) - dayStart) / MS_PER_MIN).toInt()
    if (e.lastDate(zone) < day || e.firstDate(zone) > day) return null
    return s to maxOf(en, s + MIN_BLOCK_MIN)
}

const val MIN_BLOCK_MIN = 30
private const val MS_PER_MIN = 60_000L

/** Side-by-side columns for overlapping blocks: returns key → (column, columnCount of its overlap group). */
fun layoutColumns(blocks: List<Block>): Map<String, Pair<Int, Int>> {
    val out = HashMap<String, Pair<Int, Int>>()
    val sorted = blocks.sortedWith(compareBy({ it.start }, { it.end }))
    var group = ArrayList<Block>()
    var groupEnd = -1
    fun flush() {
        if (group.isEmpty()) return
        val colEnds = ArrayList<Int>()
        val cols = HashMap<String, Int>()
        for (b in group) {
            val c = colEnds.indexOfFirst { it <= b.start }.let { if (it < 0) colEnds.size.also { colEnds += b.end } else it.also { i -> colEnds[i] = b.end } }
            cols[b.key] = c
        }
        group.forEach { out[it.key] = cols.getValue(it.key) to colEnds.size }
        group = ArrayList()
    }
    for (b in sorted) {
        if (group.isNotEmpty() && b.start >= groupEnd) { flush(); groupEnd = -1 }
        group += b
        groupEnd = maxOf(groupEnd, b.end)
    }
    flush()
    return out
}
