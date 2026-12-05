package vn.noteri.feature.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.noteri.feature.editor.canvas.PageLayout
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs

/**
 * What the editor draws under the ink of a PDF document (pdf.md "Rendering"). Per PDF page there is one low-res
 * bitmap (fit-width at 1x) that always exists for the visible pages ±2, and 512 px tiles at the current zoom bucket
 * that fade in over it. Jobs for tiles that scrolled out of view are cancelled; results go into a byte-bounded LRU
 * and, for the low-res bitmaps, a webp disk cache. Main thread only; rendering happens on the [PdfSource] thread.
 *
 * [geom] is the document's live page list, so inserting a blank page needs only [reset].
 */
class PdfBackdrop(
    private val source: PdfSource,
    private val geom: List<PageGeom>,
    private val scope: CoroutineScope,
    private val cacheDir: File?,
    maxBytes: Long,
    private val worldWidth: Float = PageLayout.PAGE_W,
) : Backdrop {
    override var onChange: () -> Unit = {}
    override var reducedMotion = false
    override var paperArgb = Color.WHITE
    override var skeletonArgb = Color.LTGRAY
    override var gesturing = false

    private class Tile(
        val key: Long, val src: Int, val low: Boolean, val bucket: Int,
        val pw: Int, val ph: Int, val x: Int, val y: Int, val w: Int, val h: Int, val scale: Float,
    ) {
        var bmp: Bitmap? = null
        var shownAt = 0L
    }

    private val cache = BytesLru<Long, Tile>(maxBytes, { it.bmp?.allocationByteCount ?: 0 }) { _, t -> t.bmp = null }
    private val pending = HashMap<Long, Tile>()
    private var drawList = ArrayList<Tile>()
    private var stale = ArrayList<Tile>()
    private val scheduler = TileScheduler(scope, MAX_JOBS, { cache.contains(it) }, ::load)
    private var lastSig = Long.MIN_VALUE
    private var lastFitPx = 0f
    private var plannedFirst = -1; private var plannedLast = -1
    private var closed = false

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val fill = Paint()
    private val dst = RectF()
    private val size = IntArray(2)
    private val range = IntArray(4)
    private val tileRect = IntArray(4)

    val cachedBytes get() = cache.bytes
    val runningJobs get() = scheduler.runningCount

    /** Pages inserted or deleted: the next [update] re-plans. Cached bitmaps stay valid (they are keyed by PDF page). */
    override fun reset() { lastSig = Long.MIN_VALUE }

    /**
     * Plans what to render for the visible pages [first]..[last]. The visible world rectangle is
     * ([wx0],[wy0])–([wx1],[wy1]); [scale] and [fit] are screen px per world point now and when fitting the width.
     * Cheap when nothing relevant changed since the last call (no allocation).
     */
    override fun update(layout: PageLayout, first: Int, last: Int, wx0: Float, wy0: Float, wx1: Float, wy1: Float, scale: Float, fit: Float) {
        if (closed || first < 0 || fit <= 0f) return
        // Mid-gesture the planned tiles are only scaled; a re-plan waits for the settle unless other pages came into view.
        if (gesturing && lastSig != Long.MIN_VALUE && first == plannedFirst && last == plannedLast) return
        val ratio = scale / fit
        val bucket = if (TileMath.needsTiles(ratio)) TileMath.bucketFor(ratio).coerceAtLeast(1) else 0
        val fitPx = worldWidth * fit
        if (lastFitPx == 0f || abs(fitPx - lastFitPx) > lastFitPx * FIT_TOLERANCE) {
            lastFitPx = fitPx; cache.clear(); pending.clear(); scheduler.cancelAll(); lastSig = Long.MIN_VALUE
        }
        var sig = (first.toLong() * 1_000_003L + last) * 31L + bucket
        if (bucket > 0) for (p in first..minOf(last, geom.lastIndex)) {
            if (visibleTilesOf(layout, p, bucket, fitPx, wx0, wy0, wx1, wy1)) {
                sig = sig * 31L + (range[0] + range[1] * 64L + range[2] * 4096L + range[3] * 262144L)
            }
        }
        if (sig == lastSig) return
        lastSig = sig; plannedFirst = first; plannedLast = last
        plan(layout, first, last, bucket, fitPx, wx0, wy0, wx1, wy1)
    }

    private fun plan(layout: PageLayout, first: Int, last: Int, bucket: Int, fitPx: Float, wx0: Float, wy0: Float, wx1: Float, wy1: Float) {
        val want = ArrayList<Long>()
        val next = ArrayList<Tile>()
        fun add(t: Tile) { want += t.key; next += t }
        for (p in first..minOf(last, geom.lastIndex)) if (!geom[p].blank) add(lowTile(geom[p], fitPx))
        if (bucket > 0) for (p in first..minOf(last, geom.lastIndex)) {
            val g = geom[p]
            if (g.blank || !visibleTilesOf(layout, p, bucket, fitPx, wx0, wy0, wx1, wy1)) continue
            TileMath.pagePx(fitPx, bucket, g.widthPt, g.heightPt, size)
            for (ty in range[1]..range[3]) for (tx in range[0]..range[2]) add(hiTile(g, bucket, tx, ty, size[0], size[1]))
        }
        for (d in 1..PREFETCH_PAGES) {
            for (p in intArrayOf(first - d, last + d)) {
                if (p in geom.indices && !geom[p].blank) add(lowTile(geom[p], fitPx))
            }
        }
        if (next.any { !it.low && it.bmp == null }) {
            val keep = ArrayList<Tile>()
            for (t in drawList + stale) if (!t.low && t.bucket != bucket && t.bmp != null && keep.none { it.key == t.key }) keep += t
            stale = keep
        } else stale.clear()
        drawList = next
        scheduler.want(want)
    }

    private fun visibleTilesOf(layout: PageLayout, p: Int, bucket: Int, fitPx: Float, wx0: Float, wy0: Float, wx1: Float, wy1: Float): Boolean {
        val g = geom[p]
        if (g.blank || p >= layout.count) return false
        TileMath.pagePx(fitPx, bucket, g.widthPt, g.heightPt, size)
        val sx = size[0] / worldWidth
        val sy = size[1] / layout.height(p)
        val top = layout.top(p)
        return TileMath.visibleTiles(size[0], size[1], wx0 * sx, (wy0 - top) * sy, wx1 * sx, (wy1 - top) * sy, range)
    }

    private fun lowTile(g: PageGeom, fitPx: Float): Tile {
        val w = TileMath.lowResWidth(fitPx, g.widthPt, g.heightPt, LOW_MAX_PIXELS)
        val h = (w * g.heightPt / g.widthPt).toInt().coerceAtLeast(1)
        // The width is part of the key, so a rotation (new fit width) never reuses a wrong-sized bitmap.
        val key = TileMath.key(g.src, TileMath.LOW, w and 0xFFFF, 0)
        return cache[key] ?: pending.getOrPut(key) { Tile(key, g.src, true, 0, w, h, 0, 0, w, h, w / g.widthPt) }
    }

    private fun hiTile(g: PageGeom, bucket: Int, tx: Int, ty: Int, pw: Int, ph: Int): Tile {
        val key = TileMath.key(g.src, bucket, tx, ty)
        cache[key]?.let { return it }
        return pending.getOrPut(key) {
            TileMath.tileRect(tx, ty, pw, ph, tileRect)
            Tile(key, g.src, false, bucket, pw, ph, tileRect[0], tileRect[1], tileRect[2], tileRect[3], pw / g.widthPt)
        }
    }

    private suspend fun load(key: Long) {
        val t = pending[key] ?: return
        try {
            val bmp = (if (t.low) readDisk(t) else null) ?: Bitmap.createBitmap(t.w, t.h, Bitmap.Config.ARGB_8888).also {
                source.render(t.src, it, t.scale, t.x, t.y)
                if (t.low) writeDisk(t, it)
            }
            t.bmp = bmp
            t.shownAt = System.nanoTime()
            cache.put(key, t)
            if (stale.isNotEmpty() && drawList.all { it.low || it.bmp != null }) stale.clear()
            onChange()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A page that cannot render stays on its skeleton; retrying on every frame would spin.
            t.bmp = null
        } finally {
            pending.remove(key)
        }
    }

    private fun diskFile(t: Tile) = cacheDir?.let { File(it, "${t.src}-${t.w}.webp") }

    private suspend fun readDisk(t: Tile): Bitmap? {
        if (cacheDir == null) return null
        return withContext(Dispatchers.IO) {
            val f = diskFile(t)?.takeIf { it.exists() } ?: return@withContext null
            BitmapFactory.decodeFile(f.path)?.takeIf { it.width == t.w && it.height == t.h }
        }
    }

    private fun writeDisk(t: Tile, bmp: Bitmap) {
        val f = diskFile(t) ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                f.parentFile?.mkdirs()
                val out = ByteArrayOutputStream()
                @Suppress("DEPRECATION")
                val fmt = if (android.os.Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                // The bitmap may be evicted meanwhile; compressing a recycled-by-GC bitmap is still safe (we hold it).
                bmp.compress(fmt, DISK_QUALITY, out)
                val tmp = File(f.path + ".tmp")
                tmp.writeBytes(out.toByteArray())
                if (!tmp.renameTo(f)) tmp.delete()
            }
        }
    }

    /**
     * Draws PDF page [page] into the screen rectangle ([l],[t])–([r],[b]): paper, low-res bitmap or skeleton, then
     * the tiles. Returns false for an inserted blank page (the caller draws plain paper).
     */
    override fun draw(canvas: Canvas, page: Int, l: Float, t: Float, r: Float, b: Float): Boolean {
        val g = geom.getOrNull(page) ?: return false
        if (g.blank) return false
        fill.color = paperArgb
        canvas.drawRect(l, t, r, b, fill)
        var haveLow = false
        for (i in drawList.indices) {
            val tile = drawList[i]
            if (tile.src == g.src && tile.low && tile.bmp != null) { drawTile(canvas, tile, l, t, r, b, 255); haveLow = true }
        }
        if (!haveLow) skeleton(canvas, l, t, r, b)
        for (i in stale.indices) if (stale[i].src == g.src) drawTile(canvas, stale[i], l, t, r, b, 255)
        var animating = false
        val now = System.nanoTime()
        for (i in drawList.indices) {
            val tile = drawList[i]
            if (tile.src != g.src || tile.low || tile.bmp == null) continue
            val a = if (reducedMotion || gesturing) 255 else ((now - tile.shownAt) * 255L / FADE_NS).toInt().coerceIn(0, 255)
            if (a < 255) animating = true
            drawTile(canvas, tile, l, t, r, b, a)
        }
        if (animating) onChange()
        return true
    }

    private fun drawTile(canvas: Canvas, t: Tile, l: Float, top: Float, r: Float, b: Float, alpha: Int) {
        val bmp = t.bmp ?: return
        val sx = (r - l) / t.pw
        val sy = (b - top) / t.ph
        dst.set(l + t.x * sx, top + t.y * sy, l + (t.x + t.w) * sx, top + (t.y + t.h) * sy)
        paint.alpha = alpha
        canvas.drawBitmap(bmp, null, dst, paint)
    }

    /** Faint text-line bars on paper: what a page looks like before its bitmap exists (never a spinner). */
    private fun skeleton(canvas: Canvas, l: Float, t: Float, r: Float, b: Float) {
        fill.color = skeletonArgb
        val w = r - l; val h = b - t
        val barH = h * SKELETON_BAR_H
        var y = t + h * SKELETON_TOP
        var i = 0
        while (y + barH < b - h * SKELETON_TOP) {
            val len = if (i % SKELETON_PARAGRAPH == SKELETON_PARAGRAPH - 1) SKELETON_SHORT else 1f
            canvas.drawRect(l + w * SKELETON_SIDE, y, l + w * (SKELETON_SIDE + (1f - 2 * SKELETON_SIDE) * len), y + barH, fill)
            y += barH * SKELETON_STEP; i++
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        scheduler.cancelAll()
        cache.clear(); pending.clear(); drawList = ArrayList(); stale = ArrayList()
        source.close()
    }

    companion object {
        const val MAX_JOBS = 2
        const val PREFETCH_PAGES = 2
        const val FADE_NS = 120_000_000L
        const val FIT_TOLERANCE = 0.02f
        const val LOW_MAX_PIXELS = 6_000_000
        const val DISK_QUALITY = 85
        private const val SKELETON_TOP = 0.08f
        private const val SKELETON_SIDE = 0.1f
        private const val SKELETON_BAR_H = 0.008f
        private const val SKELETON_STEP = 2.6f
        private const val SKELETON_PARAGRAPH = 7
        private const val SKELETON_SHORT = 0.55f

        /** Spec: about 1/6 of the app's heap class, at least 32 MB. */
        fun budgetBytes(memoryClassMb: Int): Long = maxOf(memoryClassMb / 6, 32).toLong() * 1024 * 1024
    }
}
