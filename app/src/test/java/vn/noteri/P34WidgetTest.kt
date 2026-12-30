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
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** P34 (widgets v3): breakpoints, urgency, agenda sections, week labels and the launcher XML. */
class P34WidgetTest {
    private val today = LocalDate.of(2026, 12, 5)
    private val res = File("src/main/res")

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

    @Test fun theUsersColourAlwaysWins() {
        val blue = Color.Blue
        fun cell(color: Int?, heat: Heat) = DayCell(today, true, false, color, emptyList(), heat)
        for (h in Heat.entries) assertEquals("orange stays orange, $h", vn.noteri.core.design.DayColors.all[4], vn.noteri.widget.dayFill(cell(4, h), blue))
        assertEquals(Heat.MEDIUM.alpha, vn.noteri.widget.dayFill(cell(null, Heat.MEDIUM), blue)!!.alpha, 0.01f)
        assertEquals(null, vn.noteri.widget.dayFill(cell(null, Heat.NONE), blue))
    }

    /** Glance drops the children of a row or column after the tenth without a word: the week once lost its weekend that way. */
    @Test fun timetableShowsWhatIsLeftOfTheDay() {
        val slots = (0 until 8).map { vn.noteri.core.data.today.TimetableSlot(it.toLong(), today.dayOfWeek.value, 420 + it * 50, 465 + it * 50, "Tiết ${it + 1}", null, 0) }
        val lines = vn.noteri.widget.TimetableLines.of(slots, today, 420 + 3 * 50 + 5)
        assertEquals(listOf("Tiết 4", "Tiết 5", "Tiết 6"), vn.noteri.widget.TimetableLines.visible(lines, 575, 3).map { it.slot.subject })
        assertEquals(8, vn.noteri.widget.TimetableLines.visible(lines, 575, 9).size)
        assertEquals("a long day that is over still fills the box", 3, vn.noteri.widget.TimetableLines.visible(lines, 1200, 3).size)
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

}