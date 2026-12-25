package vn.noteri

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.Todo
import vn.noteri.feature.calendar.CalMode
import vn.noteri.feature.calendar.EventMonths
import vn.noteri.feature.calendar.dayOnPage
import vn.noteri.feature.calendar.drag.DragItem
import vn.noteri.feature.calendar.drag.Landing
import vn.noteri.feature.calendar.drag.Refusal
import vn.noteri.feature.calendar.drag.draftEnd
import vn.noteri.feature.calendar.drag.draftStart
import vn.noteri.feature.calendar.drag.dropStart
import vn.noteri.feature.calendar.drag.landingLabel
import vn.noteri.feature.calendar.drag.moved
import vn.noteri.feature.calendar.drag.refusal
import vn.noteri.feature.calendar.pageOf
import vn.noteri.feature.calendar.periodStart
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

/** P37: page numbers, drag arithmetic, refusals and the month cache. */
class P37LogicTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val nye = LocalDate.of(2026, 12, 31)

    // --- pager index <-> period ---
    @Test fun pagesAdvanceOneByOneAcrossTheYearEnd() {
        for (monday in listOf(true, false)) {
            assertEquals(pageOf(CalMode.DAY, nye, monday) + 1, pageOf(CalMode.DAY, nye.plusDays(1), monday))
            assertEquals(pageOf(CalMode.MONTH, nye, monday) + 1, pageOf(CalMode.MONTH, nye.plusDays(1), monday))
            assertEquals(pageOf(CalMode.WEEK, nye, monday) + 1, pageOf(CalMode.WEEK, nye.plusWeeks(1), monday))
            // 31 Dec 2026 (Thursday) and 1 Jan 2027 share a week.
            assertEquals(pageOf(CalMode.WEEK, nye, monday), pageOf(CalMode.WEEK, nye.plusDays(1), monday))
        }
    }

    @Test fun weekPagesTurnOnTheChosenFirstDay() {
        val sunday = LocalDate.of(2027, 1, 3)
        assertEquals(pageOf(CalMode.WEEK, sunday, true) + 1, pageOf(CalMode.WEEK, sunday.plusDays(1), true))
        assertEquals(pageOf(CalMode.WEEK, sunday, false) - 1, pageOf(CalMode.WEEK, sunday.minusDays(1), false))
        assertEquals(DayOfWeek.MONDAY, periodStart(CalMode.WEEK, pageOf(CalMode.WEEK, sunday, true), true).dayOfWeek)
        assertEquals(sunday, periodStart(CalMode.WEEK, pageOf(CalMode.WEEK, sunday, false), false))
    }

    @Test fun everyDayIsFoundOnItsOwnPage() {
        var d = LocalDate.of(2026, 11, 20)
        repeat(120) {
            for (monday in listOf(true, false)) for (m in CalMode.entries) assertEquals(d, dayOnPage(m, pageOf(m, d, monday), d, monday))
            d = d.plusDays(1)
        }
    }

    @Test fun swipingKeepsTheWeekdayOrTheDayOfMonth() {
        val dec = pageOf(CalMode.MONTH, nye, true)
        assertEquals(LocalDate.of(2027, 1, 31), dayOnPage(CalMode.MONTH, dec + 1, nye, true))
        assertEquals(LocalDate.of(2027, 2, 28), dayOnPage(CalMode.MONTH, dec + 2, nye, true))
        assertEquals(nye.plusWeeks(1), dayOnPage(CalMode.WEEK, pageOf(CalMode.WEEK, nye, true) + 1, nye, true))
    }

    // --- drag arithmetic ---
    @Test fun startsSnapToQuarterHoursButKeepAnUntouchedStart() {
        assertEquals(14 * 60 + 15, dropStart(14 * 60 + 20f, 9 * 60, 60))
        assertEquals(14 * 60 + 30, dropStart(14 * 60 + 23f, 9 * 60, 60))
        assertEquals("07:50 stays 07:50 when only the day changes", 7 * 60 + 50, dropStart(7 * 60 + 53f, 7 * 60 + 50, 60))
    }

    @Test fun blocksNeverCrossMidnight() {
        assertEquals(0, dropStart(-40f, 60, 60))
        assertEquals(23 * 60, dropStart(24 * 60f, 60, 60))
        assertEquals("a 50 min block ends before midnight on a quarter hour", 23 * 60, dropStart(24 * 60f, 60, 50))
        assertEquals(24 * 60, draftEnd(23 * 60, 30 * 60f))
        assertEquals(10 * 60 + 15, draftEnd(10 * 60, 9 * 60f))
        assertEquals(23 * 60, draftStart(23 * 60 + 50f))
        assertEquals(9 * 60 + 15, draftStart(9 * 60 + 29f))
    }

    private fun at(d: LocalDate, h: Int, m: Int = 0) = d.atTime(h, m).atZone(zone).toInstant().toEpochMilli()
    private fun event(b: Long, e: Long, allDay: Boolean = false, recurring: Boolean = false, writable: Boolean = true) =
        AgendaItem(7, "Họp nhóm", b, e, allDay, null, 0, recurring, writable)

    @Test fun movingAnEventKeepsItsLength() {
        val item = DragItem.OfEvent(event(at(nye, 14), at(nye, 15, 30)), nye, zone)
        val next = moved(item, Landing(nye.plusDays(1), 9 * 60 + 15))
        assertEquals(at(nye.plusDays(1), 9, 15), next.begin); assertEquals(at(nye.plusDays(1), 10, 45), next.end)
        val dayOnly = moved(item, Landing(nye.plusDays(3), item.start))
        assertEquals(at(nye.plusDays(3), 14), dayOnly.begin)
        assertSame(item.event, moved(item, Landing(nye, item.start)))
    }

    @Test fun anEventGrabbedOnItsSecondDayMovesByTheSameNumberOfDays() {
        val night = event(at(nye, 22), at(nye.plusDays(1), 6))
        val item = DragItem.OfEvent(night, nye.plusDays(1), zone)
        assertEquals(-120, item.start)
        assertEquals(at(nye.plusDays(2), 22), moved(item, Landing(nye.plusDays(3), item.start)).begin)
    }

    @Test fun allDayEventsStayOnUtcMidnights() {
        val utc = { d: LocalDate -> d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
        val trip = event(utc(nye), utc(nye.plusDays(3)), allDay = true)
        val next = moved(DragItem.OfEvent(trip, nye, zone), Landing(nye.plusDays(2), null))
        assertEquals(utc(nye.plusDays(2)), next.begin); assertEquals(utc(nye.plusDays(5)), next.end)
    }

    @Test fun todosTakeDayAndTimeAndLoseTheReminderWithTheTime() {
        val t = Todo(3, "2026-12-31", 600, 10, "Nộp bài")
        assertEquals(Todo(3, "2027-01-02", 855, 10, "Nộp bài"), moved(t, Landing(LocalDate.of(2027, 1, 2), 855)))
        val untimed = moved(t, Landing(nye, null))
        assertNull(untimed.time); assertNull(untimed.reminderMinutes)
        assertSame(t, moved(t, Landing(nye, 600)))
    }

    @Test fun recurringAndReadOnlyEventsAreRefused() {
        fun why(e: AgendaItem, canWrite: Boolean = true) = DragItem.OfEvent(e, nye, zone).refusal(canWrite)
        assertEquals(Refusal.RECURRING, why(event(at(nye, 9), at(nye, 10), recurring = true)))
        assertEquals(Refusal.READ_ONLY, why(event(at(nye, 9), at(nye, 10), writable = false)))
        assertEquals(Refusal.READ_ONLY, why(event(at(nye, 9), at(nye, 10)), canWrite = false))
        assertNull(why(event(at(nye, 9), at(nye, 10))))
        assertNull(DragItem.OfTodo(Todo(1, null, null, null, "x"), nye).refusal(false))
    }

    @Test fun labelSaysDayAndTime() {
        assertEquals("T5 31/12, 14:15 – 15:15", landingLabel(Landing(nye, 855), 915))
        assertEquals("T5 31/12", landingLabel(Landing(nye, null), null))
        assertEquals("T5 31/12, 23:00 – 00:00", landingLabel(Landing(nye, 1380), 1440))
    }

    // --- month cache ---
    @Test fun monthsAreReadOnceAndKeptWhileOthersLoad() = runBlocking {
        val asked = ArrayList<Pair<LocalDate, LocalDate>>()
        val cache = EventMonths { from, to -> asked += from to to; mapOf(from to listOf(event(at(from, 9), at(from, 10)))) }
        cache.show(YearMonth.of(2026, 12))
        assertEquals(LocalDate.of(2026, 10, 1) to LocalDate.of(2027, 2, 28), asked.single())
        cache.show(YearMonth.of(2027, 1))
        assertEquals("only the missing month is read", LocalDate.of(2027, 3, 1) to LocalDate.of(2027, 3, 31), asked.last())
        assertTrue(LocalDate.of(2026, 10, 1) in cache.events.value)
        cache.show(YearMonth.of(2026, 12)); assertEquals(2, asked.size)
        cache.refresh(YearMonth.of(2026, 12)); assertEquals(3, asked.size)
    }

    @Test fun aMovedEventShowsInItsNewPlaceBeforeTheProviderAnswers() = runBlocking {
        val e = event(at(nye, 9), at(nye, 10))
        val cache = EventMonths { _, _ -> mapOf(nye to listOf(e)) }
        cache.show(YearMonth.of(2026, 12))
        val next = moved(DragItem.OfEvent(e, nye, zone), Landing(nye.plusDays(1), 600))
        cache.replace(e, next, zone)
        assertTrue(cache.events.value[nye].orEmpty().isEmpty())
        assertEquals(listOf(next), cache.events.value[nye.plusDays(1)])
    }
}
