package vn.noteri

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.Todo
import vn.noteri.widget.WidgetActions
import vn.noteri.widget.WidgetBg
import vn.noteri.widget.WidgetBitmapSize
import vn.noteri.widget.WidgetBorder
import vn.noteri.widget.WidgetData
import vn.noteri.widget.WidgetGrid
import vn.noteri.widget.WidgetPalette
import vn.noteri.widget.WidgetStyle
import vn.noteri.widget.WidgetStyleStore
import vn.noteri.widget.CalendarText
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class WidgetLogicTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")

    // --- style serialization ---
    @Test fun widgetTextCapsSystemFontScale() {
        assertEquals(1f, vn.noteri.widget.systemScaleCap(1f), 0f)
        assertEquals(1f, vn.noteri.widget.systemScaleCap(1.15f), 0f)
        // 9sp label at system scale 1.3 ends up 9 * 1.3 * cap = 9 * 1.15
        assertEquals(1.15f, 1.3f * vn.noteri.widget.systemScaleCap(1.3f), 1e-4f)
    }

    @Test fun styleRoundTrips() {
        val s = WidgetStyle("doc-1", 3, 60, WidgetBorder.THICK, 0xFF3E8E8A.toInt(), 30, WidgetBg.PAPER, 1.2f, 0xFFC8643F.toInt(), false)
        assertEquals(s, WidgetStyle.decode(WidgetStyle.encode(s)))
    }

    @Test fun styleClampsAndSurvivesGarbage() {
        val wild = WidgetStyle(bgOpacity = 400, corner = -9, textScale = 9f, page = -2)
        val d = WidgetStyle.decode(WidgetStyle.encode(wild))
        assertEquals(100, d.bgOpacity); assertEquals(0, d.corner); assertEquals(1.4f, d.textScale, 0f); assertEquals(0, d.page)
        assertEquals(WidgetStyle(), WidgetStyle.decode("{ not json"))
        assertEquals(WidgetStyle(), WidgetStyle.decode(null))
        assertEquals("x", WidgetStyle.decode("""{"contentId":"x","futureField":1}""").contentId)
    }

    @Test fun opacityOnlyChangesBackgroundAlpha() {
        val p = WidgetPalette.of(WidgetStyle(bg = WidgetBg.SYSTEM, bgOpacity = 40))
        assertEquals(0.4f, p.bgDay.alpha, 0.001f)
        assertEquals(1f, p.textDay.alpha, 0f)
        assertEquals(0f, WidgetPalette.of(WidgetStyle(bg = WidgetBg.TRANSPARENT)).bgDay.alpha, 0f)
    }

    @Test fun storePersistsStylePerWidgetAndDeletes() = runBlocking {
        val store = WidgetStyleStore(ApplicationProvider.getApplicationContext())
        store.set(7, WidgetStyle(contentId = "a", corner = 12)); store.set(8, WidgetStyle(contentId = "b"))
        assertEquals("a", store.get(7).contentId); assertEquals("b", store.get(8).contentId)
        store.setMonthOffset(7, 2); assertEquals(2, store.monthOffset(7))
        store.delete(7)
        assertFalse(store.has(7)); assertEquals(0, store.monthOffset(7)); assertTrue(store.has(8))
        store.setPending("PAGE", "doc-9", 4); assertEquals("doc-9" to 4, store.takePending("PAGE")); assertEquals(null, store.takePending("PAGE"))
    }

    // --- month / week grid ---
    @Test fun monthGridStartsMondayWithFiveOrSixRows() {
        val today = LocalDate.of(2026, 12, 1)
        val dec = WidgetGrid.month(YearMonth.of(2026, 12), today, emptyMap(), emptyMap())
        assertEquals(5, dec.size); assertTrue(dec.all { it.size == 7 })
        assertEquals(java.time.DayOfWeek.MONDAY, dec[0][0].date.dayOfWeek)
        assertTrue(dec.flatten().first { it.date == today }.isToday)
        assertFalse(dec[0][0].inMonth) // Mon 30 Nov
        assertEquals(6, WidgetGrid.month(YearMonth.of(2026, 8), today, emptyMap(), emptyMap()).size) // Aug 2026 starts on Saturday
    }

    @Test fun cellsCarryColourAndAtMostTwoLabels() {
        val d = LocalDate.of(2026, 12, 3)
        val grid = WidgetGrid.month(YearMonth.of(2026, 12), d, mapOf("2026-12-03" to DayMark("2026-12-03", 2, null)), mapOf(d to listOf("a", "b", "c")))
        val cell = grid.flatten().first { it.date == d }
        assertEquals(2, cell.color); assertEquals(listOf("a", "b"), cell.labels)
        assertEquals(1, WidgetGrid.week(d, d, emptyMap(), mapOf(d to listOf("a", "b"))).first { it.date == d }.labels.size)
    }

    @Test fun weekHasSevenDaysMondayFirstAndMonthShifts() {
        val w = WidgetGrid.week(LocalDate.of(2026, 12, 6), LocalDate.of(2026, 12, 6), emptyMap(), emptyMap())
        assertEquals(LocalDate.of(2026, 11, 30), w.first().date); assertEquals(LocalDate.of(2026, 12, 6), w.last().date)
        assertEquals(YearMonth.of(2027, 1), WidgetGrid.shown(LocalDate.of(2026, 12, 31), 1))
        assertEquals("Tháng 2, 2027", CalendarText.monthTitle(YearMonth.of(2027, 2)))
        assertEquals(listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN"), CalendarText.weekdayShort())
    }

    @Test fun labelsListEventsThenOpenTodos() {
        val d = LocalDate.of(2026, 12, 3)
        val ev = AgendaItem(1, "Họp nhóm", 0, 1, false, null, 0, false)
        val todos = listOf(Todo(1, d.toString(), null, null, "Nộp bài", sort = 1), Todo(2, d.toString(), null, null, "Xong rồi", done = true, sort = 2))
        val l = WidgetData.labels(mapOf(d to listOf(ev)), todos, listOf(d, d.plusDays(1)))
        assertEquals(listOf("Họp nhóm", "Nộp bài"), l[d]); assertFalse(l.containsKey(d.plusDays(1)))
    }

    @Test fun agendaPutsDoneTodosLastAndSkipsOtherDays() {
        val today = LocalDate.of(2026, 12, 3)
        val todos = listOf(Todo(1, today.toString(), null, null, "A", done = true), Todo(2, today.toString(), 540, null, "B"), Todo(3, "2026-12-09", null, null, "Khác ngày"), Todo(4, null, null, null, "Không hạn"))
        val lines = WidgetData.agenda(emptyList(), todos, today, zone)
        assertEquals(listOf("B", "Không hạn", "A"), lines.map { it.text }); assertEquals("9:00", lines[0].time)
    }

    // --- bitmap sizing ---
    @Test fun bitmapFitsBoxKeepsAspectAndRespectsBudget() {
        val a4 = 210f / 297f
        val s = WidgetBitmapSize.fit(600, 400, a4, Long.MAX_VALUE)
        assertEquals(400, s.h); assertEquals(Math.round(400 * a4), s.w)
        val big = WidgetBitmapSize.fit(4000, 4000, a4, 1_000_000)
        assertTrue(big.w.toLong() * big.h <= 1_000_000)
        assertEquals(a4, big.w.toFloat() / big.h, 0.01f)
        assertEquals(WidgetBitmapSize.Size(1, 1), WidgetBitmapSize.fit(0, 100, a4, 10))
        assertEquals(1080L * 2400 * 3 / 2 / 3, WidgetBitmapSize.budget(1080, 2400, 3))
    }

    // --- callbacks update data ---
    @Test fun toggleTodoCallbackFlipsDoneAndShiftMonthMovesOffset() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>() as App
        val c = app.container
        val id = c.today.addTodo("Nộp báo cáo", LocalDate.now(), null, null)!!
        WidgetActions.toggleTodo(c, id)
        assertTrue(c.db.todos().get(id)!!.done)
        WidgetActions.toggleTodo(c, id)
        assertFalse(c.db.todos().get(id)!!.done)
        WidgetActions.shiftMonth(c.widgetStyles, 99, 1); WidgetActions.shiftMonth(c.widgetStyles, 99, 1); WidgetActions.shiftMonth(c.widgetStyles, 99, -1)
        assertEquals(1, c.widgetStyles.monthOffset(99))
    }
}
