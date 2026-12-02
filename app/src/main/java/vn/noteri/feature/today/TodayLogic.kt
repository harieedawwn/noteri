package vn.noteri.feature.today

import vn.noteri.core.data.today.Todo
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val VI: Locale = Locale.forLanguageTag("vi-VN")

/** To-dos listed for [day]: that day's, undated ones, and (for today) unfinished earlier ones. Open first. */
fun todosFor(all: List<Todo>, day: LocalDate, today: LocalDate): List<Todo> =
    all.filter { t ->
        val d = t.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        d == null || d == day || (day == today && d < today && !t.done)
    }.sortedWith(compareBy<Todo> { it.done }.thenBy { it.time ?: Int.MAX_VALUE }.thenBy { it.sort })

fun formatMinutes(m: Int) = "%02d:%02d".format(m / 60, m % 60)

private val DATE_LONG: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d 'tháng' M", VI)
private val DATE_SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("d/M/yyyy", VI)
fun LocalDate.longVi(): String = format(DATE_LONG).replaceFirstChar { it.uppercase(VI) }
fun LocalDate.shortVi(): String = format(DATE_SHORT)

/** Weekday header letters, Monday first (T2 … CN). */
val WEEKDAYS = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

/** Column headers for a week that starts on Monday or Sunday. */
fun weekdayLabels(monday: Boolean): List<String> = if (monday) WEEKDAYS else listOf(WEEKDAYS.last()) + WEEKDAYS.dropLast(1)
