package vn.noteri

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.Todo
import vn.noteri.widget.DayCell
import vn.noteri.widget.Heat
import vn.noteri.widget.Urgency
import vn.noteri.widget.WidgetData
import vn.noteri.widget.WidgetGrid
import vn.noteri.widget.WidgetKind
import vn.noteri.widget.cellSize
import vn.noteri.widget.cols
import vn.noteri.widget.grow
import vn.noteri.widget.heatFill
import vn.noteri.widget.rows
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** P34 (widgets v3): breakpoints, urgency, agenda sections, week labels and the launcher XML. */
class P34WidgetTest {
    private val today = LocalDate.of(2026, 12, 5)
    private val res = File("src/main/res")

    @Test fun launcherCellsRoundTrip() {
        for (c in 1..5) for (r in 1..5) {
            val s = cellSize(c, r)
            assertEquals(c, s.cols); assertEquals(r, s.rows)
        }
    }

    @Test fun textGrowsWithTheBoxButIsCapped() {
        assertEquals(1f, cellSize(2, 2).grow(110f, 110f), 0.001f)
        assertTrue(cellSize(4, 4).grow(110f, 110f) > 1f)
        assertEquals(1.6f, cellSize(5, 5).grow(40f, 40f), 0.001f)
        assertEquals(1f, cellSize(1, 1).grow(110f, 110f), 0.001f)
    }

    @Test fun urgencyByDays() {
        assertEquals(Urgency.PAST, Urgency.of(-1))
        assertEquals(Urgency.NEAR, Urgency.of(0)); assertEquals(Urgency.NEAR, Urgency.of(3))
        assertEquals(Urgency.SOON, Urgency.of(4)); assertEquals(Urgency.SOON, Urgency.of(14))
        assertEquals(Urgency.FAR, Urgency.of(15))
        assertTrue(Urgency.fill(1) > Urgency.fill(20)); assertEquals(0f, Urgency.fill(-3), 0f)
        assertTrue(Urgency.fill(400) > 0f && Urgency.fill(0) == 1f)
    }

    @Test fun agendaSplitsEventsTodosAndOverdue() {
        val todos = listOf(
            Todo(1, today.toString(), 9 * 60, null, "Nộp bài"), Todo(2, null, null, null, "Mua giấy"),
            Todo(3, today.minusDays(2).toString(), null, null, "Đóng học phí"), Todo(4, today.minusDays(9).toString(), null, null, "Trả sách"),
            Todo(5, today.minusDays(3).toString(), null, null, "Đã xong", done = true), Todo(6, today.plusDays(1).toString(), null, null, "Ngày mai"),
        )
        val s = WidgetData.sections(emptyList(), todos, today, ZoneId.of("Asia/Ho_Chi_Minh"))
        assertEquals(listOf("Nộp bài", "Mua giấy"), s.todos.map { it.text })
        assertEquals(listOf("Trả sách", "Đóng học phí"), s.overdue.map { it.text })
        assertEquals("26/11", s.overdue.first().overdue)
        assertTrue(s.events.isEmpty() && !s.isEmpty)
        assertTrue(WidgetData.sections(emptyList(), emptyList(), today).isEmpty)
    }

    @Test fun weekKeepsUpToTheAskedLabels() {
        val labels = mapOf(today to listOf("a", "b", "c", "d"))
        assertEquals(1, WidgetGrid.week(today, today, emptyMap(), labels).first { it.date == today }.labels.size)
        assertEquals(3, WidgetGrid.week(today, today, emptyMap(), labels, maxLabels = 3).first { it.date == today }.labels.size)
    }

    @Test fun weekHonoursAttention() {
        val d = today.plusDays(1)
        val marks = mapOf(d.toString() to DayMark(d.toString(), null, "Thi", true))
        assertEquals(Heat.FULL, WidgetGrid.week(today, today, marks, emptyMap(), attention = true).first { it.date == d }.heat)
        assertEquals(Heat.NONE, WidgetGrid.week(today, today, marks, emptyMap(), attention = false).first { it.date == d }.heat)
    }

    @Test fun heatFillIsTheDayColourAtTheHeatAlpha() {
        val cell = DayCell(today, true, false, null, emptyList(), Heat.MEDIUM)
        val f = heatFill(cell, null, Color.Blue)!!
        assertEquals(Heat.MEDIUM.alpha, f.alpha, 0.01f)
        assertEquals(Color.Red, heatFill(DayCell(today, true, false, null, emptyList()), Color.Red, Color.Blue))
        assertEquals(null, heatFill(DayCell(today, true, false, null, emptyList()), null, Color.Blue))
    }

    @Test fun noWidgetCapsItsResize() {
        val infos = File(res, "xml").listFiles { f -> f.name.matches(Regex("widget_.*_info\\.xml")) }!!
        assertEquals(WidgetKind.entries.size, infos.size)
        for (f in infos) {
            val t = f.readText()
            assertFalse("${f.name} caps resize", t.contains("maxResizeWidth") || t.contains("maxResizeHeight"))
            assertTrue(t.contains("horizontal|vertical"))
        }
    }

    @Test fun everyPickerPreviewIsItsOwnLayout() {
        val files = File(res, "layout").listFiles { f -> f.name.startsWith("widget_preview_") }!!
        assertEquals(WidgetKind.entries.size, files.size)
        val bodies = files.map { it.readText() }
        assertEquals("previews must differ", bodies.size, bodies.toSet().size)
        for (t in bodies) assertFalse("RemoteViews cannot inflate a plain View", Regex("<View[\\s/>]").containsMatchIn(t))
    }

    @Test fun glanceWidgetsUseResponsiveSizes() {
        val src = File("src/main/java/vn/noteri/widget")
        for (f in listOf("Agenda", "Countdown", "Folder", "MiniCalendar", "Month", "QuickNote", "Timetable", "Week")) {
            val t = File(src, "${f}Widget.kt").readText()
            assertTrue("$f reads its size", t.contains("responsive(") && t.contains("LocalSize.current"))
        }
        assertNotNull(File(src, "PageWidget.kt").readText().takeIf { it.contains("SizeMode.Exact") })
    }
}
