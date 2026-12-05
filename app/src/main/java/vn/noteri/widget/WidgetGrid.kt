package vn.noteri.widget

import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.monthGrid
import vn.noteri.core.data.today.weekOf
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** One day tile of the month/week widgets. [color] indexes DayColors (null = none). */
data class DayCell(val date: LocalDate, val inMonth: Boolean, val isToday: Boolean, val color: Int?, val labels: List<String>, val heat: Heat = Heat.NONE, val flag: Boolean = false)

/** Short labels (events first, then open to-dos) per day, already ordered. */
typealias DayLabels = Map<LocalDate, List<String>>

object WidgetGrid {
    /** Weeks (rows of 7, Monday-first) for [month], each day carrying its mark colour and at most [maxLabels] labels. */
    fun month(month: YearMonth, today: LocalDate, marks: Map<String, DayMark>, labels: DayLabels, maxLabels: Int = 2, monday: Boolean = true, attention: Boolean = true): List<List<DayCell>> =
        monthGrid(month, monday).chunked(7).map { week -> week.map { cell(it, month, today, marks, labels, maxLabels, attention) } }

    fun week(day: LocalDate, today: LocalDate, marks: Map<String, DayMark>, labels: DayLabels, monday: Boolean = true, attention: Boolean = true, maxLabels: Int = 1): List<DayCell> =
        weekOf(day, monday).map { cell(it, YearMonth.from(day), today, marks, labels, maxLabels, attention) }

    private fun cell(d: LocalDate, month: YearMonth, today: LocalDate, marks: Map<String, DayMark>, labels: DayLabels, maxLabels: Int, attention: Boolean) =
        DayCell(d, YearMonth.from(d) == month, d == today, marks[d.toString()]?.color, labels[d].orEmpty().take(maxLabels),
            if (attention) WidgetAttention.heatOf(marks[d.toString()], d, today) else Heat.NONE,
            attention && WidgetAttention.flagged(marks[d.toString()], d, today))

    /** The month shown after [offset] ‹ › presses from [now]. */
    fun shown(now: LocalDate, offset: Int): YearMonth = YearMonth.from(now).plusMonths(offset.toLong())
}

/** Pixel size of a page bitmap that fits a [boxW]×[boxH] px widget area, never above [maxPixels] in total. */
object WidgetBitmapSize {
    data class Size(val w: Int, val h: Int)

    fun fit(boxW: Int, boxH: Int, aspect: Float, maxPixels: Long): Size {
        if (boxW <= 0 || boxH <= 0 || aspect <= 0f) return Size(1, 1)
        var w = min(boxW.toFloat(), boxH * aspect)
        var h = w / aspect
        val area = w.toDouble() * h
        if (area > maxPixels) {
            val k = Math.sqrt(maxPixels / area).toFloat()
            w *= k; h *= k
        }
        return Size(max(1, w.roundToInt()), max(1, h.roundToInt()))
    }

    /** Whole-screen budget for all bitmaps in one RemoteViews update: 1.5× the screen area, shared by [count] widgets. */
    fun budget(screenW: Int, screenH: Int, count: Int = 1): Long = (screenW.toLong() * screenH * 3 / 2) / max(1, count)
}
