package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.widget.ConfigState
import vn.noteri.widget.MockContent
import vn.noteri.widget.PickItem
import vn.noteri.widget.WidgetBg
import vn.noteri.widget.WidgetBorder
import vn.noteri.widget.WidgetConfigScreen
import vn.noteri.widget.WidgetKind
import vn.noteri.widget.WidgetMock
import vn.noteri.widget.WidgetStyle

/** Glance output is RemoteViews and cannot render off-device, so these draw the Compose copy (WidgetMock) used by the config preview. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class WidgetScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, dark: Boolean, fontScale: Float = 1f, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) { NoteriTheme(dark = dark) { content() } }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private val items = List(40) { PickItem("d$it", "Giải tích 1 — Đạo hàm riêng và ứng dụng trong tối ưu hoá nhiều biến, ghi chú buổi $it", "${it + 3} trang") }

    @Test fun configMonthDark() = shot("widget-config-month-dark", true, 1.3f) {
        WidgetConfigScreen(ConfigState(WidgetKind.MONTH, WidgetStyle(bgOpacity = 80, border = WidgetBorder.THIN, corner = 28), emptyList(), MockContent(), null, true), {}, {}, {})
    }

    @Test fun configPageLight() = shot("widget-config-page-light", false) {
        WidgetConfigScreen(ConfigState(WidgetKind.PAGE, WidgetStyle(contentId = "d2", bg = WidgetBg.PAPER), items, MockContent(), null, false), {}, {}, {})
    }

    @Test fun configCountdownEmpty() = shot("widget-config-countdown-empty", false, 1.3f) {
        WidgetConfigScreen(ConfigState(WidgetKind.COUNTDOWN, WidgetStyle(), emptyList(), MockContent(), null, false), {}, {}, {}, onCreateCountdown = { _, _ -> })
    }
    @Test fun configNoteManyDark() = shot("widget-config-note-many-dark", true) {
        val many = (1..60).map { PickItem("n$it", "Ghi chú ôn tập chương $it — Sinh học tế bào và di truyền", "Giấy note") }
        WidgetConfigScreen(ConfigState(WidgetKind.STICKY, WidgetStyle(contentId = "n3"), many, MockContent(), null, true), {}, {}, {})
    }
    @Test fun widgetsLight() = shot("widgets-light", false, 1.3f) {
        Collage(false)
    }

    @Test fun widgetsV2Light() = shot("widgets-v2-light", false, 1.3f) { CollageV2(false) }

    @Test fun widgetsV2Dark() = shot("widgets-v2-dark", true) { CollageV2(true) }

    @androidx.compose.runtime.Composable
    private fun CollageV2(dark: Boolean) {
        val tint = if (dark) androidx.compose.ui.graphics.Color(0xFF2B3A4F) else androidx.compose.ui.graphics.Color(0xFFBFD4C8)
        Column(Modifier.fillMaxSize().background(tint).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            WidgetMock(WidgetKind.MINI, WidgetStyle(), dark, MockContent(), Modifier.size(328.dp, 160.dp))
            WidgetMock(WidgetKind.TIMETABLE, WidgetStyle(bgOpacity = 90), dark, MockContent(), Modifier.size(328.dp, 190.dp))
            WidgetMock(WidgetKind.QUICK, WidgetStyle(bg = WidgetBg.PAPER, corner = 16), dark, MockContent(), Modifier.size(110.dp))
            WidgetMock(WidgetKind.MONTH, WidgetStyle(), dark, MockContent(), Modifier.size(328.dp, 290.dp))
        }
    }

    @Test fun widgetsDark() = shot("widgets-dark", true) { Collage(true) }

    @androidx.compose.runtime.Composable
    private fun Collage(dark: Boolean) {
        val tint = if (dark) androidx.compose.ui.graphics.Color(0xFF2B3A4F) else androidx.compose.ui.graphics.Color(0xFFBFD4C8)
        Column(Modifier.fillMaxSize().background(tint).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            WidgetMock(WidgetKind.WEEK, WidgetStyle(), dark, MockContent(), Modifier.size(328.dp, 110.dp))
            WidgetMock(WidgetKind.AGENDA, WidgetStyle(bgOpacity = 85), dark, MockContent(), Modifier.size(328.dp, 170.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WidgetMock(WidgetKind.COUNTDOWN, WidgetStyle(), dark, MockContent(title = "Thi cuối kỳ Giải tích", days = 23), Modifier.size(110.dp))
                WidgetMock(WidgetKind.FOLDER, WidgetStyle(bg = WidgetBg.TRANSPARENT), dark, MockContent(title = "Đồ án tốt nghiệp"), Modifier.size(110.dp))
                WidgetMock(WidgetKind.STICKY, WidgetStyle(bg = WidgetBg.PAPER, corner = 16), dark, MockContent(), Modifier.size(90.dp, 110.dp))
            }
            WidgetMock(WidgetKind.MONTH, WidgetStyle(bgOpacity = 90), dark, MockContent(), Modifier.size(328.dp, 280.dp))
        }
    }
}
