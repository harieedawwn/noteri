package vn.noteri.feature.editor.canvas

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.RectF
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.editor.objects.PageObject

/** Which dry-ink cache the editor uses. `TILED = false` brings back the whole-page bitmaps ([PageLayers]). */
object RenderCache {
    const val TILED = true
    /** Tile edge in pixels at the current zoom bucket. */
    const val TILE = 512
}

/** Where a page cache reads page content (main thread). [strokes] already hides what the eraser is removing. */
interface PageSource {
    val paper: Paper
    fun strokes(page: Int): List<InkStroke>
    fun objects(page: Int): List<PageObject>
    /** Image lookups for the main thread and for render workers. */
    val mainContext: ObjectContext
    val workerContext: ObjectContext
}

/**
 * One page in one frame, filled by the view and reused (no per-frame allocation). Screen rect ([l],[t])–([r],[b]);
 * [scale] = screen px per point, [fit] = the fit-width scale; [visible] = the part of the page on screen, in page
 * points; [toScreen] maps page points to screen pixels.
 */
class PageFrame {
    var page = 0; var version = 0
    var w = 0f; var h = 0f
    var l = 0f; var t = 0f; var r = 0f; var b = 0f
    var scale = 1f; var fit = 1f
    /** PDF/photo page: transparent ink layer, highlighters drawn by the view. */
    var pdf = false
    var light = true
    /** False while a pan/zoom runs (and for [InkSurfaceView.SETTLE_MS] after): no zoom-bucket changes. */
    var settled = true
    val visible = RectF()
    val toScreen = Matrix()
    lateinit var source: PageSource
}

/** The dry-ink cache of the editor's pages. Main thread only. */
interface PageCache {
    /** Draws page [PageFrame.page] (ink, objects and, unless PDF, paper) and schedules what it still needs. */
    fun draw(canvas: Canvas, f: PageFrame)
    /** A stroke was just added ([from] → [to]): draw only it into what is cached. False = not cached, re-render. */
    fun append(page: Int, from: Int, to: Int, stroke: InkStroke, w: Float, h: Float, light: Boolean): Boolean
    /** The page changed [from] → [to] but the cache already shows the result (eraser preview committed). */
    fun advance(page: Int, from: Int, to: Int)
    /** Content inside ([l],[t])–([r],[b]) (page points) changed without a version bump (eraser preview). */
    fun invalidate(page: Int, l: Float, t: Float, r: Float, b: Float)
    /** The last [draw] of [page] showed its newest content everywhere (no older picture standing in). */
    fun fresh(page: Int): Boolean = true
    /** Frame done: frees pages outside [first]..[last]. */
    fun trim(first: Int, last: Int)
    /** Page indices shifted (page added/deleted): drop everything. */
    fun clear()
    fun release()
}
