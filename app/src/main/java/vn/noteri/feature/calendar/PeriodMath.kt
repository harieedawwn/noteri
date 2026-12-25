package vn.noteri.feature.calendar

import vn.noteri.core.data.today.weekOffset
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The calendar pages run from [FIRST] for [YEARS] years; page 0 is the period holding [FIRST]. */
private val FIRST: LocalDate = LocalDate.of(1900, 1, 1)
private const val YEARS = 300L
private const val MONTHS_IN_YEAR = 12

private fun weekStart(d: LocalDate, monday: Boolean) = d.minusDays(weekOffset(d, monday))

/** Pager page of the period that holds [date]. */
fun pageOf(mode: CalMode, date: LocalDate, monday: Boolean): Int {
    val p = when (mode) {
        CalMode.DAY -> ChronoUnit.DAYS.between(FIRST, date).toInt()
        CalMode.WEEK -> (ChronoUnit.DAYS.between(weekStart(FIRST, monday), weekStart(date, monday)) / DAYS_IN_WEEK).toInt()
        CalMode.MONTH -> (date.year - FIRST.year) * MONTHS_IN_YEAR + date.monthValue - 1
    }
    return p.coerceIn(0, pageCount(mode, monday) - 1)
}

/** First day of the period on [page]. */
fun periodStart(mode: CalMode, page: Int, monday: Boolean): LocalDate = when (mode) {
    CalMode.DAY -> FIRST.plusDays(page.toLong())
    CalMode.WEEK -> weekStart(FIRST, monday).plusWeeks(page.toLong())
    CalMode.MONTH -> FIRST.plusMonths(page.toLong())
}

fun pageCount(mode: CalMode, monday: Boolean): Int {
    val last = FIRST.plusYears(YEARS).minusDays(1)
    return 1 + when (mode) {
        CalMode.DAY -> ChronoUnit.DAYS.between(FIRST, last).toInt()
        CalMode.WEEK -> (ChronoUnit.DAYS.between(weekStart(FIRST, monday), weekStart(last, monday)) / DAYS_IN_WEEK).toInt()
        CalMode.MONTH -> (YEARS * MONTHS_IN_YEAR).toInt() - 1
    }
}

/** The day selected after swiping to [page]: same weekday (week) or same day of the month (clamped) as [selected]. */
fun dayOnPage(mode: CalMode, page: Int, selected: LocalDate, monday: Boolean): LocalDate {
    val start = periodStart(mode, page, monday)
    return when (mode) {
        CalMode.DAY -> start
        CalMode.WEEK -> start.plusDays(weekOffset(selected, monday))
        CalMode.MONTH -> start.withDayOfMonth(minOf(selected.dayOfMonth, start.lengthOfMonth()))
    }
}

/** Whether [today] is on the page that shows [anchor] (then "Hôm nay" has nothing to do). */
fun inCurrentPeriod(mode: CalMode, anchor: LocalDate, today: LocalDate, monday: Boolean): Boolean =
    pageOf(mode, anchor, monday) == pageOf(mode, today, monday)
