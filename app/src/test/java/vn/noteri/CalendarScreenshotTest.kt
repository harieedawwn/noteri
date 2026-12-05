package vn.noteri

import android.Manifest
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.feature.calendar.CalMode
import vn.noteri.feature.calendar.CalendarScreen
import vn.noteri.feature.calendar.CalendarViewModel
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Serves two timed events, one all-day and one multi-day event for any Instances query. */
class FakeCalendarProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor {
        val cols = arrayOf("event_id", "title", "begin", "end", "allDay", "eventLocation", "calendar_color", "rrule")
        val c = MatrixCursor(cols)
        val day = LocalDate.now()
        val zone = ZoneId.systemDefault()
        fun at(h: Int, m: Int = 0) = day.atStartOfDay(zone).plusHours(h.toLong()).plusMinutes(m.toLong()).toInstant().toEpochMilli()
        val utc = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        c.addRow(arrayOf<Any?>(1L, "Ngày hội việc làm khoa Công nghệ thông tin", utc, utc + 86_400_000L, 1, null, 0xFF2E7D5B.toInt(), null))
        c.addRow(arrayOf<Any?>(2L, "Giải tích 1 — Đạo hàm riêng", at(7, 30), at(9), 0, "Phòng A2.301, Nhà A2, Cơ sở Cầu Giấy", 0xFF3E8E8A.toInt(), "FREQ=WEEKLY"))
        c.addRow(arrayOf<Any?>(3L, "Họp nhóm đồ án tốt nghiệp", at(14), at(15, 30), 0, null, 0xFFC8643F.toInt(), null))
        c.addRow(arrayOf<Any?>(4L, "Họp lớp cuối kỳ", at(14, 30), at(16), 0, null, 0xFF7A4BC2.toInt(), null))
        val later = day.plusDays(2).atStartOfDay(zone)
        for (i in 0 until 5) {
            val b = later.plusHours(8L + i).toInstant().toEpochMilli()
            c.addRow(arrayOf<Any?>(10L + i, "Seminar chuyên đề số ${i + 1}: Học máy ứng dụng", b, b + 3_000_000L, 0, null, 0xFF2E7D5B.toInt(), null))
        }
        return c
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, v: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class CalendarScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun vm(mode: CalMode, compact: Boolean): CalendarViewModel {
        val app = ApplicationProvider.getApplicationContext<App>()
        shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        Robolectric.setupContentProvider(FakeCalendarProvider::class.java, "com.android.calendar")
        val c = app.container
        runBlocking {
            val today = LocalDate.now()
            val titles = listOf("Nộp báo cáo thực hành Vật lý đại cương — nhóm 4", "Mua sách Giải tích", "Gọi điện cho cô Nguyễn Thị Ánh về lịch seminar", "Ôn tập\nchương 3 và 4")
            repeat(120) { i -> c.today.addTodo("${titles[i % titles.size]} #$i", today.plusDays((i % 3).toLong()), if (i % 5 == 0) 8 * 60 + i else null, if (i == 0) 10 else null) }
            c.today.setMark(today.plusDays(1), 0, "Hạn nộp đồ án", important = false)
            c.today.setMark(today.plusDays(12), 6, "Kiểm tra Lý", important = true)
            c.today.setMark(today.plusDays(4), 3, null, false)
            c.today.setMark(today.minusDays(1), 8, "Thi giữa kỳ Triết học Mác – Lênin", false)
            c.today.setMark(today.plusDays(6), 5, "Sinh nhật", false)
            c.today.saveSlot(TimetableSlot(weekday = today.dayOfWeek.value, start = 9 * 60 + 30, end = 11 * 60, subject = "Cơ sở dữ liệu nâng cao", room = "B1.204", colorIndex = 4))
        }
        return CalendarViewModel(c).also { it.setMode(mode); it.setCompact(compact) }
    }

    private fun shot(name: String, mode: CalMode, compact: Boolean, dark: Boolean, fontScale: Float = 1.3f) {
        val vm = vm(mode, compact)
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                NoteriTheme(dark = dark) { Box(Modifier.fillMaxSize()) { CalendarScreen(vm, {}) } }
            }
        }
        rule.waitForIdle(); Thread.sleep(800); rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun monthFullLight() = shot("cal-month-light", CalMode.MONTH, false, dark = false)
    @Test fun monthFullDark() = shot("cal-month-dark", CalMode.MONTH, false, dark = true, fontScale = 1f)
    @Test fun monthCompactLight() = shot("cal-compact-light", CalMode.MONTH, true, dark = false)
    @Test fun monthCompactDark() = shot("cal-compact-dark", CalMode.MONTH, true, dark = true, fontScale = 1f)
    @Test fun weekLight() = shot("cal-week-light", CalMode.WEEK, false, dark = false)
    @Test fun weekDark() = shot("cal-week-dark", CalMode.WEEK, false, dark = true, fontScale = 1f)
    @Test fun dayLight() = shot("cal-day-light", CalMode.DAY, false, dark = false)
    @Test fun dayDark() = shot("cal-day-dark", CalMode.DAY, false, dark = true, fontScale = 1f)
}
