package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.CardType
import vn.noteri.core.data.today.InstanceRow
import vn.noteri.core.data.today.TodayCard
import vn.noteri.core.data.today.Todo
import vn.noteri.core.data.today.agendaOrder
import vn.noteri.core.data.today.firstDate
import vn.noteri.core.data.today.lastDate
import vn.noteri.core.data.today.monthGrid
import vn.noteri.core.data.today.occursOn
import vn.noteri.core.data.today.toItem
import vn.noteri.core.data.today.weekOf
import vn.noteri.feature.today.weekdayLabels
import vn.noteri.feature.reminders.ReminderMath
import vn.noteri.feature.today.addableTypes
import vn.noteri.feature.today.layoutRows
import vn.noteri.feature.today.dragSteps
import vn.noteri.feature.today.moveCard
import vn.noteri.feature.today.moveCardBy
import vn.noteri.feature.today.todosFor
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

class TodayLogicTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private fun utc(d: String) = LocalDate.parse(d).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private fun local(d: String, h: Int, m: Int = 0) = LocalDate.parse(d).atStartOfDay(zone).plusHours(h.toLong()).plusMinutes(m.toLong()).toInstant().toEpochMilli()

    // --- calendar cursor mapping ---
    @Test fun allDayEventUsesUtcDatesAndExclusiveEnd() {
        val e = InstanceRow(1, "Tết", utc("2027-02-06"), utc("2027-02-07"), true, null, 0xFF00AA00.toInt(), null).toItem()
        assertEquals(LocalDate.parse("2027-02-06"), e.firstDate(zone))
        assertEquals(LocalDate.parse("2027-02-06"), e.lastDate(zone))
        assertTrue(e.occursOn(LocalDate.parse("2027-02-06"), zone))
        assertFalse(e.occursOn(LocalDate.parse("2027-02-07"), zone))
    }

    @Test fun multiDayAllDayCoversEveryDay() {
        val e = InstanceRow(2, "Du lịch Đà Lạt", utc("2027-03-01"), utc("2027-03-04"), true, "Đà Lạt", 0, null).toItem()
        assertEquals(LocalDate.parse("2027-03-03"), e.lastDate(zone))
        assertTrue((1..3).all { e.occursOn(LocalDate.parse("2027-03-0$it"), zone) })
        assertFalse(e.occursOn(LocalDate.parse("2027-03-04"), zone))
        assertEquals("Đà Lạt", e.location)
    }

    @Test fun timedEventEndingAtMidnightDoesNotSpill() {
        val e = InstanceRow(3, "Học nhóm", local("2027-03-01", 20), local("2027-03-02", 0), false, "  ", 0, null).toItem()
        assertTrue(e.occursOn(LocalDate.parse("2027-03-01"), zone))
        assertFalse(e.occursOn(LocalDate.parse("2027-03-02"), zone))
        assertNull(e.location)
    }

    @Test fun overnightTimedEventSpansTwoDays() {
        val e = InstanceRow(4, "Trực đêm", local("2027-03-01", 22), local("2027-03-02", 6), false, null, 0, null).toItem()
        assertTrue(e.occursOn(LocalDate.parse("2027-03-01"), zone) && e.occursOn(LocalDate.parse("2027-03-02"), zone))
    }

    @Test fun recurringInstancesFlaggedAndOrdered() {
        val rows = listOf(
            InstanceRow(5, "Họp", local("2027-03-01", 14), local("2027-03-01", 15), false, null, 0, "FREQ=WEEKLY"),
            InstanceRow(6, "Sinh nhật", utc("2027-03-01"), utc("2027-03-02"), true, null, 0, null),
            InstanceRow(5, "Họp", local("2027-03-01", 9), local("2027-03-01", 10), false, null, 0, "FREQ=WEEKLY"),
        ).map { it.toItem() }.agendaOrder()
        assertEquals(listOf("Sinh nhật", "Họp", "Họp"), rows.map { it.title })
        assertTrue(rows[1].begin < rows[2].begin && rows[1].recurring)
    }

    // --- month grid ---
    @Test fun monthGridIsMondayFirstWholeWeeks() {
        val g = monthGrid(YearMonth.of(2027, 3)) // 1 Mar 2027 is a Monday, 31 days → 5 weeks
        assertEquals(35, g.size)
        assertEquals(LocalDate.parse("2027-03-01"), g.first())
        val feb = monthGrid(YearMonth.of(2027, 2)) // 1 Feb 2027 is a Monday, 28 days → 4 weeks
        assertEquals(28, feb.size)
        val aug = monthGrid(YearMonth.of(2026, 8)) // 1 Aug 2026 is a Saturday → 6 weeks
        assertEquals(42, aug.size)
        assertEquals(LocalDate.parse("2026-07-27"), aug.first())
        assertEquals(7, weekOf(LocalDate.parse("2027-03-03")).size)
    }

    @Test fun sundayFirstWeekAndGrid() {
        val wed = LocalDate.parse("2027-03-03")
        assertEquals(LocalDate.parse("2027-02-28"), weekOf(wed, monday = false).first()) // a Sunday
        assertEquals(LocalDate.parse("2027-03-01"), weekOf(wed, monday = true).first())
        val g = monthGrid(YearMonth.of(2027, 3), monday = false) // 1 Mar is a Monday → one lead day, 31+1 → 5 weeks
        assertEquals(35, g.size)
        assertEquals(LocalDate.parse("2027-02-28"), g.first())
        assertEquals(java.time.DayOfWeek.SUNDAY, monthGrid(YearMonth.of(2026, 8), monday = false).first().dayOfWeek)
        assertEquals(listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7"), weekdayLabels(false))
    }

    // --- reminder math ---
    @Test fun reminderTriggerSubtractsOffset() {
        val t = Todo(1, "2027-03-01", 9 * 60, 30, "Nộp bài")
        assertEquals(local("2027-03-01", 8, 30), ReminderMath.triggerAt(t, zone))
        assertEquals(local("2027-03-01", 9), ReminderMath.triggerAt(t.copy(reminderMinutes = 0), zone))
        assertNull(ReminderMath.triggerAt(t.copy(done = true), zone))
        assertNull(ReminderMath.triggerAt(t.copy(reminderMinutes = null), zone))
        assertNull(ReminderMath.triggerAt(t.copy(time = null), zone))
        assertNull(ReminderMath.triggerAt(t.copy(date = null), zone))
    }

    @Test fun reminderCrossesMidnightAndPendingSkipsPast() {
        val early = Todo(2, "2027-03-02", 30, 60, "Dậy sớm") // 00:30 minus 60 → 23:30 the day before
        assertEquals(local("2027-03-01", 23, 30), ReminderMath.triggerAt(early, zone))
        val past = Todo(3, "2027-03-01", 600, 0, "Cũ")
        val pending = ReminderMath.pending(listOf(early, past), local("2027-03-01", 12), zone)
        assertEquals(listOf(2L), pending.map { it.first.id })
        assertEquals(1_000L + 600_000L, ReminderMath.snoozeAt(1_000L))
    }

    // --- card order ---
    private fun card(id: String, t: CardType) = TodayCard(id, t.name, 0)

    @Test fun halfCardsPairUpAndLoneHalfGoesFull() {
        val cards = listOf(card("a", CardType.AGENDA), card("n", CardType.QUICK_NOTE), card("c", CardType.COUNTDOWN), card("t", CardType.TODO), card("r", CardType.RECENT))
        assertEquals(listOf(listOf("a"), listOf("n", "c"), listOf("t"), listOf("r")), layoutRows(cards).map { r -> r.map { it.id } })
    }

    @Test fun moveCardSwapsAndStopsAtEnds() {
        val l = listOf(card("a", CardType.AGENDA), card("t", CardType.TODO), card("m", CardType.MONTH))
        assertEquals(listOf("t", "a", "m"), moveCard(l, "t", -1).map { it.id })
        assertEquals(listOf("a", "t", "m"), moveCard(l, "a", -1).map { it.id })
        assertEquals(listOf("a", "t", "m"), moveCard(l, "m", 1).map { it.id })
    }

    @Test fun moveCardByJumpsAndClamps() {
        val l = listOf(card("a", CardType.AGENDA), card("t", CardType.TODO), card("m", CardType.MONTH))
        assertEquals(listOf("t", "m", "a"), moveCardBy(l, "a", 2).map { it.id })
        assertEquals(listOf("m", "a", "t"), moveCardBy(l, "m", -9).map { it.id })
        assertEquals(l, moveCardBy(l, "t", 0))
        assertEquals(2, dragSteps(190f, 100)); assertEquals(-1, dragSteps(-60f, 100)); assertEquals(0, dragSteps(40f, 100)); assertEquals(0, dragSteps(50f, 0))
    }

    @Test fun snoozeSurvivesRescheduleAndReplacesOwnAlarm() {
        val a = Todo(1, "2027-03-02", 600, 0, "a"); val b = Todo(2, "2027-03-02", 700, 0, "b", done = true); val c = Todo(3, "2027-03-02", 800, 0, "c")
        val now = 1_000L
        val pending = listOf(c to 5_000L)
        val r = ReminderMath.withSnoozes(pending, listOf(a, b, c), mapOf(1L to 3_000L, 2L to 3_000L, 3L to 2_000L, 9L to 3_000L, 1L to 3_000L), now)
        assertEquals(listOf(3L to 2_000L, 1L to 3_000L), r.map { it.first.id to it.second }) // done/unknown ignored; c's snooze replaces 5_000
        assertTrue(ReminderMath.withSnoozes(pending, listOf(c), mapOf(3L to 500L), now).map { it.second } == listOf(5_000L)) // expired snooze dropped
    }

    @Test fun uniqueCardsCannotBeAddedTwice() {
        val l = listOf(card("agenda", CardType.AGENDA), card("q1", CardType.QUICK_NOTE))
        val types = addableTypes(l)
        assertFalse(CardType.AGENDA in types)
        assertTrue(CardType.QUICK_NOTE in types && CardType.COUNTDOWN in types)
    }

    @Test fun todosForShowsDayUndatedAndOverdueOnToday() {
        val today = LocalDate.parse("2027-03-02")
        val l = listOf(
            Todo(1, "2027-03-02", null, null, "hôm nay"), Todo(2, null, null, null, "không ngày"),
            Todo(3, "2027-03-01", null, null, "quá hạn"), Todo(4, "2027-03-01", null, null, "quá hạn xong", done = true),
            Todo(5, "2027-03-03", null, null, "mai"),
        )
        assertEquals(listOf(1L, 2L, 3L), todosFor(l, today, today).map { it.id }.sorted()) // finished overdue (4) hidden
        assertEquals(listOf(5L, 2L), todosFor(l, LocalDate.parse("2027-03-03"), today).map { it.id }.sortedByDescending { it })
    }
}
