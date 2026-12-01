package vn.noteri.feature.editor.canvas

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import vn.noteri.core.design.PaperColors
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.editor.objects.ObjectRegistry
import vn.noteri.feature.editor.objects.PageObject

/**
 * Draws one page (paper colour, vector pattern, ink) in page-local points. Shared by the editor's cached page
 * layers, library thumbnails, widgets and export, so every surface shows the page the same way.
 * Not thread-safe (reuses paints): one instance per thread/owner.
 */
class PageRenderer(val painter: StrokePainter = InkRuntime.painter()) {
    private val fill = Paint()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val multiply = Paint().apply {
        if (Build.VERSION.SDK_INT >= 29) blendMode = BlendMode.MULTIPLY
        else xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
    }
    private val tmp = Matrix()

    /**
     * Draws page content into [canvas] whose current matrix maps page points → pixels ([toScreen] is that same
     * matrix, passed so Ink can choose anti-aliasing). [w]×[h] = page size in points.
     */
    fun draw(
        canvas: Canvas, paper: Paper, w: Float, h: Float, strokes: List<InkStroke>, toScreen: Matrix, withPaper: Boolean = true,
        objects: List<PageObject> = emptyList(), ctx: ObjectContext = ObjectContext.None,
    ) {
        if (withPaper) drawPaper(canvas, paper, w, h)
        drawInk(canvas, w, h, strokes, toScreen)
        ObjectRegistry.drawAll(canvas, objects, ctx)
    }

    fun drawPaper(canvas: Canvas, paper: Paper, w: Float, h: Float) {
        fill.color = PaperColors.all[paper.colorIndex.coerceIn(0, PaperColors.all.lastIndex)].toArgb()
        canvas.drawRect(0f, 0f, w, h, fill)
        val mm = PageLayout.PAGE_W / A4_WIDTH_MM
        line.strokeWidth = 0.6f
        when (paper.style) {
            PaperStyle.BLANK -> Unit
            PaperStyle.LINED -> {
                line.color = PaperColors.line(paper.colorIndex).toArgb()
                val step = LINE_MM * mm * paper.density.factor
                var y = step * 2
                while (y < h) { canvas.drawLine(0f, y, w, y, line); y += step }
            }
            PaperStyle.GRID -> {
                line.color = PaperColors.grid(paper.colorIndex).toArgb()
                val step = GRID_MM * mm * paper.density.factor
                var y = step
                while (y < h) { canvas.drawLine(0f, y, w, y, line); y += step }
                var x = step
                while (x < w) { canvas.drawLine(x, 0f, x, h, line); x += step }
            }
            PaperStyle.DOTS -> {
                dot.color = PaperColors.grid(paper.colorIndex).toArgb()
                val step = GRID_MM * mm * paper.density.factor
                var y = step
                while (y < h) {
                    var x = step
                    while (x < w) { canvas.drawCircle(x, y, 0.8f, dot); x += step }
                    y += step
                }
            }
        }
    }

    /** Highlighters first in one multiply layer (under the ink, like a real marker on paper), then pens. */
    fun drawInk(canvas: Canvas, w: Float, h: Float, strokes: List<InkStroke>, toScreen: Matrix) {
        var hasHighlight = false
        for (i in strokes.indices) if (strokes[i].tool == InkTool.HIGHLIGHTER) { hasHighlight = true; break }
        if (hasHighlight) {
            val save = canvas.saveLayer(0f, 0f, w, h, multiply)
            for (i in strokes.indices) if (strokes[i].tool == InkTool.HIGHLIGHTER) painter.draw(canvas, strokes[i], toScreen)
            canvas.restoreToCount(save)
        }
        for (i in strokes.indices) if (strokes[i].tool != InkTool.HIGHLIGHTER) painter.draw(canvas, strokes[i], toScreen)
    }

    /** Off-screen render for thumbnails/widgets/export: [pxWidth] wide bitmap of a page ([withPaper] false = transparent, for PDF pages). */
    fun renderBitmap(
        paper: Paper, w: Float, h: Float, strokes: List<InkStroke>, pxWidth: Int, withPaper: Boolean = true,
        objects: List<PageObject> = emptyList(), ctx: ObjectContext = ObjectContext.None,
    ): Bitmap {
        val s = pxWidth / w
        val bmp = Bitmap.createBitmap(pxWidth, (h * s).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        tmp.setScale(s, s)
        c.concat(tmp)
        draw(c, paper, w, h, strokes, tmp, withPaper, objects, ctx)
        return bmp
    }

    private companion object {
        const val A4_WIDTH_MM = 210f
        const val LINE_MM = 8f
        const val GRID_MM = 5f
    }
}
