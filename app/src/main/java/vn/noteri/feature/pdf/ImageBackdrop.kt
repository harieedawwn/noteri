package vn.noteri.feature.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.noteri.feature.editor.canvas.PageLayout

/**
 * Draws the photo of a photo document under the ink. The picture is decoded once off the main thread (≤ 2400 px)
 * and drawn scaled into the page rectangle; until it is ready the page shows plain paper. [geom] is the live page list.
 */
class ImageBackdrop(
    private val geom: List<PageGeom>,
    private val scope: CoroutineScope,
    private val decode: (fileId: String) -> Bitmap?,
    maxBytes: Int = 48 * 1024 * 1024,
    private val decodeContext: kotlin.coroutines.CoroutineContext = Dispatchers.IO,
) : Backdrop {
    override var onChange: () -> Unit = {}
    override var reducedMotion = false
    override var paperArgb = Color.WHITE
    override var skeletonArgb = Color.LTGRAY

    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val loading = HashSet<String>()
    private val luma = HashMap<String, Float>()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val fill = Paint()
    private val dst = RectF()
    private var closed = false

    /** The last load failure, for tests and logs. */
    var error: Throwable? = null; private set

    override fun reset() = Unit
    override fun update(layout: PageLayout, first: Int, last: Int, wx0: Float, wy0: Float, wx1: Float, wy1: Float, scale: Float, fit: Float) = Unit

    override fun draw(canvas: Canvas, page: Int, l: Float, t: Float, r: Float, b: Float): Boolean {
        val g = geom.getOrNull(page) ?: return false
        if (g.blank) return false
        fill.color = paperArgb
        canvas.drawRect(l, t, r, b, fill)
        val id = g.image ?: return true
        val bmp = cache.get(id)
        if (bmp != null) { dst.set(l, t, r, b); canvas.drawBitmap(bmp, null, dst, paint) }
        else if (loading.add(id)) scope.launch {
            try {
                val loaded = withContext(decodeContext) { decode(id)?.let { it to averageLuminance(it) } }
                if (!closed && loaded != null) { luma[id] = loaded.second; cache.put(id, loaded.first) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                error = e
                throw e
            } catch (e: Exception) {
                error = e // a photo that cannot load stays on plain paper
            } finally {
                loading.remove(id)
            }
            if (!closed) onChange()
        }
        return true
    }

    override fun luminance(page: Int): Float = geom.getOrNull(page)?.image?.let { luma[it] } ?: 1f

    override fun close() { closed = true; cache.evictAll() }

    companion object {
        /** Mean luminance of a 16×16 downscale (a photo of a blackboard is dark, a scanned page light). */
        fun averageLuminance(bmp: Bitmap): Float {
            val small = Bitmap.createScaledBitmap(bmp, 16, 16, true)
            var sum = 0f
            for (y in 0 until 16) for (x in 0 until 16) sum += vn.noteri.feature.editor.canvas.HighlightBlend.luminance(small.getPixel(x, y))
            if (small !== bmp) small.recycle()
            return sum / 256f
        }
    }
}
