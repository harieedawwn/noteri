package vn.noteri

import androidx.compose.ui.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.AccentPalette
import vn.noteri.core.design.DarkColors
import vn.noteri.core.design.LightColors
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.export.ExportFiles
import vn.noteri.feature.export.ExportFormat
import vn.noteri.feature.export.ExportOptions
import vn.noteri.feature.export.ExportPlan
import vn.noteri.feature.export.ExportScope
import vn.noteri.feature.export.ExportSource
import vn.noteri.feature.export.PageExporter
import vn.noteri.feature.pdf.PageGeom
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/** P10: export scopes, page sizes kept, PDF/PNG output, accent palette contrast ≥ 4.5:1. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ExportTest {
    private val pdfGeom = listOf(PageGeom(612f, 792f, 0), PageGeom(595f, 842f, 1), PageGeom(842f, 595f, 2), PageGeom(300f, 300f, -1))
    private fun source(geom: List<PageGeom>? = pdfGeom, paper: Paper = Paper()) =
        ExportSource(paper, geom?.size ?: 3, geom, { emptyList() }, { emptyList() })

    private fun stroke(x0: Float, y0: Float, x1: Float, y1: Float): vn.noteri.core.model.InkStroke {
        val p = FloatArray(vn.noteri.core.model.InkStroke.STRIDE * 2)
        p[0] = x0; p[1] = y0; p[vn.noteri.core.model.InkStroke.STRIDE] = x1; p[vn.noteri.core.model.InkStroke.STRIDE + 1] = y1
        return vn.noteri.core.model.InkStroke(1, vn.noteri.core.model.InkTool.PEN, 0xFF000000.toInt(), 2f, p)
    }

    @Test fun scopesPickTheRightPages() {
        val o = ExportOptions()
        assertEquals(listOf(2), ExportPlan.pages(o.copy(scope = ExportScope.CURRENT), 2, 5))
        assertEquals(listOf(0, 1, 2, 3, 4), ExportPlan.pages(o.copy(scope = ExportScope.ALL), 2, 5))
        assertEquals(listOf(1, 2, 3), ExportPlan.pages(o.copy(scope = ExportScope.RANGE, from = 3, to = 1), 0, 5))
        assertEquals(listOf(4), ExportPlan.pages(o.copy(scope = ExportScope.CURRENT), 99, 5))
        assertTrue(ExportPlan.pages(o, 0, 0).isEmpty())
    }

    @Test fun pdfPlanKeepsOriginalPageSizes() {
        val exp = PageExporter()
        val pages = exp.plan(source(), ExportOptions(scope = ExportScope.ALL), 0)
        assertEquals(listOf(612 to 792, 595 to 842, 842 to 595), pages.take(3).map { it.outW to it.outH })
        // The inserted blank page uses the notebook's paper (A4 world units), not the PDF size.
        assertEquals(PageLayout.PAGE_W.toInt(), pages[3].outW)
    }

    @Test fun includeOutsideGrowsTheFrameToTheInk() {
        val paper = Paper(size = PaperSize.A4)
        val stroke = stroke(-100f, 50f, 700f, 900f)
        val p = ExportPlan.page(0, paper, null, listOf(stroke), emptyList(), includeOutside = true)
        assertTrue(p.frameLeft < -100f && p.frameRight > 700f && p.frameBottom > 900f)
        val q = ExportPlan.page(0, paper, null, listOf(stroke), emptyList(), includeOutside = false)
        assertEquals(0f, q.frameLeft); assertEquals(PageLayout.PAGE_W, q.frameRight)
    }

    @Test fun pdfFileHasOnePageObjectPerPlannedPage() {
        val exp = PageExporter(); val src = source()
        val pages = exp.plan(src, ExportOptions(scope = ExportScope.ALL), 0)
        val out = ByteArrayOutputStream()
        // Robolectric's PdfDocument is a stub on newer SDKs: skip the byte-level check there, the plan test above covers sizes.
        try { exp.writePdf(src, pages, out) } catch (e: IllegalStateException) { org.junit.Assume.assumeNoException(e) }
        val text = String(out.toByteArray(), Charsets.ISO_8859_1)
        assertTrue(text.startsWith("%PDF"))
        assertEquals(pages.size, Regex("/Type\\s*/Page\\b(?!s)").findAll(text).count())
        assertTrue("MediaBox of the first page", Regex("/MediaBox\\s*\\[\\s*0\\s+0\\s+612\\s+792\\s*]").containsMatchIn(text))
    }

    @Test fun pngSingleIsPngAndManyIsZip() {
        val exp = PageExporter(); val src = source(null)
        val one = ByteArrayOutputStream()
        exp.writePng(src, exp.plan(src, ExportOptions(format = ExportFormat.PNG), 0), one) { "$it.png" }
        assertEquals(0x89, one.toByteArray()[0].toInt() and 0xFF)
        val many = ByteArrayOutputStream()
        exp.writePng(src, exp.plan(src, ExportOptions(format = ExportFormat.PNG, scope = ExportScope.ALL), 0), many) { "p$it.png" }
        val names = ZipInputStream(many.toByteArray().inputStream()).use { z -> generateSequence { z.nextEntry }.map { it.name }.toList() }
        assertEquals(listOf("p0.png", "p1.png", "p2.png"), names)
    }

    @Test fun fileNamesKeepVietnameseAndDropIllegalChars() {
        assertEquals("Bài giảng: Đạo hàm?.pdf".replace(":", " ").replace("?", " ").replace(Regex("\\s+"), " ").replace(" .", "."),
            ExportFiles.fileName("Bài giảng: Đạo hàm?", "pdf"))
        assertEquals("Noteri.png", ExportFiles.fileName("  ", "png"))
    }

    @Test fun onlyAnnotatedSkipsEmptyPdfPages() {
        val s = ExportSource(Paper(), 4, pdfGeom, { if (it == 1) listOf(stroke(0f, 0f, 10f, 10f)) else emptyList() }, { emptyList() })
        val pages = PageExporter().plan(s, ExportOptions(scope = ExportScope.ALL, onlyAnnotated = true), 0)
        assertEquals(listOf(1), pages.map { it.index })
    }

    // ---- accent palette ----

    @Test fun everyPresetAndEveryCustomHueIsReadableInBothThemes() {
        val hues = (0 until 360 step 5).map { Color(android.graphics.Color.HSVToColor(floatArrayOf(it.toFloat(), 0.62f, 0.82f))) }
        for (base in listOf(LightColors, DarkColors)) for (seed in AccentPalette.presets + hues) {
            val c = AccentPalette.apply(base, seed)
            assertTrue("accent vs bg $seed", AccentPalette.contrast(c.accent, base.bg) >= AccentPalette.MIN_CONTRAST)
            assertTrue("accent vs surface $seed", AccentPalette.contrast(c.accent, base.surface) >= AccentPalette.MIN_CONTRAST)
            assertTrue("onAccent $seed", AccentPalette.contrast(c.onAccent, c.accent) >= AccentPalette.MIN_CONTRAST)
        }
    }

    @Test fun defaultBlueIsLeftAlone() {
        assertEquals(LightColors.accent, AccentPalette.apply(LightColors, LightColors.accent).accent)
    }
}
