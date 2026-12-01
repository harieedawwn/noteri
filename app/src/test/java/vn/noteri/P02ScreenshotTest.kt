package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.onboarding.PermissionsScreen
import vn.noteri.feature.settings.SettingsScreen
import vn.noteri.feature.update.UpdateActions
import vn.noteri.feature.update.UpdateDialog
import vn.noteri.feature.update.UpdateInfo
import vn.noteri.feature.update.UpdateUi
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P02ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val info = UpdateInfo(
        versionCode = 48, versionName = "2.0.48",
        notes = listOf("Thư viện mới: xem trước trang ngay ngoài danh sách", "Trang Hôm nay nối với Google Lịch", "Sửa lỗi nét bút bị trễ khi viết nhanh bằng bút cảm ứng"),
    )
    private val noop = UpdateActions({}, {}, {}, {}, {})

    private fun shot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent { NoteriTheme(dark = dark) { Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg)) { content() } } }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun updateAvailableLight() = shot("update_available_light", false) { UpdateDialog(UpdateUi.Available(info), null, noop) }
    @Test fun updateDownloadingDark() = shot("update_downloading_dark", true) { UpdateDialog(UpdateUi.Downloading(info, 0.42f), null, noop) }
    @Test fun onboardingDark() = shot("onboarding_dark", true) { PermissionsScreen(firstRun = true, onDone = {}) }
    @Test fun settingsDark() = shot("settings_dark", true) { SettingsScreen(onBack = {}, onPermissions = {}) }
    @Test fun settingsLight() = shot("settings_light", false) { SettingsScreen(onBack = {}, onPermissions = {}) }
}
