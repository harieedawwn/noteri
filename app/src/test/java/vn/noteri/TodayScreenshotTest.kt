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
import vn.noteri.core.data.today.CardType
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.today.TodayScreen
import vn.noteri.feature.today.TodayViewModel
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
        return c
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, v: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h1500dp-xxhdpi")
class TodayScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun vm(grant: Boolean): TodayViewModel {
        val app = ApplicationProvider.getApplicationContext<App>()
        if (grant) shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        Robolectric.setupContentProvider(FakeCalendarProvider::class.java, "com.android.calendar")
        val c = app.container
        runBlocking {
            val today = LocalDate.now()
            val titles = listOf("Nộp báo cáo thực hành Vật lý đại cương — nhóm 4", "Mua sách Giải tích", "Gọi điện cho cô Nguyễn Thị Ánh về lịch seminar", "Ôn tập\nchương 3 và 4")
            repeat(120) { i -> c.today.addTodo("${titles[i % titles.size]} #$i", today, if (i % 5 == 0) 8 * 60 + i else null, if (i % 5 == 0) 10 else null) }
            c.today.setMark(today.plusDays(1), 0, "Hạn nộp đồ án")
            c.today.setMark(today.plusDays(2), 3, null)
            c.today.setMark(today.minusDays(1), 8, "Thi giữa kỳ Triết học Mác – Lênin")
            c.today.setMark(today.plusDays(5), 5, "Sinh nhật")
            c.today.ensureDefaultCards()
            c.today.addCard(CardType.COUNTDOWN, "Thi cuối kỳ", today.plusDays(23), c.db.todayCards().let { emptyList() })
            c.today.addCard(CardType.MONTH, after = listOf())
            c.today.updateCard(vn.noteri.core.data.today.TodayCard("qn", CardType.QUICK_NOTE.name, 99, "Nhớ mang thẻ sinh viên\nvà bản in đề cương"))
        }
        return TodayViewModel(c)
    }

    private fun shot(name: String, dark: Boolean, grant: Boolean, fontScale: Float = 1.3f) {
        val vm = vm(grant)
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                NoteriTheme(dark = dark) { Box(Modifier.fillMaxSize()) { TodayScreen(vm, {}) } }
            }
        }
        rule.waitForIdle(); Thread.sleep(600); rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun todayLight() = shot("today-light", dark = false, grant = true)
    @Test fun todayDark() = shot("today-dark", dark = true, grant = true, fontScale = 1f)
    @Test fun todayNoPermission() = shot("today-no-permission", dark = false, grant = false, fontScale = 1f)
}
