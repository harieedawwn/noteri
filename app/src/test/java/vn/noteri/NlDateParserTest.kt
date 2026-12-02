package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.feature.calendar.NlDateParser
import java.time.LocalDate

/** Today is Wednesday 2026-12-02 in every case. */
class NlDateParserTest {
    private val today = LocalDate.of(2026, 12, 2)
    private fun p(s: String, now: Int? = null, mon: Boolean = true) = NlDateParser.parse(s, today, now, mon)
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)
    private fun hm(h: Int, m: Int = 0) = h * 60 + m

    @Test fun weekdayWithTime() = p("Kiểm tra Lý thứ 6 lúc 7h").run {
        assertEquals("Kiểm tra Lý", title); assertEquals(d(2026, 12, 4), date); assertEquals(hm(7), time)
    }
    @Test fun tomorrowNineThirty() = p("họp mai 9h30").run { assertEquals("họp", title); assertEquals(d(2026, 12, 3), date); assertEquals(hm(9, 30), time) }
    @Test fun ngayMaiColon() = p("Họp nhóm ngày mai lúc 14:30").run { assertEquals("Họp nhóm", title); assertEquals(d(2026, 12, 3), date); assertEquals(hm(14, 30), time) }
    @Test fun ngayKia() = p("nộp bài ngày kia").run { assertEquals("nộp bài", title); assertEquals(d(2026, 12, 4), date) }
    @Test fun ngayMot() = p("nộp bài ngày mốt").run { assertEquals(d(2026, 12, 4), date) }
    @Test fun capitalMaiAtStartIsTomorrow() = p("Mai họp").run { assertEquals("họp", title); assertEquals(d(2026, 12, 3), date) }
    @Test fun nameMaiIsNotADate() = p("Gặp cô Mai chiều thứ 5").run {
        assertEquals("Gặp cô Mai", title); assertEquals(d(2026, 12, 3), date); assertEquals(hm(15), time)
    }
    @Test fun sunday() = p("Tập gym chủ nhật").run { assertEquals(d(2026, 12, 6), date); assertEquals("Tập gym", title) }
    @Test fun sundayAbbrevMorning() = p("Tập gym CN 6h sáng").run { assertEquals(d(2026, 12, 6), date); assertEquals(hm(6), time); assertEquals("Tập gym", title) }
    @Test fun nextWeek() = p("thi tuần sau").run { assertEquals(d(2026, 12, 9), date); assertEquals("thi", title) }
    @Test fun mondayNextWeek() = p("thi thứ 2 tuần sau").run { assertEquals(d(2026, 12, 7), date); assertEquals("thi", title) }
    @Test fun mondayThisWeek() = p("thi thứ 2 tuần này").run { assertEquals(d(2026, 11, 30), date) }
    @Test fun weekdayTodayCounts() = p("thi thứ 4").run { assertEquals(today, date) }
    @Test fun t2Abbrev() = p("thi t2").run { assertEquals(d(2026, 12, 7), date) }
    @Test fun upperCaseWeekday() = p("THI THỨ 7").run { assertEquals(d(2026, 12, 5), date) }
    @Test fun thuTuName() = p("học thứ tư").run { assertEquals(today, date); assertEquals("học", title) }
    @Test fun thuNamName() = p("học thứ năm").run { assertEquals(d(2026, 12, 3), date) }
    @Test fun thuSauName() = p("học thứ sáu").run { assertEquals(d(2026, 12, 4), date) }
    @Test fun sundayWeekStartNextWeek() = p("chủ nhật tuần sau", mon = false).run { assertEquals(d(2026, 12, 6), date) }
    @Test fun mondayWeekStartNextWeekSunday() = p("chủ nhật tuần sau").run { assertEquals(d(2026, 12, 13), date) }
    @Test fun slashDate() = p("Nộp đồ án 15/12").run { assertEquals(d(2026, 12, 15), date); assertEquals("Nộp đồ án", title) }
    @Test fun slashDateYear() = p("Nộp đồ án 15/12/2027").run { assertEquals(d(2027, 12, 15), date) }
    @Test fun slashDateTwoDigitYear() = p("Nộp đồ án 15/12/27").run { assertEquals(d(2027, 12, 15), date) }
    @Test fun pastDateRollsToNextYear() = p("sinh nhật 1/12").run { assertEquals(d(2027, 12, 1), date) }
    @Test fun todayDateStays() = p("sinh nhật 2/12").run { assertEquals(today, date) }
    @Test fun thangForm() = p("Nộp học phí ngày 15 tháng 12").run { assertEquals(d(2026, 12, 15), date); assertEquals("Nộp học phí", title) }
    @Test fun thangYear() = p("Tết 15 tháng 1 năm 2027").run { assertEquals(d(2027, 1, 15), date); assertEquals("Tết", title) }
    @Test fun dayOnlyThisMonth() = p("hạn chót ngày 20").run { assertEquals(d(2026, 12, 20), date); assertEquals("hạn chót", title) }
    @Test fun dayOnlyNextMonth() = p("hạn chót ngày 1").run { assertEquals(d(2027, 1, 1), date) }
    @Test fun invalidDateStaysInTitle() = p("tỉ lệ 31/2").run { assertNull(date); assertEquals("tỉ lệ 31/2", title) }
    @Test fun leapDayInvalidThisYear() = p("29/2 họp").run { assertNull(date) }
    @Test fun hoNay() = p("đi chợ hôm nay").run { assertEquals(today, date); assertEquals("đi chợ", title) }
    @Test fun toiNay() = p("đi chợ tối nay").run { assertEquals(today, date); assertEquals(hm(19), time); assertEquals("đi chợ", title) }
    @Test fun sangNay() = p("học bài sáng nay").run { assertEquals(today, date); assertEquals(hm(8), time) }
    @Test fun sevenInTheEvening() = p("Họp 7h tối").run { assertEquals(hm(19), time); assertEquals(today, date); assertEquals("Họp", title) }
    @Test fun eveningTomorrow() = p("Họp 7h tối mai").run { assertEquals(hm(19), time); assertEquals(d(2026, 12, 3), date) }
    @Test fun tomorrowEveningTime() = p("Họp tối mai 7h").run { assertEquals(hm(19), time); assertEquals(d(2026, 12, 3), date); assertEquals("Họp", title) }
    @Test fun afternoonGio() = p("gọi điện 3 giờ chiều").run { assertEquals(hm(15), time); assertEquals("gọi điện", title) }
    @Test fun noon() = p("ăn trưa 12h30").run { assertEquals(hm(12, 30), time) }
    @Test fun oneAtNoon() = p("nghỉ 1h trưa").run { assertEquals(hm(13), time) }
    @Test fun elevenAtNight() = p("đi ngủ 11h đêm").run { assertEquals(hm(23), time) }
    @Test fun gForm() = p("đi học 7g30").run { assertEquals(hm(7, 30), time); assertEquals("đi học", title) }
    @Test fun ruoi() = p("đi học 7h rưỡi").run { assertEquals(hm(7, 30), time) }
    @Test fun reminderMinutes() = p("Uống thuốc 8h nhắc trước 10p").run { assertEquals(hm(8), time); assertEquals(10, reminderMinutes); assertEquals("Uống thuốc", title) }
    @Test fun reminderHour() = p("Họp 9h nhắc trước 1 giờ").run { assertEquals(hm(9), time); assertEquals(60, reminderMinutes) }
    @Test fun reminderOnTime() = p("Họp 9h nhắc đúng giờ").run { assertEquals(0, reminderMinutes) }
    @Test fun reminderDay() = p("Thi 15/12 nhắc trước 1 ngày").run { assertEquals(1440, reminderMinutes); assertEquals(d(2026, 12, 15), date) }
    @Test fun allDay() = p("Nộp bài cả ngày thứ 6").run { assertTrue(allDay); assertNull(time); assertEquals(d(2026, 12, 4), date); assertEquals("Nộp bài", title) }
    @Test fun important() = p("Thi Lý quan trọng thứ 6").run { assertTrue(important); assertEquals("Thi Lý", title) }
    @Test fun plainTitleOnly() = p("Ôn tập chương 3 và 4").run {
        assertFalse(understood); assertNull(date); assertNull(time); assertEquals("Ôn tập chương 3 và 4", title)
    }
    @Test fun noDiacritics() = p("kiem tra ly thu 6 luc 7h").run { assertEquals("kiem tra ly", title); assertEquals(d(2026, 12, 4), date); assertEquals(hm(7), time) }
    @Test fun tuyCoNhacToiIsNotEvening() = p("nhắc tôi gọi điện lúc 7h").run { assertEquals(hm(7), time) }
    @Test fun sangMeansAcrossNotMorning() = p("đi sang Mỹ").run { assertNull(time); assertEquals("đi sang Mỹ", title) }
    @Test fun timePastRollsToTomorrow() = p("Xem phim 19:30", now = hm(20)).run { assertEquals(d(2026, 12, 3), date); assertEquals(hm(19, 30), time) }
    @Test fun timeLaterStaysToday() = p("Xem phim 19:30", now = hm(10)).run { assertEquals(today, date) }
    @Test fun invalidHourIgnored() = p("Họp 25h").run { assertNull(time); assertEquals("Họp 25h", title) }
    @Test fun connectorsTrimmed() = p("Họp vào lúc 9h").run { assertEquals("Họp", title); assertEquals(hm(9), time) }
    @Test fun commasTrimmed() = p("Họp, 9h, mai").run { assertEquals("Họp", title) }
    @Test fun spacesCollapsed() = p("A   B   mai").run { assertEquals("A B", title) }
    @Test fun combo() = p("Uống thuốc 8h sáng hôm nay quan trọng nhắc trước 5p").run {
        assertEquals("Uống thuốc", title); assertEquals(today, date); assertEquals(hm(8), time); assertTrue(important); assertEquals(5, reminderMinutes)
    }
    @Test fun emptyInput() = p("   ").run { assertEquals("", title); assertFalse(understood) }
    @Test fun onlyDate() = p("mai").run { assertEquals("", title); assertEquals(d(2026, 12, 3), date) }
    @Test fun longVietnameseTitle() = p("Nộp báo cáo thực hành Vật lý đại cương — nhóm 4 thứ 6 lúc 7h30 chiều").run {
        assertEquals("Nộp báo cáo thực hành Vật lý đại cương — nhóm 4", title); assertEquals(hm(19, 30), time); assertEquals(d(2026, 12, 4), date)
    }
}
