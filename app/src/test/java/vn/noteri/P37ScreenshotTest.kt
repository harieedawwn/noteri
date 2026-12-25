package vn.noteri

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.calendar.CalMode
import vn.noteri.feature.calendar.CalendarScreen
import vn.noteri.feature.today.longVi
import java.time.ZoneOffset

private const val PHONE = "w360dp-h800dp-port-xhdpi"
private const val TABLET = "w1280dp-h800dp-land-mdpi"

/** P37 looks: five events on one day, 60-character titles, light and dark, small phone and tablet. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE)
class P37ScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private val today = P37_TODAY

    private fun seed() {
        val e = EditableCalendarProvider.events
        e.clear()
        val colors = listOf(0xFF3E8E8A, 0xFFC8643F, 0xFF7A4BC2, 0xFF2E7D5B, 0xFFB93B28).map { it.toInt() }
        val titles = listOf("Giải tích 1: đạo hàm riêng, vi phân toàn phần và ứng dụng ôn", "Thực hành Vật lý đại cương: giao thoa ánh sáng, nhóm 4 phòng", "Họp nhóm đồ án tốt nghiệp với cô Nguyễn Thị Ánh ở thư viện", "Seminar Học máy: mạng nơ-ron tích chập và nhận dạng chữ viết", "Câu lạc bộ Tiếng Anh: thuyết trình về biến đổi khí hậu, tầng 5")
        listOf(8 to 90, 9 to 60, 10 to 120, 13 to 50, 13 to 90).forEachIndexed { i, (h, min) ->
            e += FakeEvent(1L + i, titles[i], millis(today, h), millis(today, h) + min * 60_000L, color = colors[i], rrule = if (i == 0) "FREQ=WEEKLY" else null)
        }
        val utc = today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        e += FakeEvent(20, "Ngày hội việc làm khoa Công nghệ thông tin, Đại học Quốc gia", utc, utc + 2 * 86_400_000L, allDay = true, color = colors[3])
        e += FakeEvent(21, "Kiểm tra Lý", millis(today.minusDays(2), 7), millis(today.minusDays(2), 8), color = colors[4])
        runBlocking {
            val t = ApplicationProvider.getApplicationContext<App>().container.today
            t.addTodo("Nộp báo cáo thực hành Vật lý đại cương, nhóm 4, trước 17 giờ", today, 12 * 60, 10)
            t.addTodo("Mua sách Giải tích", today.plusDays(2), null, null)
            t.addTodo("Ôn chương 3 và 4", today, null, null)
            t.setMark(today.plusDays(12), 6, "Thi cuối kỳ Vật lý", true)
            t.setMark(today.plusDays(4), 3, null, false)
            t.setMark(today.minusDays(5), 5, "Sinh nhật Lan", false)
            t.saveSlot(TimetableSlot(weekday = today.plusDays(1).dayOfWeek.value, start = 9 * 60 + 30, end = 11 * 60, subject = "Cơ sở dữ liệu nâng cao", room = "B1.204", colorIndex = 4))
        }
    }

    private fun shot(name: String, mode: CalMode, dark: Boolean = false, compact: Boolean = false, after: () -> Unit = {}) {
        val vm = p37ViewModel(mode, compact)
        seed()
        rule.setContent { NoteriTheme(dark = dark) { Box(Modifier.fillMaxSize()) { CalendarScreen(vm, {}) } } }
        settle()
        after()
        captureScreenRoboImage("build/outputs/roborazzi/$name.png")
    }

    private fun settle() { repeat(4) { rule.waitForIdle(); Thread.sleep(150) }; rule.waitForIdle() }
    private fun tap(d: java.time.LocalDate) { rule.onNodeWithContentDescription(d.longVi(), substring = true).performClick(); settle() }
    private fun hold(text: String, by: Offset) {
        val from = rule.onNodeWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center
        rule.onAllNodes(isRoot()).onFirst().performTouchInput { down(from); advanceEventTime(700); for (i in 1..8) moveTo(from + by * (i / 8f), 16) }
        rule.waitForIdle()
    }

    @Test fun month() = shot("p37_month_light", CalMode.MONTH)
    @Test fun monthDark() = shot("p37_month_dark", CalMode.MONTH, dark = true)
    @Test fun week() = shot("p37_week_light", CalMode.WEEK)
    @Test fun weekDark() = shot("p37_week_dark", CalMode.WEEK, dark = true)
    @Test fun day() = shot("p37_day_light", CalMode.DAY)
    @Test fun dayDark() = shot("p37_day_dark", CalMode.DAY, dark = true)
    @Test fun compactMonth() = shot("p37_compact_light", CalMode.MONTH, compact = true)
    @Test fun peek() = shot("p37_peek_light", CalMode.MONTH) { tap(today.plusDays(14)) }
    @Test fun peekLastWeekDark() = shot("p37_peek_week_dark", CalMode.WEEK, dark = true) { tap(today.plusDays(1)) }
    @Test fun dragInWeek() = shot("p37_drag_week", CalMode.WEEK) { hold("Họp nhóm", Offset(160f, 90f)) }
    @Test fun dragInMonth() = shot("p37_drag_month", CalMode.MONTH, dark = true) { hold("Mua sách", Offset(-160f, 200f)) }
    @Test fun swipeHalf() = shot("p37_swipe_day", CalMode.DAY) {
        rule.onAllNodes(isRoot()).onFirst().performTouchInput { down(center); repeat(8) { moveBy(Offset(-width / 18f, 0f), 16) } }; rule.waitForIdle()
    }
    @Test @Config(qualifiers = TABLET) fun tabletMonth() = shot("p37_tab_month_light", CalMode.MONTH)
    @Test @Config(qualifiers = TABLET) fun tabletWeek() = shot("p37_tab_week_dark", CalMode.WEEK, dark = true)
    @Test @Config(qualifiers = TABLET) fun tabletDay() = shot("p37_tab_day_light", CalMode.DAY)
    @Test @Config(qualifiers = TABLET) fun tabletPeek() = shot("p37_tab_peek_dark", CalMode.MONTH, dark = true) { tap(today) }
}
