package vn.noteri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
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
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.ui.PageStrip
import vn.noteri.feature.pdf.PageGeom

/** Page strip: a PDF page keeps its backdrop, a sticky/text-only page is not blank. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P30ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun pdfPage(px: Int): Bitmap {
        val b = Bitmap.createBitmap(px, px * 842 / 595, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.drawColor(0xFFFFFFFF.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2B3A55.toInt(); textSize = px / 8f }
        c.drawText("Chương 3", px * 0.12f, px * 0.25f, p)
        for (i in 0 until 9) c.drawRect(px * 0.12f, px * (0.4f + i * 0.12f), px * 0.88f, px * (0.43f + i * 0.12f), p)
        return b
    }

    @Test fun pageStripShowsPdfBackdropAndObjects() {
        val stroke = InkStroke(1, InkTool.PEN, 0xFFD22B2B.toInt(), 2.5f, floatArrayOf(60f, 300f, 0f, 520f, 380f, 0f))
        val note = TextBox(2, Frame(80f, 120f, 300f, 120f), "Ghi chú: nhớ ôn lại định lý Bayes trước buổi kiểm tra", 0xFF1B1B1B.toInt())
        val doc = InkDocument(
            listOf(PageInk(listOf(stroke)), PageInk(emptyList()), PageInk(emptyList())),
            listOf(PageGeom(595f, 842f, 0), PageGeom(595f, 842f, 1), PageGeom(842f, 595f, -1)),
            listOf(emptyList(), listOf(note), emptyList()),
        )
        rule.setContent {
            NoteriTheme(dark = false) {
                PageStrip(doc, Paper(), 0, {}, {}, background = { page, w -> if (page < 2) pdfPage(w) else null }) {}
            }
        }
        rule.waitForIdle(); Thread.sleep(600); rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p30_page_strip.png")
    }
}
