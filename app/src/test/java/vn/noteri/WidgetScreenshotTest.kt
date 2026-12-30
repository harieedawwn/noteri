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
import vn.noteri.widget.PickItem
import vn.noteri.widget.WidgetBg
import vn.noteri.widget.WidgetBorder
import vn.noteri.widget.WidgetConfigScreen
import vn.noteri.widget.WidgetKind
import vn.noteri.widget.WidgetStyle

/** Config screens. The widgets themselves are drawn for real in P41WidgetTest. */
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
        // The live preview is composed on a worker.
        rule.waitForIdle(); Thread.sleep(2500); rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    private val items = List(40) { PickItem("d$it", "Giải tích 1 — Đạo hàm riêng và ứng dụng trong tối ưu hoá nhiều biến, ghi chú buổi $it", "${it + 3} trang") }

    @Test fun configMonthDark() = shot("widget-config-month-dark", true, 1.3f) {
        WidgetConfigScreen(ConfigState(WidgetKind.MONTH, WidgetStyle(bgOpacity = 80, border = WidgetBorder.THIN, corner = 28), emptyList(), null, true), {}, {}, {})
    }

    @Test fun configPageLight() = shot("widget-config-page-light", false) {
        WidgetConfigScreen(ConfigState(WidgetKind.PAGE, WidgetStyle(contentId = "d2", bg = WidgetBg.PAPER), items, null, false), {}, {}, {})
    }

    @Test fun configCountdownEmpty() = shot("widget-config-countdown-empty", false, 1.3f) {
        WidgetConfigScreen(ConfigState(WidgetKind.COUNTDOWN, WidgetStyle(), emptyList(), null, false), {}, {}, {}, onCreateCountdown = { _, _ -> })
    }
    @Test fun configNoteManyDark() = shot("widget-config-note-many-dark", true) {
        val many = (1..60).map { PickItem("n$it", "Ghi chú ôn tập chương $it — Sinh học tế bào và di truyền", "Giấy note") }
        WidgetConfigScreen(ConfigState(WidgetKind.STICKY, WidgetStyle(contentId = "n3"), many, null, true), {}, {}, {})
    }
}
