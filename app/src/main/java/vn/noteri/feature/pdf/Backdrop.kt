package vn.noteri.feature.pdf

import android.graphics.Canvas
import vn.noteri.feature.editor.canvas.PageLayout

/** What the editor draws under the ink of a document with page geometry: PDF pages or a photo. Main thread only. */
interface Backdrop {
    var onChange: () -> Unit
    var reducedMotion: Boolean
    var paperArgb: Int
    var skeletonArgb: Int
    /** A pan/zoom is running: keep what is planned, start no new tile jobs and no fades (QA §I.6.5). */
    var gesturing: Boolean get() = false; set(_) {}

    /** Pages were inserted or deleted. */
    fun reset()

    /** Called every frame with the visible pages [first]..[last]; must be cheap and allocation-free when nothing changed. */
    fun update(layout: PageLayout, first: Int, last: Int, wx0: Float, wy0: Float, wx1: Float, wy1: Float, scale: Float, fit: Float)

    /** Draws page [page] into the screen rectangle; false means "plain paper" (a blank inserted page). */
    fun draw(canvas: Canvas, page: Int, l: Float, t: Float, r: Float, b: Float): Boolean

    /** Average luminance (0..1) of page [page]'s background, sampled once; picks the highlighter blend. */
    fun luminance(page: Int): Float = 1f

    fun close()
}
