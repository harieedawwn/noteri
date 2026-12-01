package vn.noteri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
import vn.noteri.feature.editor.EditorContent
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.pdf.ErrorSheet
import vn.noteri.feature.pdf.PageGeom
import vn.noteri.feature.pdf.PdfBackdrop
import vn.noteri.feature.pdf.PdfPageSize
import vn.noteri.feature.pdf.PdfSource

/** A PDF opened in the editor (page text under handwriting, a blank page after it) and the error sheet. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P06ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val noop = object : SurfaceCallbacks {
        override fun commit(page: Int, stroke: InkStroke) = Unit
        override fun eraseLive(page: Int, ids: Set<Long>) = Unit
        override fun eraseEnd() = Unit
        override fun undo() = Unit
        override fun redo() = Unit
        override fun visiblePage(page: Int) = Unit
        override fun stylusSeen() = Unit
        override fun drawing(active: Boolean) = Unit
    }

    /** Draws a fake lecture page: a title and justified grey text lines, so highlighter and ink have something to sit on. */
    private class LecturePdf : PdfSource {
        override val pageCount = 2
        override suspend fun pageSizes() = List(2) { PdfPageSize(612f, 792f) }
        override suspend fun render(page: Int, out: Bitmap, scale: Float, ox: Int, oy: Int) {
            val c = Canvas(out)
            c.drawColor(android.graphics.Color.WHITE)
            c.translate(-ox.toFloat(), -oy.toFloat()); c.scale(scale, scale)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = 0xFF1B1F2A.toInt(); p.textSize = 26f; p.isFakeBoldText = true
            c.drawText("Chương ${page + 1}: Dao động điều hoà", 54f, 90f, p)
            p.isFakeBoldText = false; p.textSize = 12f; p.color = 0xFF3A3F4C.toInt()
            var y = 130f
            while (y < 720f) {
                val w = if ((y / 18f).toInt() % 7 == 6) 260f else 504f
                c.drawText("Vật dao động điều hoà có li độ biến thiên theo thời gian theo quy luật hàm sin hoặc cos".take((w / 6.1f).toInt()), 54f, y, p)
                y += 18f
            }
        }
        override fun close() = Unit
    }

    @Test fun pdfEditorLight() = pdfEditor(false, "p06_pdf_editor_light")
    @Test fun pdfEditorDark() = pdfEditor(true, "p06_pdf_editor_dark")

    private fun pdfEditor(dark: Boolean, name: String) {
        val geom = listOf(PageGeom(612f, 792f, 0), PageGeom(612f, 792f, -1), PageGeom(612f, 792f, 1))
        val doc = InkDocument(listOf(PageInk(emptyList()), PageInk(emptyList()), PageInk(emptyList())), geom)
        val backdrop = PdfBackdrop(LecturePdf(), doc.geom!!, CoroutineScope(Dispatchers.Main.immediate), null, 64L * 1024 * 1024)
        val ui = EditorUi(loading = false, title = "Giáo trình Vật lý đại cương — Chương 1", paper = Paper(), pageCount = 3, page = 0, pdf = true)
        rule.setContent {
            NoteriTheme(dark = dark) {
                EditorContent(ui, doc, noop, "d1", {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, backdrop)
            }
        }
        repeat(20) { rule.waitForIdle(); Thread.sleep(50) }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun errorSheet() {
        rule.setContent { NoteriTheme(dark = false) { ErrorSheet {} } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p06_pdf_error.png")
    }
}
