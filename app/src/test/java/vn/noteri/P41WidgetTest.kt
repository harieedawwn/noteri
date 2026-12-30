package vn.noteri

import android.content.Context
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.GlanceId
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.design.FolderIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.widget.AgendaLine
import vn.noteri.widget.AgendaSections
import vn.noteri.widget.AgendaWidget
import vn.noteri.widget.CountdownData
import vn.noteri.widget.CountdownWidget
import vn.noteri.widget.FolderWidget
import vn.noteri.widget.MiniCalendarWidget
import vn.noteri.widget.MonthData
import vn.noteri.widget.MonthWidget
import vn.noteri.widget.QuickNoteWidget
import vn.noteri.widget.TimetableLines
import vn.noteri.widget.TimetableWidget
import vn.noteri.widget.WeekWidget
import vn.noteri.widget.WidgetGrid
import vn.noteri.widget.WidgetKind
import vn.noteri.widget.WidgetPalette
import vn.noteri.widget.WidgetStyle
import java.time.LocalDate
import java.time.YearMonth

/** The real Glance widgets, turned into RemoteViews and drawn: what the launcher shows, not the Compose copy. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class, ExperimentalLayoutApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h900dp-xxhdpi")
class P41WidgetTest {
    @get:Rule val rule = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val day: LocalDate = LocalDate.now()
    private val style = WidgetStyle()
    private val pal = WidgetPalette.of(style)
    private val clear = style.copy(bg = vn.noteri.widget.WidgetBg.TRANSPARENT)

    private class Probe(val at: DpSize, val body: @Composable () -> Unit) : GlanceAppWidget() {
        override val sizeMode = SizeMode.Responsive(setOf(at))
        override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { body() }
    }

    private val marks = listOf(DayMark(day.plusDays(2).toString(), 1, null), DayMark(day.minusDays(3).toString(), 4, null), DayMark(day.plusDays(5).toString(), 0, "Kiểm tra Lý", true)).associateBy { it.date }
    private val labels = mapOf(
        day to listOf("Học nhóm Toán", "Nộp bài Văn"), day.plusDays(1) to listOf("Thể dục"), day.plusDays(2) to listOf("Sinh nhật Lan"),
        day.minusDays(1) to listOf("Ôn từ vựng"), day.plusDays(5) to listOf("Kiểm tra Lý"),
    )
    private val sections = AgendaSections(
        listOf(AgendaLine(null, "Học nhóm Toán", "15:30", false, null), AgendaLine(null, "Câu lạc bộ tiếng Anh", "19:00", false, 0xFF3E8E88.toInt())),
        listOf(AgendaLine(1, "Nộp bài Văn", null, false, null), AgendaLine(2, "Ôn 20 từ vựng", null, true, null)),
        listOf(AgendaLine(3, "Trả sách thư viện", null, false, null, "28/12")),
    )
    private val slots = listOf(Triple("Toán", 7 * 60, 0), Triple("Vật lý", 8 * 60 + 45, 1), Triple("Ngữ văn", 9 * 60 + 45, 3), Triple("Tiếng Anh", 13 * 60, 4))
        .mapIndexed { i, (n, s, col) -> TimetableSlot(i.toLong(), day.dayOfWeek.value, s, s + 45, n, "Phòng ${201 + i}", col) }

    @Composable private fun Body(k: WidgetKind) {
        val month = YearMonth.from(day)
        when (k) {
            WidgetKind.AGENDA -> AgendaWidget().Content(ctx, style, pal, sections)
            WidgetKind.COUNTDOWN -> CountdownWidget().Content(ctx, 1, style, pal, CountdownData(12, "Thi học kì 1", day.plusDays(12)))
            WidgetKind.FOLDER -> FolderWidget().Content(ctx, 1, clear, WidgetPalette.of(clear), FolderWidget.Info("f", "Hoá học 12", 1, FolderIcons.suggest("Hoá", 1).first().index))
            WidgetKind.QUICK -> QuickNoteWidget().Content(ctx, style, pal, null, null)
            WidgetKind.TIMETABLE -> TimetableWidget().Content(ctx, style, pal, TimetableLines.of(slots, day, 9 * 60), 9 * 60)
            WidgetKind.MINI -> MiniCalendarWidget().Content(ctx, style, pal, day, WidgetGrid.month(month, day, marks, emptyMap(), 0, true, true))
            WidgetKind.WEEK -> WeekWidget().Content(ctx, style, pal, WidgetGrid.week(day, day, marks, labels, true, true, 6))
            WidgetKind.MONTH -> MonthWidget().Content(ctx, style, pal, MonthData(month, WidgetGrid.month(month, day, marks, labels, monday = true, attention = true, maxLabels = 8), emptyList()))
            WidgetKind.PAGE, WidgetKind.STICKY -> Unit
        }
    }

    /** [cell] = the breakpoint Glance lays out for; [box] = the space the launcher gives it. */
    @Composable private fun Real(k: WidgetKind, cell: DpSize, box: DpSize = cell) = AndroidView({ c ->
        val views = runBlocking { Probe(cell) { Body(k) }.compose(ctx, size = cell) }
        FrameLayout(c).also { it.addView(views.apply(c, it)) }
    }, Modifier.size(box))

    private fun board(name: String, dark: Boolean, plan: List<Triple<WidgetKind, Int, Int>>) {
        rule.setContent { NoteriTheme(dark = dark) {
            FlowRow(Modifier.fillMaxSize().background(if (dark) Color(0xFF2B3A4F) else Color(0xFFBFD4C8)).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((k, c, r) in plan) Real(k, vn.noteri.widget.cellSize(c, r))
            }
        } }
        rule.waitForIdle(); rule.onRoot().captureRoboImage("build/outputs/roborazzi/p41_w_$name.png")
    }

    private val small = listOf(
        Triple(WidgetKind.QUICK, 1, 1), Triple(WidgetKind.COUNTDOWN, 1, 1), Triple(WidgetKind.FOLDER, 1, 1), Triple(WidgetKind.QUICK, 2, 1), Triple(WidgetKind.COUNTDOWN, 2, 1), Triple(WidgetKind.FOLDER, 2, 1),
        Triple(WidgetKind.QUICK, 2, 2), Triple(WidgetKind.COUNTDOWN, 2, 2), Triple(WidgetKind.FOLDER, 2, 2), Triple(WidgetKind.AGENDA, 2, 2), Triple(WidgetKind.TIMETABLE, 2, 2), Triple(WidgetKind.MINI, 2, 2),
        Triple(WidgetKind.MINI, 4, 2), Triple(WidgetKind.WEEK, 4, 1), Triple(WidgetKind.WEEK, 4, 2),
    )
    private val large = listOf(
        Triple(WidgetKind.AGENDA, 4, 3), Triple(WidgetKind.TIMETABLE, 4, 3), Triple(WidgetKind.MONTH, 4, 4), Triple(WidgetKind.QUICK, 4, 2), Triple(WidgetKind.FOLDER, 3, 3), Triple(WidgetKind.COUNTDOWN, 4, 2),
    )
    @Test fun smallLight() = board("1_small", false, small)
    @Test @Config(qualifiers = "w360dp-h900dp-night-xxhdpi") fun smallDark() = board("2_small_dark", true, small)
    @Test @Config(qualifiers = "w360dp-h1300dp-xhdpi") fun largeLight() = board("3_large", false, large)
    @Test @Config(qualifiers = "w360dp-h1300dp-night-xhdpi") fun largeDark() = board("4_large_dark", true, large)
}
