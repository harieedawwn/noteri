package vn.noteri.feature.editor.canvas

import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.input.InputRouter
import vn.noteri.feature.editor.tools.EraserHit

/**
 * Stroke eraser on the surface: tests the segment between consecutive samples (page-local points) against the
 * page's strokes, so fast swipes do not skip strokes. The radius stays the same size on screen at any zoom.
 */
class SurfaceEraser(
    private val view: InkSurfaceView,
    private val t: ViewTransform,
    private val doc: () -> InkDocument?,
    private val layout: () -> PageLayout,
    private val callbacks: () -> SurfaceCallbacks?,
    private val radius: () -> Float,
    /** "Cả nét" (true) removes whole strokes; "Từng phần" (false) cuts only what the eraser covers. */
    private val whole: () -> Boolean = { true },
) : InputRouter.Eraser {
    private var page = -1
    private var ex = 0f
    private var ey = 0f
    private val erased = HashSet<Long>()
    private var partial = false
    private var before: List<vn.noteri.core.model.InkStroke>? = null

    override fun begin(sx: Float, sy: Float) {
        erased.clear(); partial = !whole(); before = null
        page = view.pageAt(sx, sy)
        if (page >= 0) { ex = t.toWorldX(sx); ey = t.toWorldY(sy) - layout().top(page) }
        moveTo(sx, sy)
    }

    override fun moveTo(sx: Float, sy: Float) {
        val d = doc() ?: return
        val p = view.pageAt(sx, sy)
        if (p < 0) return
        val x = t.toWorldX(sx); val y = t.toWorldY(sy) - layout().top(p)
        if (p != page) { finishPartial(); page = p; ex = x; ey = y }
        val r = radius() * view.fitScale() / t.scale
        if (partial) {
            val next = PartialErase.apply(d.strokes(p), ex, ey, x, y, r) { d.newId() }
            ex = x; ey = y
            if (next != null) {
                if (before == null) before = d.strokes(p).toList()
                d.replace(p, next); view.invalidate()
            }
            return
        }
        val count = erased.size
        EraserHit.collect(d.strokes(p), ex, ey, x, y, r, erased)
        ex = x; ey = y
        if (erased.size != count) { callbacks()?.eraseLive(p, erased.toSet()); view.invalidate() }
    }

    /** One undo step per page touched by a partial gesture. */
    private fun finishPartial() {
        val b = before ?: return
        val d = doc() ?: return
        before = null
        if (page in 0 until d.pageCount) callbacks()?.edit(ReplaceStrokes(page, b, d.strokes(page).toList()))
    }

    override fun end() {
        if (partial) finishPartial() else callbacks()?.eraseEnd()
        erased.clear(); page = -1; view.invalidate()
    }
}
