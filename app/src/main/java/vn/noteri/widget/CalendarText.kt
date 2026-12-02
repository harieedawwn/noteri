package vn.noteri.widget

import java.time.DayOfWeek
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** vi-VN labels shared by the calendar widgets and their preview. */
object CalendarText {
    private val vi = Locale.forLanguageTag("vi-VN")

    fun monthTitle(m: YearMonth) = "Tháng ${m.monthValue}, ${m.year}"

    /** T2 … T7, CN (Monday first). */
    fun weekdayShort(monday: Boolean = true): List<String> =
        (if (monday) DayOfWeek.entries else listOf(DayOfWeek.SUNDAY) + DayOfWeek.entries.dropLast(1)).map { weekday(it) }

    fun weekday(d: DayOfWeek) = if (d == DayOfWeek.SUNDAY) "CN" else "T${d.value + 1}"

    fun weekdayLong(d: DayOfWeek): String = d.getDisplayName(TextStyle.FULL, vi)
}
