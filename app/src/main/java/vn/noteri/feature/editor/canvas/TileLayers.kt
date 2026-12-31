package vn.noteri.feature.editor.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.SparseArray
import kotlinx.coroutines.CoroutineDispatcher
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
 * Dry ink in 512 px tiles at the zoom bucket (QA §I.6.1). Only tiles on screen (± one when the view rests) exist;
 * memory is an LRU bounded by [budgetBytes]. A new stroke is drawn off the main thread into a copy of the few tiles
 * it touches, then swapped in; until then it is drawn over those tiles as a vector, so nothing flickers when Ink
 * hands the wet stroke over. While a pan/zoom runs the tiles are only scaled; the new bucket is rendered after the
 * view settles, the old tiles showing until then. Pixels equal the whole-page bitmap of [PageLayers]: same scale,
 * whole-pixel offsets.
 */
class TileLayers(
    private val scope: CoroutineScope,
    private val budgetBytes: Long,
    private val onReady: () -> Unit,
    private val render: CoroutineDispatcher = RENDER,
) : PageCache {
    class Tile(val col: Int, val row: Int, val x: Int, val y: Int, val w: Int, val h: Int) {
        var bmp: Bitmap? = null
        /** Version that [bmp] plus [pending] show; [want] = what a running full render will show. */
        var ver = STALE; var want = STALE
        var gen = 0
        var job: Job? = null
        var flushing = false
        val pending = ArrayList<InkStroke>(2)
        var used = 0L
        val busy get() = job?.isActive == true
    }

    private class Entry {
        var bucket = 0f; var s = 0f; var pxW = 0; var pxH = 0
        var w = 0f; var h = 0f
        var version = STALE
        var tiles = SparseArray<Tile>()
        var old: SparseArray<Tile>? = null
        var oldPxW = 0; var oldPxH = 0
        var highlights = true; var light = true
        var fresh = true
        /** Bumps when what the tiles must show changes; snapshots for workers follow it. */
        var gen = 0; var snapGen = -1
        var snapStrokes: List<InkStroke> = emptyList(); var snapObjects: List<PageObject> = emptyList()
    }

    private val entries = SparseArray<Entry>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val vector by lazy { PageRenderer() }
    private val dst = RectF()
    private val clip = RectF()
    private var frame = 1L

    var bytes = 0L; private set
    /** Full tile renders and stroke appends started (tests check that an append touches only its tiles). */
    var renders = 0; private set
    var appends = 0; private set
    /** Largest bitmap this cache allocated, in pixels (tests: never a whole page). */
    var largestPixels = 0; private set

    override fun draw(canvas: Canvas, f: PageFrame) {
        val e = entries[f.page] ?: Entry().also { entries.put(f.page, it) }
        val bucket = PageLayers.bucket(f.scale, f.fit)
        if (e.bucket != bucket && (f.settled || e.tiles.size() == 0) || e.w != f.w || e.h != f.h) rescale(e, bucket, f.w, f.h)
        if (e.version != f.version) { e.version = f.version; e.gen++; forTiles(e.tiles) { invalidateTile(it) } }
        e.highlights = !f.pdf; e.light = f.light
        val n = RenderCache.TILE.toFloat()
        val cols = (e.pxW - 1) / RenderCache.TILE; val rows = (e.pxH - 1) / RenderCache.TILE
        val c0 = (f.visible.left * e.s / n).toInt().coerceIn(0, cols); val c1 = (f.visible.right * e.s / n).toInt().coerceIn(0, cols)
        val r0 = (f.visible.top * e.s / n).toInt().coerceIn(0, rows); val r1 = (f.visible.bottom * e.s / n).toInt().coerceIn(0, rows)
        val ring = if (f.settled) 1 else 0
        for (row in maxOf(r0 - ring, 0)..minOf(r1 + ring, rows)) for (col in maxOf(c0 - ring, 0)..minOf(c1 + ring, cols)) {
            val t = tile(e, col, row)
            t.used = frame
            if (t.ver != e.version && !t.busy) launchRender(e, t, f)
        }
        val sx = (f.r - f.l) / e.pxW; val sy = (f.b - f.t) / e.pxH
        val vectorOk = f.source.strokes(f.page).size <= VECTOR_LIMIT
        var allCurrent = true
        e.fresh = true
        for (row in r0..r1) for (col in c0..c1) {
            val t = tile(e, col, row)
            dst.set(f.l + t.x * sx, f.t + t.y * sy, f.l + (t.x + t.w) * sx, f.t + (t.y + t.h) * sy)
            val bmp = t.bmp
            when {
                bmp != null && t.ver == e.version -> drawTile(canvas, t, bmp, f, e)
                vectorOk -> drawVector(canvas, f, e, t)
                bmp != null -> { drawTile(canvas, t, bmp, f, e); e.fresh = false }
                !drawOld(canvas, e, f) -> drawVector(canvas, f, e, t)
                else -> e.fresh = false
            }
            if (bmp == null || t.ver != e.version) allCurrent = false
        }
        if (allCurrent && e.old != null) dropOld(e)
    }

    override fun fresh(page: Int) = entries[page]?.fresh != false

    private fun drawTile(canvas: Canvas, t: Tile, bmp: Bitmap, f: PageFrame, e: Entry) {
        canvas.drawBitmap(bmp, null, dst, paint)
        if (t.pending.isEmpty()) return
        canvas.save()
        canvas.clipRect(dst)
        canvas.concat(f.toScreen)
        vector.drawInk(canvas, f.w, f.h, t.pending, f.toScreen, e.light)
        canvas.restore()
    }

    /** The slot of [t] drawn as vectors on the main thread (small pages, until its bitmap arrives). */
    private fun drawVector(canvas: Canvas, f: PageFrame, e: Entry, t: Tile) {
        clip.set(t.x / e.s, t.y / e.s, (t.x + t.w) / e.s, (t.y + t.h) / e.s)
        if (!clip.intersect(f.visible)) return
        canvas.save()
        canvas.clipRect(dst)
        canvas.concat(f.toScreen)
        val src = f.source
        vector.draw(canvas, src.paper, f.w, f.h, src.strokes(f.page), f.toScreen, !f.pdf, src.objects(f.page), src.mainContext,
            f.light, clip, highlights = !f.pdf, tapes = false, page = f.page)
        canvas.restore()
    }

    /** Tiles of the previous zoom bucket under the slot [dst]; false when there are none. */
    private fun drawOld(canvas: Canvas, e: Entry, f: PageFrame): Boolean {
        val old = e.old ?: return false
        val sx = (f.r - f.l) / e.oldPxW; val sy = (f.b - f.t) / e.oldPxH
        var any = false
        canvas.save()
        canvas.clipRect(dst)
        val slotL = dst.left; val slotT = dst.top; val slotR = dst.right; val slotB = dst.bottom
        for (i in 0 until old.size()) {
            val o = old.valueAt(i); val bmp = o.bmp ?: continue
            dst.set(f.l + o.x * sx, f.t + o.y * sy, f.l + (o.x + o.w) * sx, f.t + (o.y + o.h) * sy)
            if (dst.right < slotL || dst.left > slotR || dst.bottom < slotT || dst.top > slotB) continue
            canvas.drawBitmap(bmp, null, dst, paint); any = true
        }
        canvas.restore()
        dst.set(slotL, slotT, slotR, slotB)
        return any
    }

    private fun tile(e: Entry, col: Int, row: Int): Tile {
        val key = row * KEY_ROW + col
        e.tiles[key]?.let { return it }
        val x = col * RenderCache.TILE; val y = row * RenderCache.TILE
        return Tile(col, row, x, y, minOf(RenderCache.TILE, e.pxW - x), minOf(RenderCache.TILE, e.pxH - y)).also { e.tiles.put(key, it) }
    }

    private fun rescale(e: Entry, bucket: Float, w: Float, h: Float) {
        dropOld(e)
        var keep = false
        forTiles(e.tiles) { it.job?.cancel(); if (it.bmp != null) keep = true }
        if (keep && e.w == w && e.h == h) { e.old = e.tiles; e.oldPxW = e.pxW; e.oldPxH = e.pxH } else forTiles(e.tiles) { release(it) }
        e.tiles = SparseArray()
        e.bucket = bucket; e.w = w; e.h = h
        e.pxW = (w * bucket).toInt().coerceAtLeast(1); e.s = e.pxW / w; e.pxH = (h * e.s).toInt().coerceAtLeast(1)
    }

    private fun dropOld(e: Entry) { e.old?.let { forTiles(it) { t -> release(t) } }; e.old = null }

    private fun launchRender(e: Entry, t: Tile, f: PageFrame) {
        if (e.snapGen != e.gen) {
            val all = f.source.strokes(f.page)
            e.snapStrokes = if (f.pdf) all.filter { it.tool != InkTool.HIGHLIGHTER } else all.toList()
            e.snapObjects = f.source.objects(f.page).toList()
            e.snapGen = e.gen
        }
        val g = t.gen; t.want = e.version
        val strokes = e.snapStrokes; val objects = e.snapObjects
        val paper = f.source.paper; val ctx = f.source.workerContext
        val s = e.s; val w = f.w; val h = f.h; val withPaper = !f.pdf; val light = f.light; val page = f.page
        renders++
        largestPixels = maxOf(largestPixels, t.w * t.h)
        t.job = scope.launch {
            val bmp = withContext(render) { renderTile(renderer(), paper, w, h, s, t, strokes, objects, ctx, withPaper, light, page) }
            if (t.gen != g) return@launch
            setBitmap(t, bmp); t.ver = t.want; t.pending.clear()
            onReady()
        }
    }

    /** Draws [Tile.pending] into a copy of the tile off the main thread, then swaps it in. */
    private fun flush(e: Entry, t: Tile) {
        val src = t.bmp ?: return
        val list = ArrayList(t.pending)
        val g = t.gen; val s = e.s; val w = e.w; val h = e.h; val light = e.light
        t.flushing = true
        appends++
        t.job = scope.launch {
            val out = withContext(render) {
                val copy = src.copy(Bitmap.Config.ARGB_8888, true)
                val m = tileMatrix(s, t)
                val c = Canvas(copy); c.concat(m)
                renderer().drawInk(c, w, h, list, m, light)
                copy
            }
            if (t.gen != g) return@launch
            setBitmap(t, out)
            repeat(list.size) { t.pending.removeAt(0) }
            t.flushing = false
            if (t.pending.isNotEmpty()) flush(e, t)
            onReady()
        }
    }

    override fun append(page: Int, from: Int, to: Int, stroke: InkStroke, w: Float, h: Float, light: Boolean): Boolean {
        val e = entries[page] ?: return false
        if (e.version != from || e.tiles.size() == 0) return false
        if (!e.highlights && stroke.tool == InkTool.HIGHLIGHTER) { advance(page, from, to); return true }
        e.version = to; e.gen++
        val k = stroke.bounds; val n = RenderCache.TILE.toFloat(); val p = PageRenderer.PAD
        val c0 = ((k[0] - p) * e.s / n).toInt(); val c1 = ((k[2] + p) * e.s / n).toInt()
        val r0 = ((k[1] - p) * e.s / n).toInt(); val r1 = ((k[3] + p) * e.s / n).toInt()
        forTiles(e.tiles) { t ->
            if (t.col !in c0..c1 || t.row !in r0..r1) {
                if (t.ver == from) t.ver = to
                if (t.want == from) t.want = to
            } else if (t.ver == from && t.bmp != null && (!t.busy || t.flushing)) {
                t.pending += stroke; t.ver = to
                if (!t.flushing) flush(e, t)
            } else invalidateTile(t)
        }
        return true
    }

    override fun advance(page: Int, from: Int, to: Int) {
        val e = entries[page] ?: return
        if (e.version != from) return
        e.version = to; e.gen++
        forTiles(e.tiles) { t -> if (t.ver == from) t.ver = to; if (t.want == from) t.want = to }
    }

    override fun invalidate(page: Int, l: Float, t: Float, r: Float, b: Float) {
        val e = entries[page] ?: return
        e.gen++
        val n = RenderCache.TILE.toFloat(); val p = PageRenderer.PAD
        val c0 = ((l - p) * e.s / n).toInt(); val c1 = ((r + p) * e.s / n).toInt()
        val r0 = ((t - p) * e.s / n).toInt(); val r1 = ((b + p) * e.s / n).toInt()
        forTiles(e.tiles) { if (it.col in c0..c1 && it.row in r0..r1) invalidateTile(it) }
    }

    private fun invalidateTile(t: Tile) {
        t.gen++; t.job?.cancel(); t.job = null; t.flushing = false
        t.pending.clear(); t.ver = STALE; t.want = STALE
    }

    override fun trim(first: Int, last: Int) {
        for (i in entries.size() - 1 downTo 0) {
            val p = entries.keyAt(i)
            if (p < first || p > last) { val e = entries.valueAt(i); dropOld(e); forTiles(e.tiles) { release(it) }; entries.removeAt(i) }
        }
        while (bytes > budgetBytes && evictOne()) Unit
        frame++
    }

    /** Frees the least recently drawn tile that is not on screen now (old buckets first); false when none is left. */
    private fun evictOne(): Boolean {
        var best: Tile? = null; var bestMap: SparseArray<Tile>? = null
        for (i in 0 until entries.size()) {
            val e = entries.valueAt(i)
            e.old?.let { old -> if (old.size() > 0) { best = old.valueAt(0); bestMap = old } }
            if (best != null) break
            forTiles(e.tiles) { t -> if (t.bmp != null && t.used < frame && (best == null || t.used < best!!.used)) { best = t; bestMap = e.tiles } }
        }
        val t = best ?: return false
        val map = bestMap!!
        map.removeAt(map.indexOfValue(t))
        release(t)
        return true
    }

    private fun release(t: Tile) {
        t.gen++; t.job?.cancel(); t.job = null
        t.bmp?.let { bytes -= it.allocationByteCount }
        // Not recycled: the render thread may still be drawing the last frame with it.
        t.bmp = null; t.pending.clear()
    }

    private fun setBitmap(t: Tile, bmp: Bitmap) {
        bytes += bmp.allocationByteCount - (t.bmp?.allocationByteCount ?: 0)
        t.bmp = bmp
    }

    /** Tests: the current tiles of [page] (zoom bucket px/pt in [Tile.x] units = [scaleOf]). */
    internal fun tilesOf(page: Int): List<Tile> = entries[page]?.tiles?.let { m -> List(m.size()) { m.valueAt(it) } } ?: emptyList()
    internal fun scaleOf(page: Int): Float = entries[page]?.s ?: 0f

    override fun clear() = trim(Int.MAX_VALUE, Int.MIN_VALUE)

    override fun release() = clear()

    private inline fun forTiles(map: SparseArray<Tile>, action: (Tile) -> Unit) { for (i in 0 until map.size()) action(map.valueAt(i)) }

    companion object {
        private val RENDER = Dispatchers.Default.limitedParallelism(2)
        private val tls = ThreadLocal<PageRenderer>()
        const val STALE = Int.MIN_VALUE
        /** Above this many strokes a stale tile is shown until the fresh one arrives, instead of vectors. */
        const val VECTOR_LIMIT = 800
        private const val KEY_ROW = 4096

        private fun renderer(): PageRenderer = tls.get() ?: PageRenderer().also { tls.set(it) }

        private fun tileMatrix(s: Float, t: Tile) = Matrix().apply { setScale(s, s); postTranslate(-t.x.toFloat(), -t.y.toFloat()) }

        /** One tile of a page at [s] px per point: the same pixels as that part of a whole-page bitmap at [s]. */
        fun renderTile(
            r: PageRenderer, paper: Paper, w: Float, h: Float, s: Float, t: Tile, strokes: List<InkStroke>,
            objects: List<PageObject>, ctx: ObjectContext, withPaper: Boolean, light: Boolean, page: Int = 0,
        ): Bitmap {
            val bmp = Bitmap.createBitmap(t.w, t.h, Bitmap.Config.ARGB_8888)
            val m = tileMatrix(s, t)
            val c = Canvas(bmp)
            c.concat(m)
            val clip = RectF(t.x / s, t.y / s, (t.x + t.w) / s, (t.y + t.h) / s)
            r.draw(c, paper, w, h, strokes, m, withPaper, objects, ctx, light, clip, highlights = withPaper, tapes = false, page = page)
            return bmp
        }

        /** Budget for tile bitmaps: 1/8 of the app's heap class. */
        fun budgetBytes(memoryClassMb: Int): Long = memoryClassMb.toLong() * 1024 * 1024 / 8
    }
}
