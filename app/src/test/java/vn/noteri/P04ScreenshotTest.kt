package vn.noteri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.core.model.PenOffset
import vn.noteri.feature.calibrate.CalibrateContent
import vn.noteri.feature.editor.EditorContent
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.canvas.PageLayers
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.canvas.PathStrokePainter
import vn.noteri.feature.editor.canvas.StrokeMeshCache
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.doc.InkDocument
import kotlin.math.abs
import kotlin.math.sin

/** Editor with handwriting-like ink (light/dark), calibration mid-way, and the 2,000-stroke cache check. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P04ScreenshotTest {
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

    @Test fun editorLight() = editor(dark = false, "p04_editor_light")
    @Test fun editorDark() = editor(dark = true, "p04_editor_dark")

    private fun editor(dark: Boolean, name: String) {
        val doc = InkDocument(listOf(PageInk(handwriting(lines = 14)), PageInk(handwriting(lines = 6, seed = 3))))
        val ui = EditorUi(
            loading = false, title = "Vật lý đại cương: dao động điều hoà, sóng cơ và giao thoa — tuần 12",
            paper = Paper(PaperStyle.LINED, colorIndex = if (dark) 0 else 1), pageCount = 2, page = 0, canUndo = true,
        )
        rule.setContent {
            NoteriTheme(dark = dark) {
                EditorContent(ui, doc, noop, "d1", {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {})
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun calibrate() {
        rule.setContent {
            NoteriTheme(dark = false) {
                CalibrateContent(PenOffset.Identity, PenOffset.Identity, {}, { _, _ -> },
                    preset = listOf(Offset(9f, -12f), Offset(7f, -14f), Offset(8f, -13f)))
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p04_calibrate.png")
    }

    /** "Cached render of 2,000 strokes without re-tessellation". */
    @Test fun twoThousandStrokesTessellateOnce() {
        val cache = StrokeMeshCache { PathStrokePainter.buildPath(it) }
        val renderer = PageRenderer(PathStrokePainter(cache))
        val strokes = handwriting(lines = 100).let { base -> List(2000) { base[it % base.size].let { s -> InkStroke(it.toLong() + 1, s.tool, s.argb, s.size, s.points) } } }
        val paper = Paper(PaperStyle.GRID)
        repeat(3) { renderer.renderBitmap(paper, 595f, 842f, strokes, 300) }
        assertEquals(2000L, renderer.painter.tessellations)
        // Appending one stroke draws just that stroke into the existing bitmap.
        val bmp = Bitmap.createBitmap(300, 425, Bitmap.Config.ARGB_8888)
        val m = Matrix().apply { setScale(300 / 595f, 300 / 595f) }
        renderer.drawInk(Canvas(bmp).apply { concat(m) }, 595f, 842f, listOf(strokes[0].translated(5f, 5f)), m)
        assertEquals(2001L, renderer.painter.tessellations)
        // Layer cache: same version and scale = no new render.
        val e = PageLayers.Entry(bmp, 1.5f, 7)
        assertFalse(PageLayers.needsRender(e, 7, 1.5f))
        assertTrue(PageLayers.needsRender(e, 8, 1.5f))
        assertTrue(PageLayers.needsRender(e, 7, 2f))
        assertEquals(1.5f, PageLayers.quantise(1.31f), 0f)
    }

    /** Cursive-looking words: loops along each ruled line, a highlight on line 3, a red underline. */
    private fun handwriting(lines: Int, seed: Int = 1): List<InkStroke> {
        val out = ArrayList<InkStroke>()
        var id = seed * 10_000L
        val lineH = 8f * 595f / 210f
        val rnd = kotlin.random.Random(seed)
        for (l in 0 until lines) {
            val baseY = lineH * (l + 2.6f)
            var x = 30f + rnd.nextFloat() * 10f
            while (x < 540f) {
                val len = 30f + rnd.nextFloat() * 60f
                if (x + len > 560f) break
                val n = (len / 1.5f).toInt()
                val k = 0.55f + rnd.nextFloat() * 0.25f
                val p = FloatArray(n * InkStroke.STRIDE)
                for (i in 0 until n) {
                    val t = i.toFloat()
                    val o = i * InkStroke.STRIDE
                    p[o] = x + t * 1.5f + 2.2f * sin(t * k)
                    p[o + 1] = baseY - 7f * abs(sin(t * k * 0.5f)) - (if (i % 23 < 4) 6f else 0f)
                    p[o + 2] = t * 8f; p[o + 3] = 0.45f + 0.3f * abs(sin(t * 0.2f)); p[o + 4] = -1f; p[o + 5] = -1f
                }
                out += InkStroke(id++, InkTool.PEN, InkColors.all[if (l % 5 == 4) 1 else 0].toArgb(), 1.6f, p)
                x += len + 8f + rnd.nextFloat() * 6f
            }
            if (l == 2) out += line(id++, InkTool.HIGHLIGHTER, InkColors.highlighter.toArgb(), 12f, 30f, 260f, baseY - 4f)
            if (l == 6) out += line(id++, InkTool.MARKER, InkColors.all[2].toArgb(), 2.2f, 34f, 300f, baseY + 3f)
        }
        return out
    }

    private fun line(id: Long, tool: InkTool, argb: Int, size: Float, x0: Float, x1: Float, y: Float): InkStroke {
        val n = 20
        val p = FloatArray(n * InkStroke.STRIDE)
        for (i in 0 until n) {
            val o = i * InkStroke.STRIDE
            p[o] = x0 + (x1 - x0) * i / (n - 1); p[o + 1] = y + sin(i * 0.4f) * 0.6f; p[o + 2] = i * 10f
            p[o + 3] = -1f; p[o + 4] = -1f; p[o + 5] = -1f
        }
        return InkStroke(id, tool, argb, size, p)
    }
}
