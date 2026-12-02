package vn.noteri.feature.editor.canvas

import android.graphics.Canvas
import android.graphics.Picture
import android.graphics.RenderNode
import android.os.Build

/**
 * Recorded draw commands in page points that replay at whatever transform the canvas has, so the GPU rasterises
 * them at screen resolution at every zoom (no pixels at 6×). RenderNode on API 29+, Picture on API 28.
 * Only for hardware canvases; software canvases (tests, export) draw directly instead.
 */
class DisplayList {
    private var node: RenderNode? = null
    private var picture: Picture? = null
    var recorded = false; private set

    /** Records [block] into a [w]×[h] (page points) list. [block] gets a canvas in page coordinates. */
    inline fun record(w: Float, h: Float, block: (Canvas) -> Unit) {
        val c = begin(w, h)
        try { block(c) } finally { end() }
    }

    fun begin(w: Float, h: Float): Canvas {
        val iw = kotlin.math.ceil(w).toInt().coerceAtLeast(1); val ih = kotlin.math.ceil(h).toInt().coerceAtLeast(1)
        return if (Build.VERSION.SDK_INT >= 29) {
            val n = node ?: RenderNode("page").also { node = it }
            n.setPosition(0, 0, iw, ih)
            n.beginRecording(iw, ih)
        } else {
            (picture ?: Picture().also { picture = it }).beginRecording(iw, ih)
        }
    }

    fun end() {
        if (Build.VERSION.SDK_INT >= 29) node?.endRecording() else picture?.endRecording()
        recorded = true
    }

    fun draw(canvas: Canvas) {
        if (!recorded) return
        if (Build.VERSION.SDK_INT >= 29) node?.let { canvas.drawRenderNode(it) } else picture?.let { canvas.drawPicture(it) }
    }

    fun discard() {
        if (Build.VERSION.SDK_INT >= 29) node?.discardDisplayList()
        picture = null
        recorded = false
    }
}
