package vn.noteri

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.calendar.CalActions
import vn.noteri.feature.calendar.CalCtx
import vn.noteri.feature.calendar.CalMode
import vn.noteri.feature.calendar.CalendarScreen
import vn.noteri.feature.calendar.CalendarViewModel
import vn.noteri.feature.calendar.DayView
import vn.noteri.feature.calendar.MonthCompactView
import vn.noteri.feature.calendar.MonthFullView
import vn.noteri.feature.calendar.WeekView
import vn.noteri.feature.today.longVi
import java.time.LocalDate
import java.time.LocalDateTime

/** P37: gestures of the Lịch tab, driven the way a finger does. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
class P37CalendarTest {
    @get:Rule val rule = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val today = P37_TODAY

    @Before fun setUp() { EditableCalendarProvider.events.clear() }

    private fun show(vm: CalendarViewModel): CalendarViewModel {
        rule.setContent { NoteriTheme(dark = false) { Box(Modifier.fillMaxSize()) { CalendarScreen(vm, {}) } } }
        settle()
        return vm
    }

    /** Room and the provider answer on their own threads. */
    private fun settle() { repeat(3) { rule.waitForIdle(); Thread.sleep(120) }; rule.waitForIdle() }
    private fun day(d: LocalDate): SemanticsNodeInteraction = rule.onNodeWithContentDescription(d.longVi(), substring = true)
    private fun centerOf(n: SemanticsNodeInteraction): Offset = n.fetchSemanticsNode().boundsInRoot.center
    private fun root() = rule.onAllNodes(isRoot()).onFirst()
    private fun todos() = runBlocking { app.container.today.todos.first() }

    /** Rests on [from] until it lifts, then goes to [to] in small steps; the finger stays down unless [release]. */
    private fun drag(from: Offset, to: Offset, release: Boolean = true) = root().performTouchInput {
        down(from); advanceEventTime(700)
        for (i in 1..12) moveTo(from + (to - from) * (i / 12f), 16)
        if (release) up()
    }

    @Test fun aSwipeHeldHalfWayShowsBothPeriods() {
        show(p37ViewModel(CalMode.MONTH))
        root().performTouchInput { down(center); repeat(10) { moveBy(Offset(-width / 20f, 0f), 16) } }
        rule.waitForIdle()
        day(LocalDate.of(2026, 12, 17)).assertIsDisplayed()
        day(LocalDate.of(2027, 1, 12)).assertIsDisplayed()
        root().performTouchInput { cancel() }
    }

    private fun twoQuickSwipes(mode: CalMode, compact: Boolean = false): LocalDate {
        val vm = show(p37ViewModel(mode, compact))
        rule.mainClock.autoAdvance = false
        repeat(2) {
            root().performTouchInput { down(Offset(width * 0.8f, centerY)); repeat(5) { moveBy(Offset(-width * 0.1f, 0f), 12) }; up() }
            rule.mainClock.advanceTimeBy(50)
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        return vm.anchor.value
    }
    @Test fun twoQuickSwipesMoveTwoMonths() = assertEquals(today.plusMonths(2), twoQuickSwipes(CalMode.MONTH))
    @Test fun twoQuickSwipesMoveTwoWeeks() = assertEquals(today.plusWeeks(2), twoQuickSwipes(CalMode.WEEK))
    @Test fun twoQuickSwipesMoveTwoDays() = assertEquals(today.plusDays(2), twoQuickSwipes(CalMode.DAY))

    @Test fun tappingADayRaisesTheSameCallbackInEveryView() {
        val got = ArrayList<LocalDate>()
        val actions = CalActions(onTapDay = { got += it }, onOpenDay = {}, onAnchor = {}, onOpenEvent = {}, onOpenTodo = {}, onToggleTask = {})
        val ctx = CalCtx(today, true, emptyMap(), emptyMap(), emptyList(), emptyList())
        val views = androidx.compose.runtime.mutableIntStateOf(0)
        rule.setContent {
            NoteriTheme(dark = false) {
                val s = rememberScrollState()
                when (views.intValue) {
                    0 -> MonthFullView(ctx, today, actions, covered = vn.noteri.core.design.Sizes.none)
                    1 -> MonthCompactView(ctx, today, actions)
                    2 -> WeekView(ctx, today, actions, s)
                    else -> DayView(ctx, today, actions, s)
                }
            }
        }
        for (v in 0..3) {
            rule.runOnIdle { views.intValue = v }
            rule.waitForIdle()
            day(today.plusDays(2)).performClick()
            rule.waitForIdle()
            assertEquals("view $v", v + 1, got.size)
            assertEquals(today.plusDays(2), got.last())
        }
    }

    @Test fun firstTapShowsTheAgendaSecondTapOpensTheDay() {
        runBlocking { app.container.today.addTodo("Ôn chương 3", today.plusDays(1), null, null) }
        val vm = show(p37ViewModel(CalMode.MONTH))
        day(today.plusDays(1)).performClick()
        settle()
        assertEquals(today.plusDays(1), vm.anchor.value); assertEquals(CalMode.MONTH, vm.mode.value)
        rule.onNodeWithText(today.plusDays(1).longVi()).assertIsDisplayed() // header of the half sheet
        day(today.plusDays(1)).performClick()
        settle()
        assertEquals(CalMode.DAY, vm.mode.value)
    }

    @Test fun theFirstDrawnCalendarAlreadyHasTodosAndMarks() {
        runBlocking {
            app.container.today.addTodo("Nộp bài Lý", today, null, null)
            app.container.today.setMark(today.plusDays(1), 2, "Sinh nhật Lan", false)
        }
        rule.mainClock.autoAdvance = false
        val vm = p37ViewModel(CalMode.MONTH)
        rule.setContent { NoteriTheme(dark = false) { CalendarScreen(vm, {}) } }
        var frames = 0
        // The first frame that shows any day cell must show the stored data too.
        while (rule.onAllNodesWithText("17").fetchSemanticsNodes().isEmpty()) {
            check(frames++ < 500) { "the calendar never appeared" }
            Thread.sleep(5); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); rule.mainClock.advanceTimeByFrame()
        }
        rule.onNodeWithText("Nộp bài Lý").assertExists()
        rule.onNodeWithText("Sinh nhật Lan").assertExists()
    }

    @Test fun anEventIsDraggedToAnotherDayAndTimeAndBack() {
        EditableCalendarProvider.events += FakeEvent(1, "Họp nhóm", millis(today, 10), millis(today, 11))
        val vm = show(p37ViewModel(CalMode.WEEK))
        val from = centerOf(rule.onNodeWithText("Họp nhóm"))
        val col = centerOf(day(today.plusDays(1))).x - centerOf(day(today)).x
        val hour = with(rule.density) { vn.noteri.core.design.CalendarDims.hourHeight.toPx() }
        drag(from, from + Offset(col, hour * 1.5f), release = false)
        rule.onNodeWithText("T5 17/12, 11:30 – 12:30").assertExists()
        root().performTouchInput { up() }
        settle()
        EditableCalendarProvider.events.single().let { assertEquals(millis(today.plusDays(1), 11, 30), it.begin); assertEquals(millis(today.plusDays(1), 12, 30), it.end) }
        rule.onNodeWithText("Hoàn tác").performClick()
        settle()
        assertEquals(millis(today, 10), EditableCalendarProvider.events.single().begin)
        assertNull(vm.undo.value)
    }

    @Test fun recurringAndReadOnlyEventsStayAndSayWhy() {
        EditableCalendarProvider.events += FakeEvent(1, "Giải tích", millis(today, 10), millis(today, 11), rrule = "FREQ=WEEKLY")
        EditableCalendarProvider.events += FakeEvent(2, "Lịch thi", millis(today, 12), millis(today, 13), access = 200)
        val vm = show(p37ViewModel(CalMode.DAY))
        for ((title, why) in listOf("Giải tích" to R.string.cal_refuse_recurring, "Lịch thi" to R.string.cal_refuse_read_only)) {
            val from = centerOf(rule.onNodeWithText(title))
            drag(from, from + Offset(0f, 200f))
            settle()
            assertEquals(why, vm.message.value)
            rule.runOnIdle { vm.clearMessage() }
        }
        assertEquals(listOf(millis(today, 10), millis(today, 12)), EditableCalendarProvider.events.map { it.begin })
        assertNull(vm.undo.value)
    }

    @Test fun aTodoIsDraggedToAnotherDayInTheMonth() {
        runBlocking { app.container.today.addTodo("Nộp bài Lý", today, 600, null) }
        show(p37ViewModel(CalMode.MONTH))
        drag(centerOf(rule.onNodeWithText("Nộp bài Lý", useUnmergedTree = true)), centerOf(day(today.plusDays(8))))
        settle()
        todos().single().let { assertEquals(today.plusDays(8).toString(), it.date); assertEquals(600, it.time) }
    }

    @Test fun holdingAtTheSideTurnsThePageAfter600Ms() {
        runBlocking { app.container.today.addTodo("Nộp bài Lý", today, null, null) }
        val vm = show(p37ViewModel(CalMode.MONTH))
        rule.mainClock.autoAdvance = false
        val from = centerOf(rule.onNodeWithText("Nộp bài Lý", useUnmergedTree = true))
        val edge = Offset(root().fetchSemanticsNode().size.width - 6f, from.y)
        drag(from, edge, release = false)
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() // the paused clock does not do it
        rule.mainClock.advanceTimeBy(500)
        assertEquals(12, vm.anchor.value.monthValue)
        rule.mainClock.advanceTimeBy(250)
        assertEquals(1, vm.anchor.value.monthValue)
        rule.mainClock.advanceTimeBy(400)
        root().performTouchInput { moveBy(Offset(-60f, 0f)); up() }
        rule.mainClock.autoAdvance = true
        settle()
        assertEquals("the to-do landed in January", "2027-01", todos().single().date!!.take(7))
    }

    @Test fun longPressOnAnEmptyHourDraftsAnEvent() {
        show(p37ViewModel(CalMode.DAY))
        val p = root().fetchSemanticsNode().boundsInRoot.center
        root().performTouchInput { down(p); advanceEventTime(700); move() }
        rule.waitForIdle()
        rule.onAllNodesWithText("T4 16/12, ", substring = true).assertCountEquals(1)
        root().performTouchInput { up() }
        settle()
        rule.onNodeWithText("Thêm sự kiện").assertExists()
    }

    @Test fun longPressOnADayOpensItsSheetAndNothingElse() {
        val vm = show(p37ViewModel(CalMode.WEEK))
        val p = centerOf(day(today.plusDays(1)))
        root().performTouchInput { down(p); advanceEventTime(700); up() }
        settle()
        rule.onNodeWithText("Ngày quan trọng").assertExists()
        assertEquals(CalMode.WEEK, vm.mode.value)
    }

    @Test fun theHourPositionIsKeptBetweenDaysAndViews() {
        val vm = show(p37ViewModel(CalMode.DAY))
        root().performTouchInput { down(center); repeat(10) { moveBy(Offset(0f, 30f), 16) }; advanceEventTime(200); up() }
        rule.waitForIdle()
        val before = rule.onNodeWithText("08:00").getBoundsInRoot().top
        rule.runOnIdle { vm.shift(1) }; rule.waitForIdle()
        assertEquals(before.value, rule.onNodeWithText("08:00").getBoundsInRoot().top.value, 1f)
    }

    /** Lịch swipes stay in Lịch, except from its header; both tabs are pages of one pager. */
    @Test fun onlyTheHeaderSwipesToTheLibrary() {
        val vm = p37ViewModel(CalMode.WEEK)
        val tabs = androidx.compose.foundation.pager.PagerState(currentPage = 1) { 2 }
        rule.setContent { NoteriTheme(dark = false) { vn.noteri.nav.home.HomeScreen({}, {}, library = {}, today = { CalendarScreen(vm, {}) }, pagerState = tabs) } }
        settle()
        fun swipe(y: Float) { root().performTouchInput { down(Offset(width * 0.2f, y)); repeat(6) { moveBy(Offset(width * 0.1f, 0f), 12) }; up() }; settle() }
        val h = root().fetchSemanticsNode().size.height
        swipe(h * 0.5f)
        assertEquals(1, tabs.currentPage); assertEquals(today.minusWeeks(1), vm.anchor.value)
        swipe(centerOf(rule.onNodeWithText("Thêm: “Kiểm tra Lý thứ 6 lúc 7h”…", useUnmergedTree = true)).y)
        assertEquals("the quick-add bar is not a tab swipe", 1, tabs.currentPage)
        swipe(centerOf(rule.onNodeWithText("Tuần 50")).y)
        assertEquals(0, tabs.currentPage)
    }

    @Test fun pinchingOutZoomsToTheDayUnderTheFingers() {
        val vm = show(p37ViewModel(CalMode.MONTH))
        val target = LocalDate.of(2026, 12, 9)
        val c = centerOf(day(target))
        root().performTouchInput {
            down(0, c - Offset(20f, 0f)); down(1, c + Offset(20f, 0f))
            for (i in 1..8) { updatePointerTo(0, c - Offset(20f + i * 8, 0f)); updatePointerTo(1, c + Offset(20f + i * 8, 0f)); move() }
            up(0); up(1)
        }
        settle()
        assertEquals(CalMode.WEEK, vm.mode.value); assertEquals(target, vm.anchor.value)
    }

    @Test fun midnightMovesTodayAndTheSelectionThatSatOnIt() {
        var now = LocalDateTime.of(2026, 12, 31, 23, 59)
        val vm = p37ViewModel(CalMode.DAY, now = { now })
        now = now.plusMinutes(2)
        vm.onResume()
        assertEquals(LocalDate.of(2027, 1, 1), vm.today.value); assertEquals(LocalDate.of(2027, 1, 1), vm.anchor.value)
        vm.select(LocalDate.of(2027, 1, 20)); now = now.plusDays(1); vm.rollOver()
        assertEquals("a chosen day stays chosen", LocalDate.of(2027, 1, 20), vm.anchor.value)
        assertTrue(vm.today.value == LocalDate.of(2027, 1, 2))
    }

    @Test fun deletingAnEventCanBeUndoneAndOnlyThenReachesTheDevice() {
        EditableCalendarProvider.events += FakeEvent(1, "Họp nhóm", millis(today, 10), millis(today, 11))
        val vm = show(p37ViewModel(CalMode.DAY))
        rule.onNodeWithText("Họp nhóm").performClick(); settle()
        rule.onNodeWithText("Xoá").performClick()
        rule.waitForIdle()
        assertEquals(1, EditableCalendarProvider.events.size)
        assertTrue(vm.events.value.values.all { it.isEmpty() })
        rule.runOnIdle { vm.clearUndo() }; settle()
        assertEquals(0, EditableCalendarProvider.events.size)
    }
}
