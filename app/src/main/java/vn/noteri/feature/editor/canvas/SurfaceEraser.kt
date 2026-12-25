package vn.noteri.feature.editor.canvas

import android.graphics.Matrix
import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.input.InputRouter
import vn.noteri.feature.editor.tools.EraserHit

/**
 * Stroke eraser on the surface: tests the segment between consecutive samples (page-local points) against the
 * page's strokes, so fast swipes do not skip strokes. The radius stays the same size on screen at any zoom.
 *
 * Nothing touches the document until the hand lifts (QA §I.6.3): erased strokes are only hidden from the view
 * ([preview]) and the cache re-renders just the tiles they covered. UP commits one undo step per page; CANCEL puts
 * everything back. Samples go through the pen offset exactly like ink does (QA §II.10).
 */
class SurfaceEraser(
    private val view: Host,
    private val t: ViewTransform,
    private val doc: () -> InkDocument?,
    private val layout: () -> PageLayout,
    private val callbacks: () -> SurfaceCallbacks?,
    private val radius: () -> Float,
    /** "Cả nét" (true) removes whole strokes; "Từng phần" (false) cuts only what the eraser covers. */
    private val whole: () -> Boolean = { true },
    private val cache: () -> PageCache,
    /** Pen offset of the tool that went down (null = none). */
    private val offset: () -> Matrix? = { null },
    /** Page points the eraser must not work on: ink nobody can see, under a closed strip of tape. */
    private val covered: (page: Int, x: Float, y: Float) -> Boolean = { _, _, _ -> false },
) : InputRouter.Eraser {
    /** What the eraser needs from the surface (screen px in, page index out). */
    interface Host {
        fun pageAt(sx: Float, sy: Float): Int
        fun fitScale(): Float
        fun invalidate()
    }

    var page = -1; private set
    private var ex = 0f
    private var ey = 0f
    private var partial = false
    /** Whole-stroke mode: ids hidden until UP. */
    private val hidden = HashSet<Long>()
    private val hit = HashSet<Long>()
    private var hiddenList: List<InkStroke>? = null
    /** Partial mode: the page as the gesture has cut it so far, and as it was before. */
    private var work: List<InkStroke>? = null
    private var before: List<InkStroke>? = null
    /** Set by the view for an ACTION_CANCEL: [end] then restores instead of committing. */
    var cancelNext = false
    private val pt = FloatArray(2)
    private val box = FloatArray(4)

    /** Strokes the view draws for [p] while erasing; null = the document's own. */
    fun preview(p: Int): List<InkStroke>? {
        if (p != page || p < 0) return null
        work?.let { return it }
        if (hidden.isEmpty()) return null
        hiddenList?.let { return it }
        val d = doc() ?: return null
        return d.renderStrokes(p).filter { it.id !in hidden }.also { hiddenList = it }
    }

    private fun map(sx: Float, sy: Float) {
        pt[0] = sx; pt[1] = sy
        offset()?.mapPoints(pt)
    }

    override fun begin(sx: Float, sy: Float) {
        reset(); partial = !whole(); cancelNext = false
        map(sx, sy)
        page = view.pageAt(pt[0], pt[1])
        if (page >= 0) { ex = t.toWorldX(pt[0]); ey = t.toWorldY(pt[1]) - layout().top(page) }
        moveTo(sx, sy)
    }

    override fun moveTo(sx: Float, sy: Float) {
        val d = doc() ?: return
        map(sx, sy)
        val p = view.pageAt(pt[0], pt[1])
        if (p < 0 || p >= d.pageCount) return
        val x = t.toWorldX(pt[0]); val y = t.toWorldY(pt[1]) - layout().top(p)
        if (p != page) { commit(); page = p; ex = x; ey = y }
        if (covered(p, x, y)) { ex = x; ey = y; return }
        val r = radius() * view.fitScale() / t.scale
        if (partial) {
            val cur = work ?: d.strokes(p)
            val next = PartialErase.apply(cur, ex, ey, x, y, r) { d.newId() }
            ex = x; ey = y
            if (next != null) {
                if (before == null) before = d.strokes(p).toList()
                val kept = next.mapTo(HashSet()) { it.id }
                startBox()
                for (s in cur) if (s.id !in kept) addBox(s)
                work = next
                dirty(p)
            }
            return
        }
        hit.clear()
        EraserHit.collect(d.strokes(p), ex, ey, x, y, r, hit)
        ex = x; ey = y
        startBox()
        var any = false
        if (hit.isNotEmpty()) for (s in d.strokes(p)) if (s.id in hit && hidden.add(s.id)) { addBox(s); any = true }
        if (any) { hiddenList = null; dirty(p) }
    }

    private fun startBox() { box[0] = Float.MAX_VALUE; box[1] = Float.MAX_VALUE; box[2] = -Float.MAX_VALUE; box[3] = -Float.MAX_VALUE }

    private fun addBox(s: InkStroke) {
        val k = s.bounds
        box[0] = minOf(box[0], k[0]); box[1] = minOf(box[1], k[1]); box[2] = maxOf(box[2], k[2]); box[3] = maxOf(box[3], k[3])
    }

    private fun dirty(p: Int) {
        if (box[0] <= box[2]) cache().invalidate(p, box[0], box[1], box[2], box[3])
        view.invalidate()
    }

    /** Writes what this gesture erased on [page] to the document as one undo step; the cache already shows it. */
    private fun commit() {
        val d = doc() ?: return reset()
        val p = page
        if (p !in 0 until d.pageCount) return reset()
        val cut = work; val b = before
        val from = d.version(p)
        if (cut != null && b != null) callbacks()?.edit(ReplaceStrokes(p, b, cut))
        else if (hidden.isNotEmpty()) { callbacks()?.eraseLive(p, hidden.toSet()); callbacks()?.eraseEnd() }
        if (d.version(p) != from) cache().advance(p, from, d.version(p))
        reset()
    }

    /** ACTION_CANCEL: shows every hidden or cut stroke again; the document was never changed. */
    private fun restore() {
        val d = doc()
        val p = page
        if (d != null && p in 0 until d.pageCount && (hidden.isNotEmpty() || work != null)) {
            startBox()
            for (s in d.strokes(p)) if (s.id in hidden || work != null) addBox(s)
            reset(); page = p
            dirty(p)
        }
        reset()
    }

    private fun reset() { hidden.clear(); hiddenList = null; work = null; before = null; page = -1 }

    override fun end() {
        if (cancelNext) restore() else commit()
        cancelNext = false
        view.invalidate()
    }
}
