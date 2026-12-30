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
import vn.noteri.core.design.paper.MarkPainter
import vn.noteri.feature.editor.objects.Answers
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.editor.objects.ObjectRegistry
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.PagePaper

/**
 * Draws one page (paper colour, vector pattern, ink) in page-local points. Shared by the editor's cached page
 * layers, library thumbnails, widgets and export, so every surface shows the page the same way.
 * Not thread-safe (reuses paints): one instance per thread/owner.
 */
class PageRenderer(val painter: StrokePainter = InkRuntime.painter()) {
    private val fill = Paint()
    private val lightBlend = HighlightBlend.paint(light = true)
    private val darkBlend = HighlightBlend.paint(light = false)
    private val tmp = Matrix()
    private val layer = RectF()
    private val marks = MarkPainter()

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
        light: Boolean = !withPaper || HighlightBlend.isLight(paperLuminance(PagePaper.own(objects) ?: paper)),
        clip: RectF? = null, highlights: Boolean = true, tapes: Boolean = true, page: Int = 0,
    ) {
        val own = PagePaper.own(objects)
        // A page that brings its own paper is the first (and only) page of that form.
        if (withPaper) drawPaper(canvas, own ?: paper, w, h, clip, if (own != null) 0 else page)
        drawAnswers(canvas, objects, own ?: paper, w, clip)
        ObjectRegistry.drawAll(canvas, objects, ctx, clip)
        if (highlights) drawHighlights(canvas, w, h, strokes, toScreen, light, clip)
        drawPens(canvas, strokes, toScreen, clip)
        if (tapes) ObjectRegistry.drawOver(canvas, objects, ctx)
    }

    private fun drawAnswers(canvas: Canvas, objects: List<PageObject>, paper: Paper, w: Float, clip: RectF?) {
        val a = Answers.on(objects) ?: return
        val layout = a.layout
        if (layout != null && a.style == paper.style) marks.draw(canvas, layout, a.values, a.tally, paper.colorIndex, w, clip)
    }

    fun paperLuminance(paper: Paper) = HighlightBlend.luminance(paperArgb(paper))

    fun paperArgb(paper: Paper) = PaperColors.all[paper.colorIndex.coerceIn(0, PaperColors.all.lastIndex)].toArgb()

    /** Paper colour and pattern; with a [clip] only the ruling inside it is issued (positions unchanged). [page] 0 carries a form's header. */
    fun drawPaper(canvas: Canvas, paper: Paper, w: Float, h: Float, clip: RectF? = null, page: Int = 0) {
        fill.color = paperArgb(paper)
        canvas.drawRect(0f, 0f, w, h, fill)
        vn.noteri.core.design.paper.PaperArt.draw(canvas, paper, w, h, page, clip, HAIR)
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
        light: Boolean = !withPaper || HighlightBlend.isLight(paperLuminance(PagePaper.own(objects) ?: paper)), tapes: Boolean = true, page: Int = 0,
    ): Bitmap {
        val s = pxWidth / w
        val bmp = Bitmap.createBitmap(pxWidth, (h * s).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        tmp.setScale(s, s)
        c.concat(tmp)
        draw(c, paper, w, h, strokes, tmp, withPaper, objects, ctx, light, tapes = tapes, page = page)
        return bmp
    }

    companion object {
        const val A4_WIDTH_MM = 210f
        /** Thinnest printed line, in page points. */
        const val HAIR = 0.5f
        /** Points of slack around clip tests (anti-aliasing, brush tips slightly outside the stored bounds). */
        const val PAD = 2f

        /** Distance between the written rows of a paper in points; 0 = it has none. */
        fun rowStep(paper: Paper): Float = PageLayout.PAGE_W / A4_WIDTH_MM * vn.noteri.core.design.paper.PaperArt.rowMm(paper)

        /** Whether [s] can touch [clip] (null = everything is visible). */
        fun visible(s: InkStroke, clip: RectF?): Boolean {
            if (clip == null) return true
            val k = s.bounds
            return k[2] >= clip.left - PAD && k[0] <= clip.right + PAD && k[3] >= clip.top - PAD && k[1] <= clip.bottom + PAD
        }
    }
}
