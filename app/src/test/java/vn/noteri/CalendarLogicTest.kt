package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.Todo
import vn.noteri.core.data.today.groupByDay
import vn.noteri.core.data.today.monthGrid
import vn.noteri.feature.calendar.Block
import vn.noteri.feature.calendar.CalMode
import vn.noteri.feature.calendar.ChipKind
import vn.noteri.feature.calendar.NlDateParser
import vn.noteri.feature.calendar.PreviewPart
import vn.noteri.feature.calendar.countdownDays
import vn.noteri.feature.calendar.dateAt
import vn.noteri.feature.calendar.dayChips
import vn.noteri.feature.calendar.layoutColumns
import vn.noteri.feature.calendar.minutesOn
import vn.noteri.feature.calendar.nextImportant
import vn.noteri.feature.calendar.periodKey
import vn.noteri.feature.calendar.periodTitle
import vn.noteri.feature.calendar.pinchTarget
import vn.noteri.feature.calendar.previewParts
import vn.noteri.feature.calendar.shiftPeriod
import vn.noteri.feature.calendar.visibleChipCount
import vn.noteri.feature.calendar.visibleRange
import vn.noteri.feature.calendar.weekNumber
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

class CalendarLogicTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val today = LocalDate.of(2026, 12, 2)

    // --- month grid: 4, 5 and 6 week months, both week starts ---
    @Test fun monthGridHasFourFiveOrSixWeeks() {
        assertEquals(4, monthGrid(YearMonth.of(2027, 2), true).size / 7)   // Feb 2027 starts on a Monday and has 28 days
        assertEquals(5, monthGrid(YearMonth.of(2026, 12), true).size / 7)
        assertEquals(6, monthGrid(YearMonth.of(2026, 8), true).size / 7)   // Aug 2026: Saturday start + 31 days
        assertEquals(6, monthGrid(YearMonth.of(2026, 8), false).size / 7)
    }

    @Test fun monthGridStartsOnTheRightWeekdayAndSpillsOver() {
        val g = monthGrid(YearMonth.of(2026, 12), true)
        assertEquals(LocalDate.of(2026, 11, 30), g.first()); assertEquals(LocalDate.of(2027, 1, 3), g.last())
        val s = monthGrid(YearMonth.of(2026, 12), false)
        assertEquals(LocalDate.of(2026, 11, 29), s.first())
        assertTrue(g.zipWithNext().all { (a, b) -> b == a.plusDays(1) })
    }

    @Test fun visibleRangeCoversGridWeekAndDay() {
        assertEquals(LocalDate.of(2026, 11, 30) to LocalDate.of(2027, 1, 3), visibleRange(CalMode.MONTH, today, true))
        assertEquals(LocalDate.of(2026, 11, 30) to LocalDate.of(2026, 12, 6), visibleRange(CalMode.WEEK, today, true))
        assertEquals(LocalDate.of(2026, 11, 29) to LocalDate.of(2026, 12, 5), visibleRange(CalMode.DAY, today, false))
    }

    // --- titles, shifting, pinch ---
    @Test fun titlesMatchTheDesign() {
        assertEquals("Tháng 12", periodTitle(CalMode.MONTH, today, true))
        assertEquals("Tuần 49", periodTitle(CalMode.WEEK, today, true))
        assertEquals("Thứ Tư, 2 tháng 12", periodTitle(CalMode.DAY, today, true))
        assertEquals(53, weekNumber(LocalDate.of(2027, 1, 1), true)) // a Friday: still ISO week 53 of 2026
        assertEquals(1, weekNumber(LocalDate.of(2027, 1, 4), true))
    }

    @Test fun shiftMovesOnePeriodAndClampsMonthEnd() {
        assertEquals(LocalDate.of(2026, 12, 3), shiftPeriod(CalMode.DAY, today, 1))
        assertEquals(LocalDate.of(2026, 11, 25), shiftPeriod(CalMode.WEEK, today, -1))
        assertEquals(LocalDate.of(2027, 2, 28), shiftPeriod(CalMode.MONTH, LocalDate.of(2027, 1, 31), 1))
    }

    @Test fun pinchOutZoomsInAndClamps() {
        assertEquals(CalMode.WEEK, pinchTarget(CalMode.MONTH, true)); assertEquals(CalMode.DAY, pinchTarget(CalMode.WEEK, true))
        assertEquals(CalMode.DAY, pinchTarget(CalMode.DAY, true)); assertEquals(CalMode.WEEK, pinchTarget(CalMode.DAY, false))
        assertEquals(CalMode.MONTH, pinchTarget(CalMode.WEEK, false)); assertEquals(CalMode.MONTH, pinchTarget(CalMode.MONTH, false))
    }

    @Test fun pinchCentreMapsToADay() {
        val g = monthGrid(YearMonth.of(2026, 12), true)
        assertEquals(g[0], dateAt(CalMode.MONTH, today, true, 0.01f, 0.01f, 0.1f))
        assertEquals(g.last(), dateAt(CalMode.MONTH, today, true, 0.99f, 0.99f, 0.1f))
        assertEquals(LocalDate.of(2026, 11, 30), dateAt(CalMode.WEEK, today, true, 0.11f, 0.5f, 0.1f))
        assertEquals(LocalDate.of(2026, 12, 6), dateAt(CalMode.WEEK, today, true, 0.99f, 0.5f, 0.1f))
    }

    @Test fun periodKeyIgnoresSelectionInsideThePeriod() {
        assertEquals(periodKey(CalMode.MONTH, LocalDate.of(2026, 12, 1), true, false), periodKey(CalMode.MONTH, LocalDate.of(2026, 12, 31), true, false))
        assertEquals(periodKey(CalMode.WEEK, LocalDate.of(2026, 12, 2), true, false), periodKey(CalMode.WEEK, LocalDate.of(2026, 12, 6), true, false))
        assertEquals(LocalDate.of(2026, 12, 1), periodKey(CalMode.MONTH, today, true, false).refDate())
    }

    // --- chips and important days ---
    private fun ev(id: Long, title: String, b: Long, e: Long, allDay: Boolean = false) = AgendaItem(id, title, b, e, allDay, null, 0xFF3E8E8A.toInt(), false)
    private fun at(day: LocalDate, h: Int, m: Int = 0) = day.atStartOfDay(zone).plusHours(h.toLong()).plusMinutes(m.toLong()).toInstant().toEpochMilli()

    @Test fun chipsListEventsThenOpenTasksThenDoneThenNote() {
        val events = listOf(ev(1, "Giải tích 1", at(today, 7, 30), at(today, 9)), ev(2, "Hội thảo", 0, 1, allDay = true))
        val tasks = listOf(Todo(1, "2026-12-02", null, null, "đã xong", done = true, sort = 1), Todo(2, "2026-12-02", 600, null, "việc sau", sort = 2), Todo(3, "2026-12-02", null, null, "việc đầu\ndòng hai", sort = 0))
        val chips = dayChips(events, tasks, DayMark("2026-12-02", null, "Hạn nộp\nđồ án"), zone)
        assertEquals(listOf("Giải tích 1", "Hội thảo", "việc sau", "việc đầu", "đã xong", "Hạn nộp"), chips.map { it.text })
        assertEquals(ChipKind.NOTE, chips.last().kind)
        assertEquals(7 * 60 + 30, chips.first { it.text == "Giải tích 1" }.time)
    }

    @Test fun visibleChipsLeaveALineForTheOverflow() {
        assertEquals(2, visibleChipCount(2, 4)); assertEquals(3, visibleChipCount(3, 4)); assertEquals(3, visibleChipCount(5, 4))
        assertEquals(2, visibleChipCount(5, 3)); assertEquals(0, visibleChipCount(5, 1)); assertEquals(0, visibleChipCount(0, 0))
    }

    @Test fun countdownAndNextImportant() {
        assertEquals(12, countdownDays(today, today.plusDays(12))); assertEquals(0, countdownDays(today, today)); assertNull(countdownDays(today, today.minusDays(1)))
        val marks = listOf(DayMark("2026-12-14", 1, "Kiểm tra Lý", true), DayMark("2026-12-05", null, "Nộp bài", true), DayMark("2026-12-01", null, "Đã qua", true), DayMark("2026-12-03", 2, "Chỉ tô màu", false))
        assertEquals("2026-12-05", nextImportant(marks, today)?.second?.date)
        assertNull(nextImportant(marks.filter { !it.important }, today))
    }

    // --- events per day ---
    @Test fun eventsGroupOnEveryDayTheySpanAndStayOrdered() {
        val utc = { d: LocalDate -> d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
        val trip = ev(1, "Đi Đà Lạt", utc(LocalDate.of(2026, 12, 3)), utc(LocalDate.of(2026, 12, 6)), allDay = true)
        val lesson = ev(2, "Giải tích", at(LocalDate.of(2026, 12, 4), 8), at(LocalDate.of(2026, 12, 4), 9, 30))
        val late = ev(3, "Họp tối", at(LocalDate.of(2026, 12, 4), 20), at(LocalDate.of(2026, 12, 4), 21))
        val g = groupByDay(listOf(late, lesson, trip, trip), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), zone)
        assertEquals(listOf(3, 4, 5).map { LocalDate.of(2026, 12, it) }, g.filterValues { l -> l.any { it.eventId == 1L } }.keys.sorted())
        assertEquals(listOf("Đi Đà Lạt", "Giải tích", "Họp tối"), g.getValue(LocalDate.of(2026, 12, 4)).map { it.title })
        assertEquals(1, g.getValue(LocalDate.of(2026, 12, 3)).size)
    }

    @Test fun eventMinutesAreClippedToTheDay() {
        val night = ev(1, "Trực đêm", at(today, 22), at(today.plusDays(1), 6))
        assertEquals(22 * 60 to 24 * 60, minutesOn(night, today, zone))
        assertEquals(0 to 6 * 60, minutesOn(night, today.plusDays(1), zone))
        assertNull(minutesOn(night, today.plusDays(2), zone))
        assertNull(minutesOn(ev(2, "Cả ngày", 0, 1, allDay = true), today, zone))
        assertEquals(10 * 60 to 10 * 60 + 30, minutesOn(ev(3, "Ngắn", at(today, 10), at(today, 10, 5)), today, zone)) // min 30 min tall
    }

    @Test fun overlappingBlocksShareColumns() {
        val m = layoutColumns(listOf(Block("a", 60, 120), Block("b", 90, 150), Block("c", 120, 180), Block("d", 300, 360)))
        assertEquals(0 to 2, m["a"]); assertEquals(1 to 2, m["b"]); assertEquals(0 to 2, m["c"]); assertEquals(0 to 1, m["d"])
    }

    // --- quick add preview ---
    @Test fun previewShowsDateTimeReminderAndKind() {
        val p = NlDateParser.parse("Kiểm tra Lý thứ 6 lúc 7h nhắc trước 10p quan trọng", today)
        val parts = previewParts(p, today, canWriteEvents = true)
        assertEquals(PreviewPart.Text("Thứ Sáu, 4 tháng 12"), parts[0]); assertEquals(PreviewPart.Text("07:00"), parts[1])
        assertTrue(PreviewPart.Reminder(10) in parts && PreviewPart.Important in parts && PreviewPart.Kind(true) in parts)
        assertTrue(PreviewPart.Kind(false) in previewParts(p, today, canWriteEvents = false))
        assertTrue(previewParts(NlDateParser.parse("", today), today, true).isEmpty())
        assertTrue(PreviewPart.Kind(false) in previewParts(NlDateParser.parse("Ôn bài", today), today, true))
    }
}
