package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.widget.AgendaLine
import vn.noteri.widget.Heat
import vn.noteri.widget.TickerItem
import vn.noteri.widget.TimetableLines
import vn.noteri.widget.WidgetAttention
import vn.noteri.widget.WidgetGrid
import java.time.LocalDate
import java.time.YearMonth

class WidgetV2Test {
    private val today = LocalDate.of(2026, 12, 2)

    @Test fun heatRisesAsTheDayApproaches() {
        assertEquals(Heat.NONE, WidgetAttention.heat(-1))
        assertEquals(Heat.FULL, WidgetAttention.heat(0))
        assertEquals(Heat.FULL, WidgetAttention.heat(3))
        assertEquals(Heat.MEDIUM, WidgetAttention.heat(4))
        assertEquals(Heat.MEDIUM, WidgetAttention.heat(7))
        assertEquals(Heat.SOFT, WidgetAttention.heat(8))
        assertEquals(Heat.SOFT, WidgetAttention.heat(14))
        assertEquals(Heat.NONE, WidgetAttention.heat(200))
        assertTrue(Heat.SOFT.alpha < Heat.MEDIUM.alpha && Heat.MEDIUM.alpha < Heat.FULL.alpha)
    }

    @Test fun onlyImportantMarksGetHeat() {
        val d = today.plusDays(2)
        assertEquals(Heat.NONE, WidgetAttention.heatOf(DayMark(d.toString(), 1, null, false), d, today))
        assertEquals(Heat.FULL, WidgetAttention.heatOf(DayMark(d.toString(), null, "Thi", true), d, today))
        assertTrue(WidgetAttention.pulses(Heat.FULL) && !WidgetAttention.pulses(Heat.MEDIUM))
    }

    @Test fun tickerOrdersImportantNearestFirstThenTodaysTimedItems() {
        val marks = listOf(
            DayMark(today.plusDays(12).toString(), null, "Kiểm tra Lý", true),
            DayMark(today.plusDays(1).toString(), null, "Nộp đồ án", true),
            DayMark(today.plusDays(3).toString(), null, "Thi Sử", true),
            DayMark(today.plusDays(1).toString(), 2, "Không quan trọng", false),
        )
        val lines = listOf(AgendaLine(null, "Học bài Sử", "19:30", false, null), AgendaLine(1, "Xong rồi", "8:00", true, null))
        val t = WidgetAttention.ticker(today, marks, lines)
        assertEquals(listOf("Nộp đồ án" to 1, "Thi Sử" to 3, "Kiểm tra Lý" to 12), t.map { it.title to it.days })
        assertEquals(today.plusDays(1), t.first().date)
        val few = WidgetAttention.ticker(today, marks.take(1), lines)
        assertEquals(listOf(TickerItem.Kind.IMPORTANT, TickerItem.Kind.TODAY_ITEM), few.map { it.kind })
        assertEquals("19:30", few[1].time)
        assertEquals(today, few[1].date)
    }

    @Test fun tickerIsPinnedToAnImportantDayOnTheDayItself() {
        val marks = listOf(DayMark(today.plusDays(2).toString(), null, "Thi Sử", true), DayMark(today.toString(), null, "Nộp đồ án môn Lịch sử Việt Nam", true))
        val t = WidgetAttention.ticker(today, marks, listOf(AgendaLine(null, "Học bài", "7:00", false, null)))
        assertEquals(listOf("Nộp đồ án môn Lịch sử Việt Nam" to 0), t.map { it.title to it.days })
    }

    @Test fun flagOnlyOnImportantDayItselfWithAttentionOn() {
        val marks = mapOf(today.toString() to DayMark(today.toString(), 3, "Thi", true), today.plusDays(1).toString() to DayMark(today.plusDays(1).toString(), null, "Nộp", true))
        val cells = WidgetGrid.month(YearMonth.from(today), today, marks, emptyMap()).flatten()
        assertEquals(listOf(today), cells.filter { it.flag }.map { it.date })
        assertTrue(WidgetGrid.month(YearMonth.from(today), today, marks, emptyMap(), attention = false).flatten().none { it.flag })
    }

    @Test fun tickerWithAttentionOffShowsOnlyTodaysItems() {
        val marks = listOf(DayMark(today.toString(), null, "Thi", true))
        val t = WidgetAttention.ticker(today, marks, listOf(AgendaLine(null, "Họp", "9:00", false, null)), attention = false)
        assertEquals(listOf(TickerItem.Kind.TODAY_ITEM), t.map { it.kind })
    }

    @Test fun monthGridHasFiveOrSixWeeks() {
        val feb2027 = WidgetGrid.month(YearMonth.of(2027, 2), today, emptyMap(), emptyMap()) // Feb 2027 starts Monday, 28 days
        val aug2026 = WidgetGrid.month(YearMonth.of(2026, 8), today, emptyMap(), emptyMap()) // starts Saturday, 31 days
        val dec2026 = WidgetGrid.month(YearMonth.of(2026, 12), today, emptyMap(), emptyMap())
        assertEquals(4, feb2027.size)
        assertEquals(6, aug2026.size)
        assertEquals(5, dec2026.size)
        assertTrue(dec2026.flatten().single { it.isToday }.date == today)
    }

    @Test fun importantCellsCarryHeat() {
        val d = today.plusDays(2)
        val weeks = WidgetGrid.month(YearMonth.of(2026, 12), today, mapOf(d.toString() to DayMark(d.toString(), null, "x", true)), emptyMap())
        assertEquals(Heat.FULL, weeks.flatten().first { it.date == d }.heat)
        val off = WidgetGrid.month(YearMonth.of(2026, 12), today, mapOf(d.toString() to DayMark(d.toString(), null, "x", true)), emptyMap(), attention = false)
        assertEquals(Heat.NONE, off.flatten().first { it.date == d }.heat)
    }

    @Test fun timetableFlagsTheRunningPeriod() {
        val slots = listOf(
            TimetableSlot(1, today.dayOfWeek.value, 13 * 60, 14 * 60 + 40, "Vật lý", null, 0),
            TimetableSlot(2, today.dayOfWeek.value, 7 * 60 + 30, 9 * 60 + 10, "Giải tích", "A2", 1),
            TimetableSlot(3, today.dayOfWeek.value % 7 + 1, 8 * 60, 9 * 60, "Ngày khác", null, 2),
        )
        val l = TimetableLines.of(slots, today, 8 * 60)
        assertEquals(listOf("Giải tích", "Vật lý"), l.map { it.slot.subject })
        assertEquals(listOf(true, false), l.map { it.now })
        assertEquals("7:30", TimetableLines.time(450))
    }
}
