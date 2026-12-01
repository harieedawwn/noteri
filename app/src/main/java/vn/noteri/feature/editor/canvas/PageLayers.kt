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
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.editor.objects.PageObject

/**
 * Cached page bitmaps. A page is rendered off the main thread at a quantised pixel scale and then only drawn
 * (scaled) while the user pans or zooms; after the gesture settles the view asks again at the new scale.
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
    )

    private val entries = HashMap<Int, Entry>()
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val mainRenderer by lazy { PageRenderer() }
    private val m = Matrix()
    private val tls = ThreadLocal<PageRenderer>()

    /** Cap so the biggest page bitmap stays within [maxPixels]. */
    fun scaleFor(wantedPxPerPt: Float, w: Float, h: Float): Float {
        val cap = kotlin.math.sqrt(maxPixels / (w * h))
        return quantise(minOf(wantedPxPerPt, cap))
    }

    /** Makes sure [page] will be (or is) rendered at [pxPerPt] for [version]. */
    fun request(
        page: Int, version: Int, pxPerPt: Float, paper: Paper, w: Float, h: Float, withPaper: Boolean = true, strokes: () -> List<InkStroke>,
        objects: () -> List<PageObject> = { emptyList() }, ctx: ObjectContext = ObjectContext.None,
    ) {
        val e = entries.getOrPut(page) { Entry(null, 0f, -1) }
        if (!needsRender(e, version, pxPerPt)) return
        if (e.job?.isActive == true && e.wantedVersion == version && e.wantedScale == pxPerPt) return
        e.job?.cancel()
        e.wantedVersion = version; e.wantedScale = pxPerPt
        val snapshot = strokes().toList()
        val objSnapshot = objects().toList()
        e.job = scope.launch {
            val bmp = withContext(RENDER) {
                val r = tls.get() ?: PageRenderer().also { tls.set(it) }
                r.renderBitmap(paper, w, h, snapshot, (w * pxPerPt).toInt().coerceAtLeast(1), withPaper, objSnapshot, ctx)
            }
            // Old bitmap is left to the GC: the render thread may still be drawing the previous frame with it.
            e.bitmap = bmp; e.pxPerPt = pxPerPt; e.version = version
            onReady()
        }
    }

    /** Draws one new stroke into the page bitmap if it is current at [fromVersion]; returns false otherwise. */
    fun append(page: Int, fromVersion: Int, toVersion: Int, stroke: InkStroke, w: Float, h: Float): Boolean {
        val e = entries[page] ?: return false
        val bmp = e.bitmap ?: return false
        if (e.version != fromVersion || !bmp.isMutable) return false
        val c = Canvas(bmp)
        m.setScale(e.pxPerPt, e.pxPerPt)
        c.concat(m)
        mainRenderer.drawInk(c, w, h, listOf(stroke), m)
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

        fun needsRender(e: Entry, version: Int, pxPerPt: Float) =
            e.bitmap == null || e.version != version || kotlin.math.abs(e.pxPerPt - pxPerPt) > 0.001f

        /** Quarter steps of px/pt so tiny zoom changes reuse the same bitmap. */
        fun quantise(pxPerPt: Float): Float = (kotlin.math.ceil(pxPerPt * 4f) / 4f).coerceAtLeast(0.25f)
    }
}
