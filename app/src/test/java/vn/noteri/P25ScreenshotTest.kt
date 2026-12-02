package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.Paper
import vn.noteri.feature.capture.CaptureScreen
import vn.noteri.feature.capture.CaptureSession
import vn.noteri.feature.library.HandwritingHitRow
import vn.noteri.feature.library.HandwritingOfferRow
import vn.noteri.feature.library.SectionHeading
import vn.noteri.feature.recognize.RecognizeConsentBody
import vn.noteri.feature.recognize.TextHit
import vn.noteri.core.design.Space

/** P25 screenshots: consent sheet, search results with handwriting matches, quick-capture card. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xxhdpi")
class P25ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent { NoteriTheme(dark = dark) { content() } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun consentLight() = shot("p25-consent", false) {
        Column(Modifier.fillMaxWidth().background(NoteriTheme.colors.surface).padding(horizontal = Space.screen, vertical = Space.l)) {
            androidx.compose.material3.Text("Tìm trong chữ viết tay", style = NoteriTheme.type.title, color = NoteriTheme.colors.ink, modifier = Modifier.padding(bottom = Space.m))
            RecognizeConsentBody({}, {})
        }
    }

    @Test fun consentDark() = shot("p25-consent-dark", true) {
        Column(Modifier.fillMaxWidth().background(NoteriTheme.colors.surface).padding(horizontal = Space.screen, vertical = Space.l)) {
            RecognizeConsentBody({}, {})
        }
    }

    private fun doc(id: String, title: String) = Doc(id, null, DocKind.NOTEBOOK, title, Paper(), 12, 0, 1, 1_000, 2_000, 2_000, null)

    private fun results(dark: Boolean, name: String) = shot(name, dark) {
        Column(Modifier.fillMaxWidth().background(NoteriTheme.colors.bg).padding(Space.screen), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            SectionHeading("Trong chữ viết tay", null)
            HandwritingHitRow(doc("a", "Giải tích 1 — Chương 3: Dãy số và giới hạn của dãy số thực"), TextHit("a", 4, "…Cấp số cộng có công sai d không đổi, số hạng tổng quát u_n = u_1 + (n-1)d…"), {})
            HandwritingHitRow(doc("b", ""), TextHit("b", 0, "Cấp số nhân: mỗi số hạng bằng số hạng đứng trước nhân với công bội q"), {})
            HandwritingOfferRow({})
        }
    }

    @Test fun resultsLight() = results(false, "p25-search-handwriting")
    @Test fun resultsDark() = results(true, "p25-search-handwriting-dark")

    private fun stroke(id: Long, vararg xy: Float): InkStroke {
        val n = xy.size / 2
        val p = FloatArray(n * InkStroke.STRIDE) { InkStroke.NONE }
        for (i in 0 until n) { p[i * 6] = xy[i * 2]; p[i * 6 + 1] = xy[i * 2 + 1]; p[i * 6 + 2] = i * 8f }
        return InkStroke(id, InkTool.PEN, 0xFF1C1C1E.toInt(), 2f, p)
    }

    @Test fun captureCard() = shot("p25-quick-capture", false) {
        val session = CaptureSession({ _, _ -> "x" }, kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined))
        session.document.add(0, listOf(stroke(1, 40f, 60f, 90f, 40f, 140f, 62f, 190f, 40f, 240f, 60f), stroke(2, 40f, 110f, 150f, 112f, 260f, 108f)))
        CaptureScreen(session, InkSettings(), {})
    }
}
