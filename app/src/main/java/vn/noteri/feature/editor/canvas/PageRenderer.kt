package vn.noteri.feature.editor.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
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
    private val lightBlend = HighlightBlend.paint(light = true)
    private val darkBlend = HighlightBlend.paint(light = false)
    private val tmp = Matrix()
    private val layer = RectF()

    /**
     * Draws page content into [canvas] whose current matrix maps page points → pixels ([toScreen] is that same
     * matrix, passed so Ink can choose anti-aliasing). [w]×[h] = page size in points. [clip] (page points, null =
     * whole page) skips everything outside it: tiles and the screen only draw what they show. [highlights] false
     * leaves highlighter strokes out (PDF/photo pages draw them between the backdrop and the ink layer). [tapes] false
     * leaves the strips above the ink out: the editor draws them itself, because a tap lifts them.
     */
    fun draw(
        canvas: Canvas, paper: Paper, w: Float, h: Float, strokes: List<InkStroke>, toScreen: Matrix, withPaper: Boolean = true,
        objects: List<PageObject> = emptyList(), ctx: ObjectContext = ObjectContext.None,
        light: Boolean = !withPaper || HighlightBlend.isLight(paperLuminance(paper)),
        clip: RectF? = null, highlights: Boolean = true, tapes: Boolean = true,
    ) {
        if (withPaper) drawPaper(canvas, paper, w, h, clip)
        ObjectRegistry.drawAll(canvas, objects, ctx, clip)
        if (highlights) drawHighlights(canvas, w, h, strokes, toScreen, light, clip)
        drawPens(canvas, strokes, toScreen, clip)
        if (tapes) ObjectRegistry.drawOver(canvas, objects, ctx)
    }

    fun paperLuminance(paper: Paper) = HighlightBlend.luminance(paperArgb(paper))

    fun paperArgb(paper: Paper) = PaperColors.all[paper.colorIndex.coerceIn(0, PaperColors.all.lastIndex)].toArgb()

    /** Paper colour and pattern; with a [clip] only the lines and dots inside it are issued (positions unchanged). */
    fun drawPaper(canvas: Canvas, paper: Paper, w: Float, h: Float, clip: RectF? = null) {
        fill.color = paperArgb(paper)
        canvas.drawRect(0f, 0f, w, h, fill)
        val x0 = (clip?.left ?: 0f) - PAD; val x1 = (clip?.right ?: w) + PAD
        val y0 = (clip?.top ?: 0f) - PAD; val y1 = (clip?.bottom ?: h) + PAD
        val mm = PageLayout.PAGE_W / A4_WIDTH_MM
        line.strokeWidth = 0.6f
        when (paper.style) {
            PaperStyle.BLANK -> Unit
            PaperStyle.LINED -> {
                line.color = PaperColors.line(paper.colorIndex).toArgb()
                val step = LINE_MM * mm * paper.density.factor
                var y = step * 2
                while (y < h) { if (y in y0..y1) canvas.drawLine(0f, y, w, y, line); y += step }
            }
            PaperStyle.GRID -> {
                line.color = PaperColors.grid(paper.colorIndex).toArgb()
                val step = GRID_MM * mm * paper.density.factor
                var y = step
                while (y < h) { if (y in y0..y1) canvas.drawLine(0f, y, w, y, line); y += step }
                var x = step
                while (x < w) { if (x in x0..x1) canvas.drawLine(x, 0f, x, h, line); x += step }
            }
            PaperStyle.DOTS -> {
                dot.color = PaperColors.grid(paper.colorIndex).toArgb()
                val step = GRID_MM * mm * paper.density.factor
                var y = step
                while (y < h) {
                    if (y in y0..y1) {
                        var x = step
                        while (x < w) { if (x in x0..x1) canvas.drawCircle(x, y, 0.8f, dot); x += step }
                    }
                    y += step
                }
            }
        }
    }

    /**
     * Order on a page: paper → PDF/photo → objects → highlighter layer (blended with everything below, see
     * [HighlightBlend]) → pen ink, so the user's own ink is never under a highlight.
     */
    fun drawInk(canvas: Canvas, w: Float, h: Float, strokes: List<InkStroke>, toScreen: Matrix, light: Boolean = true, clip: RectF? = null) {
        drawHighlights(canvas, w, h, strokes, toScreen, light, clip)
        drawPens(canvas, strokes, toScreen, clip)
    }

    /**
     * The highlighter layer, only as large as the visible highlight strokes (a full-page layer at 6x zoom cost a
     * 48 MB allocation per frame, QA §I.6.1). Pixels are the same: nothing is drawn outside those bounds anyway.
     */
    fun drawHighlights(canvas: Canvas, w: Float, h: Float, strokes: List<InkStroke>, toScreen: Matrix, light: Boolean, clip: RectF? = null) {
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        for (i in strokes.indices) {
            val s = strokes[i]
            if (s.tool != InkTool.HIGHLIGHTER || !visible(s, clip)) continue
            val k = s.bounds
            if (k[0] < l) l = k[0]; if (k[1] < t) t = k[1]; if (k[2] > r) r = k[2]; if (k[3] > b) b = k[3]
        }
        if (l > r) return
        layer.set(maxOf(l - PAD, 0f), maxOf(t - PAD, 0f), minOf(r + PAD, w), minOf(b + PAD, h))
        if (clip != null && !layer.intersect(clip.left - PAD, clip.top - PAD, clip.right + PAD, clip.bottom + PAD)) return
        if (layer.isEmpty) return
        val save = canvas.saveLayer(layer, if (light) lightBlend else darkBlend)
        for (i in strokes.indices) {
            val s = strokes[i]
            if (s.tool == InkTool.HIGHLIGHTER && visible(s, clip)) painter.draw(canvas, s, toScreen)
        }
        canvas.restoreToCount(save)
    }

    fun drawPens(canvas: Canvas, strokes: List<InkStroke>, toScreen: Matrix, clip: RectF? = null) {
        for (i in strokes.indices) {
            val s = strokes[i]
            if (s.tool != InkTool.HIGHLIGHTER && visible(s, clip)) painter.draw(canvas, s, toScreen)
        }
    }

    /** Layer paint for highlights over a light or dark background (shared with the page layers). */
    fun blend(light: Boolean): Paint = if (light) lightBlend else darkBlend

    /** Off-screen render for thumbnails/widgets/export: [pxWidth] wide bitmap of a page ([withPaper] false = transparent, for PDF pages). */
    fun renderBitmap(
        paper: Paper, w: Float, h: Float, strokes: List<InkStroke>, pxWidth: Int, withPaper: Boolean = true,
        objects: List<PageObject> = emptyList(), ctx: ObjectContext = ObjectContext.None,
        light: Boolean = !withPaper || HighlightBlend.isLight(paperLuminance(paper)), tapes: Boolean = true,
    ): Bitmap {
        val s = pxWidth / w
        val bmp = Bitmap.createBitmap(pxWidth, (h * s).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        tmp.setScale(s, s)
        c.concat(tmp)
        draw(c, paper, w, h, strokes, tmp, withPaper, objects, ctx, light, tapes = tapes)
        return bmp
    }

    companion object {
        const val A4_WIDTH_MM = 210f
        const val LINE_MM = 8f
        const val GRID_MM = 5f
        /** Points of slack around clip tests (anti-aliasing, brush tips slightly outside the stored bounds). */
        const val PAD = 2f

        /** Distance between the rows of ruled, grid or dotted paper; 0 = blank. */
        fun rowStep(paper: Paper): Float = PageLayout.PAGE_W / A4_WIDTH_MM * paper.density.factor * when (paper.style) {
            PaperStyle.BLANK -> 0f
            PaperStyle.LINED -> LINE_MM
            PaperStyle.GRID, PaperStyle.DOTS -> GRID_MM
        }

        /** Whether [s] can touch [clip] (null = everything is visible). */
        fun visible(s: InkStroke, clip: RectF?): Boolean {
            if (clip == null) return true
            val k = s.bounds
            return k[2] >= clip.left - PAD && k[0] <= clip.right + PAD && k[3] >= clip.top - PAD && k[1] <= clip.bottom + PAD
        }
    }
}
