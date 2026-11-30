package vn.noteri.feature.editor.canvas

import kotlin.math.max
import kotlin.math.min

/**
 * Camera over the page column: `screen = world · scale + (tx, ty)`. World units are page points.
 * Pure math (no Android types) so it is unit-tested; the view keeps one instance and mutates it in place.
 */
class ViewTransform(
    var scale: Float = 1f,
    var tx: Float = 0f,
    var ty: Float = 0f,
) {
    fun toScreenX(wx: Float) = wx * scale + tx
    fun toScreenY(wy: Float) = wy * scale + ty
    fun toWorldX(sx: Float) = (sx - tx) / scale
    fun toWorldY(sy: Float) = (sy - ty) / scale

    fun set(o: ViewTransform) { scale = o.scale; tx = o.tx; ty = o.ty }

    /** Zooms by [factor] keeping the world point under ([fx], [fy]) fixed; scale is clamped to [min]..[max]. */
    fun zoomAround(fx: Float, fy: Float, factor: Float, min: Float, max: Float) {
        val next = (scale * factor).coerceIn(min, max)
        val wx = toWorldX(fx); val wy = toWorldY(fy)
        scale = next
        tx = fx - wx * scale
        ty = fy - wy * scale
    }

    fun panBy(dx: Float, dy: Float) { tx += dx; ty += dy }

    /**
     * Legal translation range for content [contentW]×[contentH] in a [viewW]×[viewH] viewport with [margin] px of
     * desk around it. Narrower content is centred horizontally.
     * Returns (minTx, maxTx, minTy, maxTy) into [out].
     */
    fun bounds(contentW: Float, contentH: Float, viewW: Float, viewH: Float, margin: Float, top: Float, out: FloatArray) {
        val w = contentW * scale; val h = contentH * scale
        if (w + 2 * margin <= viewW) {
            val c = (viewW - w) / 2
            out[0] = c; out[1] = c
        } else {
            out[0] = viewW - w - margin; out[1] = margin
        }
        out[2] = min(top, viewH - h - margin)
        out[3] = top
    }

    /** Distance outside [bounds] on each axis (0 when inside). Used for rubber-band resistance and settle. */
    fun overscrollX(b: FloatArray) = if (tx < b[0]) tx - b[0] else if (tx > b[1]) tx - b[1] else 0f
    fun overscrollY(b: FloatArray) = if (ty < b[2]) ty - b[2] else if (ty > b[3]) ty - b[3] else 0f

    fun clampTo(b: FloatArray) {
        tx = tx.coerceIn(b[0], max(b[0], b[1]))
        ty = ty.coerceIn(b[2], max(b[2], b[3]))
    }

    companion object {
        const val MIN_ZOOM = 0.5f
        const val MAX_ZOOM = 6f
        /** Render-quality buckets; cached page bitmaps are drawn at the nearest one at or above the scale. */
        val BUCKETS = floatArrayOf(1f, 1.5f, 2f, 3f, 4f)

        /** [zoom] is relative to fit-width (1 = page fills the width). */
        fun bucketFor(zoom: Float): Float {
            for (b in BUCKETS) if (zoom <= b + 0.01f) return b
            return BUCKETS.last()
        }

        /** Rubber band: the further past the edge, the less the content follows (iOS-like). */
        fun rubber(over: Float, dimension: Float): Float {
            if (dimension <= 0f) return 0f
            val c = 0.55f
            val sign = if (over < 0) -1f else 1f
            val o = kotlin.math.abs(over)
            return sign * (1f - 1f / (o * c / dimension + 1f)) * dimension
        }
    }
}
