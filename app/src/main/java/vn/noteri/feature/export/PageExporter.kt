package vn.noteri.feature.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.graphics.toArgb
import vn.noteri.core.design.PaperColors
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.PagePaper
import vn.noteri.feature.editor.objects.TapeObj
import vn.noteri.feature.pdf.PageGeom
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Everything the exporter needs about a document; the editor fills it from its in-memory state. */
class ExportSource(
    val paper: Paper,
    val pageCount: Int,
    val geom: List<PageGeom>?,
    val strokes: (Int) -> List<InkStroke>,
    val objects: (Int) -> List<PageObject>,
    val ctx: ObjectContext = ObjectContext.None,
    /** Renders PDF page [src] about [widthPx] wide, or null when the source PDF is missing. */
    val pdfPage: (src: Int, widthPx: Int) -> Bitmap? = { _, _ -> null },
) {
    fun hasTape() = (0 until pageCount).any { i -> objects(i).any { it is TapeObj } }
    fun withoutTape() = ExportSource(paper, pageCount, geom, strokes, { i -> objects(i).filter { it !is TapeObj } }, ctx, pdfPage)
    /** The paper of page [i]: its own, or the document's. */
    fun paperOf(i: Int) = PagePaper.own(objects(i)) ?: paper
    fun hasContent(i: Int) = strokes(i).isNotEmpty() || objects(i).isNotEmpty()
}

/**
 * Writes pages through the same [PageRenderer] the editor uses. PDF output draws paper and ink as vector commands
 * (only the PDF page underneath is a 2x bitmap). PNG output is one image per page; several pages go into a ZIP.
 */
class PageExporter(private val renderer: PageRenderer = PageRenderer()) {
    private val fill = Paint()
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    fun plan(src: ExportSource, o: ExportOptions, current: Int): List<PlannedPage> {
        var idx = ExportPlan.pages(o, current, src.pageCount)
        if (o.onlyAnnotated && src.geom != null) idx = idx.filter { src.hasContent(it) }
        return idx.map { i ->
            ExportPlan.page(i, src.paperOf(i), src.geom?.getOrNull(i), src.strokes(i), src.objects(i), o.includeOutside)
        }
    }

    fun writePdf(src: ExportSource, pages: List<PlannedPage>, out: OutputStream) {
        val pdf = PdfDocument()
        try {
            pages.forEachIndexed { n, p ->
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(p.outW, p.outH, n + 1).create())
                drawPage(page.canvas, src, p, pdfBitmapWidth = (p.worldW * p.scale * PDF_BG_SCALE).toInt())
                pdf.finishPage(page)
            }
            pdf.writeTo(out)
        } finally { pdf.close() }
    }

    fun writePng(src: ExportSource, pages: List<PlannedPage>, out: OutputStream, nameOf: (Int) -> String) {
        if (pages.size == 1) { render(src, pages[0]).also { it.compress(Bitmap.CompressFormat.PNG, 100, out); it.recycle() }; return }
        ZipOutputStream(out).use { zip ->
            for (p in pages) {
                zip.putNextEntry(ZipEntry(nameOf(p.index)))
                render(src, p).also { it.compress(Bitmap.CompressFormat.PNG, 100, zip); it.recycle() }
                zip.closeEntry()
            }
        }
    }

    private fun render(src: ExportSource, p: PlannedPage): Bitmap {
        val px = PNG_WIDTH.toFloat() / (p.frameRight - p.frameLeft)
        val bmp = Bitmap.createBitmap(PNG_WIDTH, ((p.frameBottom - p.frameTop) * px).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(px / p.scale, px / p.scale)
        drawPage(c, src, p, pdfBitmapWidth = PNG_WIDTH)
        return bmp
    }

    /** [c] maps output points; draws the frame of [p] (world units × scale). */
    private fun drawPage(c: Canvas, src: ExportSource, p: PlannedPage, pdfBitmapWidth: Int) {
        c.scale(p.scale, p.scale)
        c.translate(-p.frameLeft, -p.frameTop)
        val own = PagePaper.own(src.objects(p.index)); val paper = own ?: src.paper
        fill.color = PaperColors.all[paper.colorIndex.coerceIn(0, PaperColors.all.lastIndex)].toArgb()
        val pdfPage = p.pdfSrc >= 0
        if (pdfPage) fill.color = android.graphics.Color.WHITE
        c.drawRect(p.frameLeft, p.frameTop, p.frameRight, p.frameBottom, fill)
        if (pdfPage) {
            src.pdfPage(p.pdfSrc, pdfBitmapWidth)?.let { b ->
                c.drawBitmap(b, null, android.graphics.RectF(0f, 0f, p.worldW, p.worldH), bmpPaint)
                b.recycle()
            }
        } else renderer.drawPaper(c, paper, p.worldW, p.worldH, page = if (own != null) 0 else p.index)
        val m = Matrix().apply { setScale(p.scale, p.scale) }
        renderer.draw(c, paper, p.worldW, p.worldH, src.strokes(p.index), m, withPaper = false, objects = src.objects(p.index).filter { it !is vn.noteri.feature.editor.objects.PageMark }, ctx = src.ctx)
    }

    companion object {
        const val PDF_BG_SCALE = 2f
        const val PNG_WIDTH = 1800
    }
}
