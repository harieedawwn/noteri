package vn.noteri

import android.content.Context
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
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
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.compose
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
import vn.noteri.feature.notes.NoteBrief
import vn.noteri.feature.notes.NoteLine
import vn.noteri.widget.AgendaData
import vn.noteri.widget.AgendaLine
import vn.noteri.widget.FolderData
import vn.noteri.widget.MiniData
import vn.noteri.widget.NoteriWidget
import vn.noteri.widget.PageData
import vn.noteri.widget.PageWidget
import vn.noteri.widget.StickyWidget
import vn.noteri.widget.StillWidget
import vn.noteri.widget.TimetableData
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
    /** A Wednesday in the middle of a month, so every widget has a past and a future to show. */
    private val day: LocalDate = LocalDate.of(2026, 10, 14)
    private val style = WidgetStyle()

    private fun at(n: Int) = day.plusDays(n.toLong())
    private val marks = listOf(DayMark(at(2).toString(), 0, null), DayMark(at(-3).toString(), 5, null), DayMark(at(-8).toString(), 1, null), DayMark(at(5).toString(), null, "Kiểm tra Lý", true), DayMark(at(10).toString(), 2, null), DayMark(at(-1).toString(), 1, null)).associateBy { it.date }
    private val labels = mapOf(
        at(0) to listOf("Học nhóm Toán", "Nộp bài Văn"), at(1) to listOf("Thể dục"), at(2) to listOf("Sinh nhật Lan", "Mua quà"), at(-1) to listOf("Ôn từ vựng"), at(-2) to listOf("Chào cờ", "Họp tổ"),
        at(3) to listOf("Dọn nhà"), at(4) to listOf("Về quê"), at(5) to listOf("Kiểm tra Lý"), at(-3) to listOf("Đá bóng"), at(-8) to listOf("Thi thử"), at(-6) to listOf("Khám răng"), at(-13) to listOf("Đổi lịch học"), at(8) to listOf("Nộp dự án Sinh"), at(10) to listOf("Hội trại"), at(13) to listOf("Thi nói"), at(16) to listOf("Halloween"),
    )
    private val sections = AgendaSections(
        listOf(AgendaLine(null, "Học nhóm Toán", "15:30", false, null), AgendaLine(null, "Câu lạc bộ tiếng Anh", "19:00", false, 0xFF3E8E88.toInt())),
        listOf(AgendaLine(1, "Nộp bài Văn", null, false, null), AgendaLine(2, "Ôn 20 từ vựng", null, true, null)),
        listOf(AgendaLine(3, "Trả sách thư viện", null, false, null, "12/10")),
    )
    private val slots = listOf(Triple("Toán", 7 * 60, 0), Triple("Vật lý", 8 * 60 + 45, 1), Triple("Ngữ văn", 9 * 60 + 45, 3), Triple("Tiếng Anh", 13 * 60, 4))
        .mapIndexed { i, (n, s, col) -> TimetableSlot(i.toLong(), day.dayOfWeek.value, s, s + 45, n, "Phòng ${201 + i}", col) }

    private val notes = listOf(
        NoteBrief("n1", listOf(NoteLine("Mua giấy A4 và bút chì 2B"), NoteLine("hỏi bìa cứng", false)), 5, 0), NoteBrief("n2", listOf(NoteLine("Công thức lượng giác cần thuộc: sin 2a, cos 2a, tan 2a")), 3, 0),
        NoteBrief("n3", listOf(NoteLine("Hỏi cô bài 7 trang 52")), 4, 0), NoteBrief("n4", listOf(NoteLine("Ý tưởng mở bài: con sông tuổi thơ")), 2, 0))
    private val todo = NoteBrief("n5", listOf(NoteLine("Chuẩn bị kiểm tra Lý"), NoteLine("Đề cương chương 3", true), NoteLine("Bài tập dao động", false), NoteLine("Máy tính, pin mới", false), NoteLine("Ngủ sớm", false)), 5, 0)

    private suspend fun views(k: WidgetKind, box: DpSize): RemoteViews {
        val month = YearMonth.from(day)
        suspend fun <D> of(w: NoteriWidget<D>, d: D, st: WidgetStyle = style) = StillWidget(w, NoteriWidget.Shown(st, WidgetPalette.of(w.paletteStyle(st)), d)).compose(ctx, size = box)
        return when (k) {
            WidgetKind.AGENDA -> of(AgendaWidget(), AgendaData(sections, day, 5))
            WidgetKind.COUNTDOWN -> of(CountdownWidget(), CountdownData(12, "Thi học kì 1", day.plusDays(12)))
            WidgetKind.FOLDER -> of(FolderWidget(), FolderData("f", "Hoá học 12", 1, FolderIcons.suggest("Hoá", 1).first().index))
            WidgetKind.QUICK -> of(QuickNoteWidget(), notes)
            WidgetKind.TIMETABLE -> of(TimetableWidget(), TimetableData(TimetableLines.of(slots, day, 9 * 60), 9 * 60, day))
            WidgetKind.MINI -> of(MiniCalendarWidget(), MiniData(day, WidgetGrid.month(month, day, marks, emptyMap(), 0, true, true), labels[day].orEmpty()))
            WidgetKind.WEEK -> of(WeekWidget(), WidgetGrid.week(day, day, marks, labels, true, true, 7))
            WidgetKind.MONTH -> of(MonthWidget(), MonthData(month, WidgetGrid.month(month, day, marks, labels, monday = true, attention = true, maxLabels = 7), listOf("Còn 5 ngày: Kiểm tra Lý")))
            WidgetKind.STICKY -> of(StickyWidget(), PageData(note = todo))
            WidgetKind.PAGE -> of(PageWidget(), PageData(page = lesson()), style.copy(bg = vn.noteri.widget.WidgetBg.PAPER))
        }
    }

    /** A page of physics: heading, a wave, a formula. */
    private fun lesson(): android.graphics.Bitmap {
        val w = vn.noteri.feature.editor.canvas.PageLayout.PAGE_W; val h = w / Paper().aspect
        // Short straight strokes: the off-device renderer fills one long curved stroke like a shape.
        fun wave(id: Long, argb: Int, amp: Float) = List(110) { n ->
            fun y(k: Int) = 300f + amp * kotlin.math.sin(k / 9f)
            vn.noteri.core.model.InkStroke(id + n, vn.noteri.core.model.InkTool.PEN, argb, 5f, floatArrayOf(60f + n * 4.3f, y(n), 0f, 60f + (n + 1) * 4.3f, y(n + 1), 0f))
        }
        fun text(id: Long, y: Float, s: String, size: Float, argb: Int) = vn.noteri.feature.editor.objects.TextBox(id, vn.noteri.feature.editor.objects.Frame(56f, y, 490f, size * 1.6f), s, argb, size)
        return vn.noteri.feature.editor.canvas.PageRenderer().renderBitmap(Paper(PaperStyle.LINED, colorIndex = 1), w, h,
            wave(100, 0xFF2F4FD0.toInt(), 52f) + wave(400, 0xFFC2412D.toInt(), 28f), 700, withPaper = true,
            objects = listOf(text(11, 70f, "Dao động điều hoà", 46f, 0xFF1E2433.toInt()), text(12, 430f, "x = A cos(ωt + φ)", 42f, 0xFFC2412D.toInt()), text(13, 520f, "Chu kì T = 2π / ω", 34f, 0xFF1E2433.toInt()), text(14, 590f, "Tần số f = 1 / T", 34f, 0xFF1E2433.toInt())))
    }

    /** [box] = the space the launcher gives, in dp. */
    @Composable private fun Real(k: WidgetKind, box: DpSize) = AndroidView({ c -> FrameLayout(c).also { it.addView(runBlocking { views(k, box) }.apply(c, it)) } }, Modifier.size(box))

    private fun board(name: String, dark: Boolean, plan: List<Triple<WidgetKind, Int, Int>>) {
        rule.setContent { NoteriTheme(dark = dark) {
            FlowRow(Modifier.fillMaxSize().background(if (dark) Color(0xFF2B3A4F) else Color(0xFFBFD4C8)).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((k, w, h) in plan) Real(k, DpSize(w.dp, h.dp))
            }
        } }
        rule.waitForIdle(); rule.onRoot().captureRoboImage("build/outputs/roborazzi/p41_w_$name.png")
    }

    /** Smallest cells, then what common phones give for 2×2 and 4×2. */
    private val small = listOf(
        Triple(WidgetKind.QUICK, 56, 56), Triple(WidgetKind.COUNTDOWN, 56, 56), Triple(WidgetKind.FOLDER, 56, 56), Triple(WidgetKind.FOLDER, 130, 56), Triple(WidgetKind.COUNTDOWN, 150, 56), Triple(WidgetKind.QUICK, 170, 56),
        Triple(WidgetKind.QUICK, 110, 110), Triple(WidgetKind.COUNTDOWN, 110, 110), Triple(WidgetKind.FOLDER, 110, 110), Triple(WidgetKind.AGENDA, 110, 110), Triple(WidgetKind.TIMETABLE, 110, 110), Triple(WidgetKind.MINI, 110, 110),
        Triple(WidgetKind.AGENDA, 160, 165), Triple(WidgetKind.TIMETABLE, 160, 165), Triple(WidgetKind.MINI, 160, 165), Triple(WidgetKind.STICKY, 160, 165), Triple(WidgetKind.WEEK, 335, 60), Triple(WidgetKind.WEEK, 335, 110),
    )
    private val large = listOf(
        Triple(WidgetKind.AGENDA, 335, 165), Triple(WidgetKind.TIMETABLE, 335, 165), Triple(WidgetKind.MINI, 335, 165), Triple(WidgetKind.WEEK, 335, 165), Triple(WidgetKind.QUICK, 335, 165), Triple(WidgetKind.MONTH, 335, 350),
        Triple(WidgetKind.COUNTDOWN, 160, 165), Triple(WidgetKind.FOLDER, 160, 165), Triple(WidgetKind.QUICK, 160, 215), Triple(WidgetKind.COUNTDOWN, 165, 80), Triple(WidgetKind.COUNTDOWN, 335, 90),
    )
    /** Pictures for the launcher's widget picker: res/drawable(-night)-nodpi/widget_pv_*.webp, made by tools/widget_previews.sh. */
    private val shown = mutableStateOf<Triple<WidgetKind, Int, Int>?>(null)
    private fun picker(night: Boolean) {
        rule.setContent { shown.value?.let { (k, w, h) -> androidx.compose.runtime.key(k) { Box(Modifier.testTag("pv")) { Real(k, DpSize(w.dp, h.dp)) } } } }
        val sizes = mapOf(WidgetKind.MONTH to (320 to 300), WidgetKind.COUNTDOWN to (160 to 160), WidgetKind.FOLDER to (160 to 160), WidgetKind.STICKY to (160 to 160), WidgetKind.PAGE to (150 to 200), WidgetKind.AGENDA to (160 to 160))
        for (k in WidgetKind.entries) {
            val (w, h) = sizes[k] ?: (320 to 150)
            shown.value = Triple(k, w, h); rule.waitForIdle()
            rule.onNodeWithTag("pv").captureRoboImage("build/outputs/roborazzi/pv_${k.name.lowercase()}${if (night) "_night" else ""}.png")
        }
    }
    @Test fun pickerDay() = picker(false)
    @Test @Config(qualifiers = "w360dp-h900dp-night-xxhdpi") fun pickerNight() = picker(true)
    @Test fun smallLight() = board("1_small", false, small)
    @Test @Config(qualifiers = "w360dp-h900dp-night-xxhdpi") fun smallDark() = board("2_small_dark", true, small)
    @Test @Config(qualifiers = "w360dp-h1700dp-xhdpi") fun largeLight() = board("3_large", false, large)
    @Test @Config(qualifiers = "w360dp-h1700dp-night-xhdpi") fun largeDark() = board("4_large_dark", true, large)
}
