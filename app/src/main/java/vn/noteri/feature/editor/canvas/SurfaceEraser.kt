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
) : InputRouter.Eraser {
    private var page = -1
    private var ex = 0f
    private var ey = 0f
    private val erased = HashSet<Long>()

    override fun begin(sx: Float, sy: Float) {
        erased.clear()
        page = view.pageAt(sx, sy)
        if (page >= 0) { ex = t.toWorldX(sx); ey = t.toWorldY(sy) - layout().top(page) }
        moveTo(sx, sy)
    }

    override fun moveTo(sx: Float, sy: Float) {
        val d = doc() ?: return
        val p = view.pageAt(sx, sy)
        if (p < 0) return
        val x = t.toWorldX(sx); val y = t.toWorldY(sy) - layout().top(p)
        if (p != page) { page = p; ex = x; ey = y }
        val before = erased.size
        EraserHit.collect(d.strokes(p), ex, ey, x, y, radius() * view.fitScale() / t.scale, erased)
        ex = x; ey = y
        if (erased.size != before) { callbacks()?.eraseLive(p, erased.toSet()); view.invalidate() }
    }

    override fun end() {
        callbacks()?.eraseEnd(); erased.clear(); page = -1; view.invalidate()
    }
}
