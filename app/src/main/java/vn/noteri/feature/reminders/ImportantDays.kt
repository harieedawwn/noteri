package vn.noteri.feature.reminders

import vn.noteri.core.data.today.DayMark
import java.time.LocalDate
import java.time.ZoneId

/** One reminder of an important day: [daysBefore] is 3 or 0. */
data class ImportantAlarm(val date: LocalDate, val daysBefore: Int)

/** Pure planning of important-day reminders: 7:00, three days before and on the day itself. */
object ImportantDays {
    const val HOUR = 7
    val LEADS = listOf(3, 0)

    fun pending(marks: List<DayMark>, now: Long, zone: ZoneId): List<Pair<ImportantAlarm, Long>> =
        marks.filter { it.important }.flatMap { m ->
            val day = runCatching { LocalDate.parse(m.date) }.getOrNull() ?: return@flatMap emptyList()
            LEADS.map { b -> ImportantAlarm(day, b) to day.minusDays(b.toLong()).atTime(HOUR, 0).atZone(zone).toInstant().toEpochMilli() }
        }.filter { it.second > now }.sortedBy { it.second }

    /** Negative so it never collides with the to-do alarms (their request code is the positive to-do id). */
    fun requestCode(a: ImportantAlarm): Int = -(a.date.toEpochDay().toInt() * 2 + if (a.daysBefore == 0) 0 else 1) - 1
}
