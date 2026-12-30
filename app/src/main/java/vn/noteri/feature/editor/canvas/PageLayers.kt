package vn.noteri.feature.editor.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.editor.objects.PageObject

/**
 * Cached page bitmaps (the pre-P18 pipeline, kept because it never costs the main thread anything while writing,
 * panning or zooming). A page is rendered off the main thread at a zoom bucket (1×, 2×, 3×… the fit-width scale,
 * capped by memory) and then only drawn (scaled) while the user pans or zooms; after the gesture settles the view
 * asks again at the new bucket, so ink is never visibly pixelated once the zoom rests (slightly soft while moving).
 * Appending a stroke draws just that stroke into the existing bitmap on the main thread (no full re-render, no
 * flicker when Ink hands the wet stroke over).
 */
class PageLayers(
    private val scope: CoroutineScope,
    private val maxPixels: Int,
    private val onReady: () -> Unit,
) {
    class Entry(
        var bitmap: Bitmap?,
        var pxPerPt: Float,
        var version: Int,
        var job: Job? = null,
        var wantedVersion: Int = -1,
        var wantedScale: Float = 0f,
        /** False on PDF/photo pages: highlighters are drawn by the view between the backdrop and this bitmap. */
        var highlights: Boolean = true,
    )

    private val entries = HashMap<Int, Entry>()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val mainRenderer by lazy { PageRenderer() }
    private val m = Matrix()
    private val tls = ThreadLocal<PageRenderer>()

    /** Bucketed px/pt for a view zoom of [wantedPxPerPt]; [fit] is the fit-width scale. Capped so one page stays within [maxPixels]. */
    fun scaleFor(wantedPxPerPt: Float, fit: Float, w: Float, h: Float): Float {
        val cap = kotlin.math.sqrt(maxPixels / (w * h))
        return minOf(bucket(wantedPxPerPt, fit), cap).coerceAtLeast(0.25f)
    }

    /** Makes sure [page] will be (or is) rendered at [pxPerPt] for [version]. */
    fun request(
        page: Int, version: Int, pxPerPt: Float, paper: Paper, w: Float, h: Float, withPaper: Boolean = true, light: Boolean = true, strokes: () -> List<InkStroke>,
        objects: () -> List<PageObject> = { emptyList() }, ctx: ObjectContext = ObjectContext.None,
    ) {
        val e = entries.getOrPut(page) { Entry(null, 0f, -1) }
        if (!needsRender(e, version, pxPerPt)) return
        if (e.job?.isActive == true && e.wantedVersion == version && e.wantedScale == pxPerPt) return
        e.job?.cancel()
        e.wantedVersion = version; e.wantedScale = pxPerPt; e.highlights = withPaper
        val snapshot = strokes().let { all -> if (withPaper) all.toList() else all.filter { it.tool != InkTool.HIGHLIGHTER } }
        val objSnapshot = objects().toList()
        e.job = scope.launch {
            val bmp = withContext(RENDER) {
                val r = tls.get() ?: PageRenderer().also { tls.set(it) }
                r.renderBitmap(paper, w, h, snapshot, (w * pxPerPt).toInt().coerceAtLeast(1), withPaper, objSnapshot, ctx, light, tapes = false, page = page)
            }
            // Old bitmap is left to the GC: the render thread may still be drawing the previous frame with it.
            e.bitmap = bmp; e.pxPerPt = pxPerPt; e.version = version
            onReady()
        }
    }

    /** Draws one new stroke into the page bitmap if it is current at [fromVersion]; returns false otherwise. */
    fun append(page: Int, fromVersion: Int, toVersion: Int, stroke: InkStroke, w: Float, h: Float, light: Boolean = true): Boolean {
        val e = entries[page] ?: return false
        val bmp = e.bitmap ?: return false
        if (e.version != fromVersion || !bmp.isMutable) return false
        if (e.highlights || stroke.tool != InkTool.HIGHLIGHTER) {
            val c = Canvas(bmp)
            m.setScale(e.pxPerPt, e.pxPerPt)
            c.concat(m)
            mainRenderer.drawInk(c, w, h, listOf(stroke), m, light)
        }
        e.version = toVersion
        if (e.wantedVersion == fromVersion) e.wantedVersion = toVersion
        return true
    }

    /** Draws the cached bitmap into the page's on-screen rect; returns false if nothing is cached yet. */
    fun draw(canvas: Canvas, page: Int, left: Float, top: Float, right: Float, bottom: Float): Boolean {
        val bmp = entries[page]?.bitmap ?: return false
        canvas.save()
        canvas.translate(left, top)
        canvas.scale((right - left) / bmp.width, (bottom - top) / bmp.height)
        canvas.drawBitmap(bmp, 0f, 0f, bitmapPaint)
        canvas.restore()
        return true
    }

    /** Marks [page] out of date (re-rendered on the next draw). */
    fun forget(page: Int) { entries[page]?.let { it.version = -1; it.wantedVersion = -1; it.job?.cancel() } }

    fun hasAny(page: Int) = entries[page]?.bitmap != null

    fun hasCurrent(page: Int, version: Int) = entries[page]?.let { it.bitmap != null && it.version == version } == true

    /** Frees bitmaps of pages outside [first]..[last] (the view keeps visible ±1). */
    fun trim(first: Int, last: Int) {
        val it = entries.entries.iterator()
        while (it.hasNext()) {
            val (p, e) = it.next()
            if (p < first || p > last) { e.job?.cancel(); it.remove() }
        }
    }

    /** Page indices shifted (page added/deleted): drop everything. */
    fun clear() = trim(Int.MAX_VALUE, Int.MIN_VALUE)

    companion object {
        private val RENDER = Dispatchers.Default.limitedParallelism(2)

        /** Re-render for a new version, when the zoom needs more pixels, or when the bitmap holds over 2× what is needed. */
        fun needsRender(e: Entry, version: Int, pxPerPt: Float) =
            e.bitmap == null || e.version != version || e.pxPerPt < pxPerPt - 0.001f || e.pxPerPt > pxPerPt * 2.01f

        /** 1×, 2×, 3×… of the fit-width scale ([fit]) at or above [pxPerPt]; never below 1×. */
        fun bucket(pxPerPt: Float, fit: Float): Float {
            val f = fit.coerceAtLeast(0.1f)
            val k = kotlin.math.ceil(pxPerPt / f - 0.02f).coerceAtLeast(1f)
            return f * k
        }
    }
}

/** The pre-P28 draw path over [PageLayers] (whole-page bitmaps), used when [RenderCache.TILED] is false. */
class LegacyPageCache(private val layers: PageLayers) : PageCache {
    private val vector by lazy { PageRenderer() }

    override fun draw(canvas: Canvas, f: PageFrame) {
        val p = f.page; val src = f.source
        if (f.settled || !layers.hasCurrent(p, f.version)) {
            layers.request(p, f.version, layers.scaleFor(f.scale, f.fit, f.w, f.h), src.paper, f.w, f.h, !f.pdf, f.light,
                { src.strokes(p) }, { src.objects(p) }, src.workerContext)
        }
        val strokes = src.strokes(p)
        val vectorNow = !layers.hasCurrent(p, f.version) && !(strokes.size > TileLayers.VECTOR_LIMIT && layers.hasAny(p))
        if (vectorNow) {
            canvas.save()
            canvas.clipRect(f.l, f.t, f.r, f.b)
            canvas.concat(f.toScreen)
            vector.draw(canvas, src.paper, f.w, f.h, strokes, f.toScreen, !f.pdf, src.objects(p), src.mainContext, f.light, highlights = !f.pdf, tapes = false, page = f.page)
            canvas.restore()
        } else layers.draw(canvas, p, f.l, f.t, f.r, f.b)
    }

    override fun append(page: Int, from: Int, to: Int, stroke: InkStroke, w: Float, h: Float, light: Boolean) =
        layers.append(page, from, to, stroke, w, h, light)

    override fun advance(page: Int, from: Int, to: Int) = Unit
    override fun invalidate(page: Int, l: Float, t: Float, r: Float, b: Float) = layers.forget(page)
    override fun trim(first: Int, last: Int) = layers.trim(first, last)
    override fun clear() = layers.clear()
    override fun release() = layers.clear()
}
