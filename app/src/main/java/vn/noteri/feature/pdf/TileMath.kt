package vn.noteri.feature.pdf

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Pure maths for the 512 px tile grid of a page at a scale bucket. No Android types, so it is unit tested. */
object TileMath {
    const val TILE = 512

    /** Zoom buckets relative to fit-width. 1x is the low-res full-page bitmap, so tiles start at index 1. */
    val BUCKETS = floatArrayOf(1f, 1.5f, 2f, 3f, 4f)

    /** Tiles are only worth rendering once the view is zoomed this far past the low-res bitmap. */
    const val TILE_THRESHOLD = 1.02f

    /** Smallest bucket index whose scale is at least [ratio] (zoom ÷ fit-width zoom); the biggest one past 4x. */
    fun bucketFor(ratio: Float): Int {
        for (i in BUCKETS.indices) if (BUCKETS[i] >= ratio - EPS) return i
        return BUCKETS.lastIndex
    }

    fun needsTiles(ratio: Float) = ratio > TILE_THRESHOLD

    /** Page size in pixels at [bucket] for a page [fitPxWidth] wide at 1x. */
    fun pagePx(fitPxWidth: Float, bucket: Int, widthPt: Float, heightPt: Float, out: IntArray) {
        val w = (fitPxWidth * BUCKETS[bucket]).roundToInt().coerceAtLeast(1)
        out[0] = w
        out[1] = (w * heightPt / widthPt).roundToInt().coerceAtLeast(1)
    }

    fun cols(pagePxW: Int) = (pagePxW + TILE - 1) / TILE
    fun rows(pagePxH: Int) = (pagePxH + TILE - 1) / TILE

    /**
     * Tiles touched by the visible rectangle ([l],[t])–([r],[b]) in page pixels. Writes inclusive
     * `[tx0, ty0, tx1, ty1]` into [out]; returns false when nothing of the page is visible.
     */
    fun visibleTiles(pw: Int, ph: Int, l: Float, t: Float, r: Float, b: Float, out: IntArray): Boolean {
        if (r <= 0f || b <= 0f || l >= pw || t >= ph || r <= l || b <= t) return false
        out[0] = (floor(l.coerceAtLeast(0f) / TILE).toInt()).coerceIn(0, cols(pw) - 1)
        out[1] = (floor(t.coerceAtLeast(0f) / TILE).toInt()).coerceIn(0, rows(ph) - 1)
        out[2] = (ceil(r.coerceAtMost(pw.toFloat()) / TILE).toInt() - 1).coerceIn(out[0], cols(pw) - 1)
        out[3] = (ceil(b.coerceAtMost(ph.toFloat()) / TILE).toInt() - 1).coerceIn(out[1], rows(ph) - 1)
        return true
    }

    /** Pixel rectangle `[x, y, w, h]` of tile ([tx],[ty]); edge tiles are smaller than [TILE]. */
    fun tileRect(tx: Int, ty: Int, pw: Int, ph: Int, out: IntArray) {
        out[0] = tx * TILE
        out[1] = ty * TILE
        out[2] = minOf(TILE, pw - out[0])
        out[3] = minOf(TILE, ph - out[1])
    }

    /** Low-res page width so the bitmap stays within [maxPixels] (very tall pages get a narrower bitmap). */
    fun lowResWidth(fitPxWidth: Float, widthPt: Float, heightPt: Float, maxPixels: Int): Int {
        val w = fitPxWidth.roundToInt().coerceAtLeast(1)
        val h = w * heightPt / widthPt
        if (w * h <= maxPixels) return w
        return kotlin.math.sqrt(maxPixels * widthPt / heightPt).toInt().coerceAtLeast(1)
    }

    /** One id per tile: PDF page, bucket (7 = low-res) and tile column/row. */
    fun key(src: Int, bucket: Int, tx: Int, ty: Int): Long =
        (src.toLong() shl 40) or (bucket.toLong() shl 32) or (tx.toLong() shl 16) or ty.toLong()

    const val LOW = 7

    private const val EPS = 0.001f
}
