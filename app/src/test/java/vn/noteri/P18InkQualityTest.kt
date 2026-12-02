package vn.noteri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.canvas.PartialErase
import vn.noteri.feature.editor.canvas.PathStrokePainter
import vn.noteri.feature.editor.canvas.ReplaceStrokes
import vn.noteri.feature.editor.canvas.StrokeRefine
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.input.OneEuroFilter
import vn.noteri.feature.editor.select.InkTidy
import vn.noteri.feature.editor.tools.EraserTool
import vn.noteri.feature.editor.ui.BrushSheet
import vn.noteri.feature.editor.undo.UndoStack
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** P18 "Done when": crisp at 6×, smart highlighter, partial eraser, invisible refine, One Euro, straighten. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P18InkQualityTest {
    @get:Rule val rule = createComposeRule()

    private fun stroke(id: Long, tool: InkTool, argb: Int, size: Float, vararg xy: Float): InkStroke {
        val n = xy.size / 2
        val p = FloatArray(n * InkStroke.STRIDE)
        for (i in 0 until n) {
            val o = i * InkStroke.STRIDE
            p[o] = xy[2 * i]; p[o + 1] = xy[2 * i + 1]; p[o + 2] = i * 8f; p[o + 3] = 0.6f; p[o + 4] = -1f; p[o + 5] = -1f
        }
        return InkStroke(id, tool, argb, size, p)
    }

    private fun line(id: Long, x0: Float, y0: Float, x1: Float, y1: Float, n: Int = 40, tool: InkTool = InkTool.PEN, argb: Int = Color.BLACK, size: Float = 2f) =
        stroke(id, tool, argb, size, *FloatArray(n * 2) { k -> val t = (k / 2) / (n - 1f); if (k % 2 == 0) x0 + (x1 - x0) * t else y0 + (y1 - y0) * t })

    // ---- crisp at any zoom ----

    /** Renders the page the way the surface does (vector at the view transform) into a 360×800 screen. */
    private fun screen(scale: Float, focusX: Float, focusY: Float, strokes: List<InkStroke>): Bitmap {
        val bmp = Bitmap.createBitmap(360, 800, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val m = Matrix().apply { setScale(scale, scale); postTranslate(180f - focusX * scale, 400f - focusY * scale) }
        c.concat(m)
        PageRenderer(PathStrokePainter()).draw(c, Paper(PaperStyle.BLANK), 595f, 842f, strokes, m)
        return bmp
    }

    /** Largest luminance step between vertical neighbours in column [x]: how sharp a horizontal edge is. */
    private fun edge(b: Bitmap, x: Int): Int {
        var best = 0
        for (y in 1 until b.height) best = maxOf(best, abs(lum(b.getPixel(x, y)) - lum(b.getPixel(x, y - 1))))
        return best
    }

    private fun lum(c: Int) = (Color.red(c) * 2126 + Color.green(c) * 7152 + Color.blue(c) * 722) / 10000

    @Test fun strokeEdgesStaySharpAtSixTimes() {
        val s = listOf(line(1, 100f, 300.3f, 400f, 300.3f, size = 2f))
        val one = screen(0.6f, 250f, 300f, s)
        val six = screen(6f, 250f, 300f, s)
        val e1 = edge(one, 180); val e6 = edge(six, 180)
        assertTrue("6× edge $e6 must be at least as sharp as 1× edge $e1", e6 >= e1)
        // The old pipeline scaled a cached 1× bitmap: its 6× edge is visibly softer than the vector one.
        val old = Bitmap.createScaledBitmap(one, 3600, 8000, true)
        val crop = Bitmap.createBitmap(old, 1800 - 180, 4000 - 400, 360, 800)
        assertTrue("vector 6× $e6 sharper than scaled bitmap ${edge(crop, 180)}", e6 > edge(crop, 180))
        save("p18_zoom_1x_6x", sideBySide(Bitmap.createBitmap(one, 130, 350, 100, 100).let { Bitmap.createScaledBitmap(it, 360, 360, false) },
            Bitmap.createBitmap(six, 0, 220, 360, 360)))
    }

    // ---- smart highlighter ----

    /** A "photo" with black text bars on [bg]; the highlighter crosses it; then a pen line on top. */
    private fun highlightOver(bg: Int, text: Int, light: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(300, 120, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bg)
        val p = Paint().apply { color = text }
        for (i in 0 until 6) c.drawRect(20f + i * 45f, 40f, 50f + i * 45f, 80f, p)
        val marks = listOf(
            line(1, 10f, 60f, 290f, 60f, tool = InkTool.HIGHLIGHTER, argb = 0xFFFFD60A.toInt(), size = 36f),
            line(2, 10f, 100f, 290f, 30f, argb = 0xFF1C64F2.toInt(), size = 2f),
        )
        PageRenderer(PathStrokePainter()).draw(c, Paper(PaperStyle.BLANK), 300f, 120f, marks, Matrix(), withPaper = false, light = light)
        return bmp
    }

    @Test fun highlightKeepsBlackTextBlackAndWhiteTextWhite() {
        val lightImg = highlightOver(Color.WHITE, Color.BLACK, light = true)
        val under = lightImg.getPixel(35, 70)  // a text bar under the highlight, away from the pen line
        for (ch in listOf(Color.red(under), Color.green(under), Color.blue(under))) assertTrue("text stays black: ${Integer.toHexString(under)}", ch <= 20)
        val paper = lightImg.getPixel(57, 70) // white gap between bars becomes yellow
        assertTrue(Color.blue(paper) < 200 && Color.red(paper) > 200)
        val darkImg = highlightOver(0xFF1A1A1A.toInt(), Color.WHITE, light = false)
        val white = darkImg.getPixel(35, 70)
        for (ch in listOf(Color.red(white), Color.green(white), Color.blue(white))) assertTrue("white text stays white: ${Integer.toHexString(white)}", ch >= 235)
        val tinted = darkImg.getPixel(57, 70)
        assertTrue("dark background is tinted", Color.red(tinted) > Color.red(0xFF1A1A1A.toInt()) + 20)
        save("p18_highlight", sideBySide(lightImg.scaled(), darkImg.scaled()))
    }

    private fun Bitmap.scaled() = Bitmap.createScaledBitmap(this, 360, 144, false)

    // ---- partial eraser ----

    @Test fun partialEraserSplitsAndUndoesAsOneStep() {
        var next = 100L
        val s = line(1, 0f, 50f, 100f, 50f, n = 11)
        val pieces = PartialErase.split(s, 50f, 40f, 50f, 60f, 5f) { next++ }!!
        assertEquals(2, pieces.size)
        assertTrue(pieces[0].bounds[2] - 1f < 50f - 5f && pieces[0].bounds[2] - 1f > 40f)
        assertTrue(pieces[1].bounds[0] + 1f > 50f + 5f && pieces[1].bounds[0] + 1f < 60f)
        assertNull(PartialErase.split(s, 50f, 80f, 60f, 80f, 5f) { next++ })
        assertTrue(PartialErase.split(stroke(2, InkTool.PEN, Color.BLACK, 2f, 10f, 10f), 10f, 10f, 10f, 10f, 3f) { next++ }!!.isEmpty())

        val doc = InkDocument(listOf(PageInk(listOf(s, line(3, 0f, 200f, 100f, 200f)))))
        val undo = UndoStack(doc)
        val before = doc.strokes(0).toList()
        doc.replace(0, PartialErase.apply(doc.strokes(0), 50f, 40f, 50f, 60f, 5f) { doc.newId() }!!)
        doc.replace(0, PartialErase.apply(doc.strokes(0), 20f, 40f, 20f, 60f, 5f) { doc.newId() }!!)
        assertEquals(4, doc.strokes(0).size)
        undo.push(ReplaceStrokes(0, before, doc.strokes(0).toList()))
        undo.undo()
        assertEquals(before, doc.strokes(0))
        undo.redo()
        assertEquals(4, doc.strokes(0).size)
    }

    // ---- invisible refine ----

    @Test fun refineSmoothsJaggedCircleWithoutMovingIt() {
        val rnd = Random(7)
        val n = 240
        val xy = FloatArray(n * 2)
        for (i in 0 until n) {
            val a = 2 * PI * i / n; val r = 40f + (rnd.nextFloat() - 0.5f) * 0.9f
            xy[2 * i] = 100f + (r * cos(a)).toFloat(); xy[2 * i + 1] = 100f + (r * sin(a)).toFloat()
        }
        val s = stroke(1, InkTool.PEN, Color.BLACK, 2f, *xy)
        val r = StrokeRefine.refine(s)
        val before = curvatureVariance(InkStroke(0, s.tool, s.argb, s.size, StrokeRefine.resample(s, 1.5f)))
        val after = curvatureVariance(r)
        assertTrue("curvature variance $before → $after must drop ≥ 30%", after <= before * 0.7f)
        var worst = 0f
        for (i in 0 until r.count) worst = maxOf(worst, distToPolyline(s, r.x(i), r.y(i)))
        assertTrue("max displacement $worst ≤ 0.6", worst <= 0.6f + 1e-3f)
        // A sharp corner survives.
        val v = stroke(2, InkTool.PEN, Color.BLACK, 2f, *FloatArray(82) { k -> val i = k / 2; if (k % 2 == 0) i.toFloat() else abs(i - 20f) * 2 })
        val vr = StrokeRefine.refine(v)
        var lowest = Float.MAX_VALUE
        for (i in 0 until vr.count) lowest = minOf(lowest, vr.y(i))
        assertTrue("corner tip kept: $lowest", lowest < 0.6f)
    }

    private fun curvatureVariance(s: InkStroke): Float {
        val k = ArrayList<Float>()
        for (i in 1 until s.count - 1) {
            val a1 = atan2(s.y(i) - s.y(i - 1), s.x(i) - s.x(i - 1)); val a2 = atan2(s.y(i + 1) - s.y(i), s.x(i + 1) - s.x(i))
            var d = a2 - a1
            while (d > PI) d -= (2 * PI).toFloat(); while (d < -PI) d += (2 * PI).toFloat()
            k += d
        }
        val m = k.average().toFloat()
        return k.map { (it - m) * (it - m) }.average().toFloat()
    }

    private fun distToPolyline(s: InkStroke, x: Float, y: Float): Float {
        var best = Float.MAX_VALUE
        for (i in 1 until s.count) best = minOf(best, sqrt(vn.noteri.feature.editor.tools.EraserHit.segPointDist2(s.x(i - 1), s.y(i - 1), s.x(i), s.y(i), x, y)))
        return best
    }

    // ---- One Euro ----

    @Test fun oneEuroCalmsSlowTremorAndKeepsUpWhenFast() {
        val rnd = Random(3)
        val f = OneEuroFilter()
        var rawJitter = 0f; var outJitter = 0f
        for (i in 0 until 240) { // 1 s at 240 Hz, 40 px/s with ±1 px tremor
            val ry = (rnd.nextFloat() - 0.5f) * 2f
            f.filter(i / 6f, ry, i * 1000L / 240)
            if (i > 20) { rawJitter += ry * ry; outJitter += f.y * f.y }
        }
        assertTrue("tremor $rawJitter → $outJitter", outJitter < rawJitter * 0.3f)
        val g = OneEuroFilter()
        for (i in 0 until 120) g.filter(i * 2000f / 240, 0f, i * 1000L / 240) // 2000 px/s
        val lag = 119 * 2000f / 240 - g.x
        assertTrue("lag $lag px when fast", lag < 3f)
    }

    // ---- straighten ----

    @Test fun straightenLevelsATiltedLineOfWords() {
        val tilt = Math.toRadians(12.0)
        val c = cos(tilt).toFloat(); val sn = sin(tilt).toFloat()
        // Each word is written along the tilted line (letters tilt with it); word 3 sits 4pt low.
        val words = (0 until 8).map { w ->
            val ox = 20f + w * 50f * c; val oy = 200f - w * 50f * sn + if (w == 3) 4f else 0f
            val local = floatArrayOf(0f, 0f, 10f, -12f, 22f, 0f, 28f, -6f)
            val xy = FloatArray(8) { k -> val lx = local[k - k % 2]; val ly = local[k - k % 2 + 1]
                if (k % 2 == 0) ox + lx * c + ly * sn else oy - lx * sn + ly * c }
            stroke(w + 1L, InkTool.PEN, Color.BLACK, 2f, *xy)
        }
        val out = InkTidy.straighten(words)
        val ys = out.map { (it.bounds[1] + it.bounds[3]) / 2 }
        assertTrue("levelled: ${ys.max() - ys.min()}", ys.max() - ys.min() < 1.5f)
        for (i in words.indices) assertEquals(30f, out[i].bounds[2] - out[i].bounds[0], 1.5f) // level word = 28 + brush
    }

    // ---- eraser popup ----

    @Test fun eraserSheetOffersPartialAndWhole() {
        rule.setContent {
            NoteriTheme(dark = false) {
                BrushSheet(EraserTool, BrushPref(0, 16f), emptyList(), {}, {}, eraserWhole = false)
            }
        }
        rule.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/p18_eraser_sheet.png")
    }

    private fun sideBySide(a: Bitmap, b: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(a.width + b.width + 12, maxOf(a.height, b.height), Bitmap.Config.ARGB_8888)
        Canvas(out).apply { drawColor(Color.LTGRAY); drawBitmap(a, 0f, 0f, null); drawBitmap(b, a.width + 12f, 0f, null) }
        return out
    }

    private fun save(name: String, b: Bitmap) {
        val f = File("build/outputs/roborazzi/$name.png").apply { parentFile?.mkdirs() }
        FileOutputStream(f).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
