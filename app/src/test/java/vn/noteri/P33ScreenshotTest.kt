package vn.noteri

import android.Manifest
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.today.CalendarInfo
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.onboarding.PermissionsScreen
import vn.noteri.feature.settings.SettingsActions
import vn.noteri.feature.settings.SettingsContent
import vn.noteri.feature.settings.SettingsModel
import vn.noteri.feature.settings.SettingsPage

/** P33: calendar accounts page (two same-named calendars, 1.3x text) and the permissions screen when everything is granted. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P33ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, dark: Boolean, scale: Float = 1f, content: @Composable () -> Unit) {
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) { NoteriTheme(dark = dark) { Box(Modifier.fillMaxSize()) { content() } } }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private val cals = listOf(
        CalendarInfo(1, "Events", 0xFF3E8E8A.toInt(), "nguyen.thi.anh.2005@gmail.com", "com.google", false, true),
        CalendarInfo(2, "Lịch học kỳ 1 — Khoa Công nghệ thông tin", 0xFFC8643F.toInt(), "nguyen.thi.anh.2005@gmail.com", "com.google", true, true),
        CalendarInfo(3, "Events", 0xFF7A4BC2.toInt(), "hoc.vien.truong@school.edu.vn", "com.google", true, true),
        CalendarInfo(4, "Lịch lớp (chỉ xem)", 0xFF2E7D5B.toInt(), "hoc.vien.truong@school.edu.vn", "com.google", false, false),
    )

    @Test fun calendarSettingsLight() = shot("p33-cal-settings-light", false, 1.3f) {
        SettingsContent(SettingsModel(calendarLinked = true, calendars = cals, hiddenCalendars = setOf(4L), targetCalendar = 3L), SettingsActions(), {}, SettingsPage.Today)
    }

    private fun grantAll() {
        val app = ApplicationProvider.getApplicationContext<App>()
        shadowOf(app).grantPermissions(
            Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR,
            Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA,
        )
        org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true)
        shadowOf(app.packageManager).setCanRequestPackageInstalls(true)
    }

    @Test fun permissionsAllGrantedSettingsDark() { grantAll(); shot("p33-perm-all-settings-dark", true) { PermissionsScreen(firstRun = false, onDone = {}) } }
    @Test fun permissionsAllGrantedFirstRunLight() { grantAll(); shot("p33-perm-all-firstrun-light", false) { PermissionsScreen(firstRun = true, onDone = {}) } }
}
