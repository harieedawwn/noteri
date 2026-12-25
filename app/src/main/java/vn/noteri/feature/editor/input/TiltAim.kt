package vn.noteri.feature.editor.input

import android.graphics.Matrix
import android.view.MotionEvent
import vn.noteri.core.model.Lean
import vn.noteri.core.model.TiltFollower
import vn.noteri.core.model.TiltTerm

/**
 * Pen offset matrix that follows the pen's lean: the calibrated matrix with only its translation moved, one matrix per
 * event. Without a [TiltTerm] it hands back the calibrated matrix itself (v1). Used by ink, the eraser and the hover ring.
 */
class TiltAim {
    private val follower = TiltFollower()
    private val moved = Matrix()
    private var base: Matrix? = null
    private var term: TiltTerm? = null

    /** First event of a stroke (or hover); [ev] is the raw event, [idx] the pen's pointer. */
    fun begin(base: Matrix?, term: TiltTerm?, ev: MotionEvent, idx: Int): Matrix? {
        this.base = base; this.term = term
        if (term == null) return base
        follower.begin(term, leanX(ev, idx), leanY(ev, idx), ev.eventTime)
        return matrix()
    }

    fun next(ev: MotionEvent, idx: Int): Matrix? {
        val k = term ?: return base
        follower.step(k, leanX(ev, idx), leanY(ev, idx), ev.eventTime)
        return matrix()
    }

    private fun matrix(): Matrix {
        val b = base
        if (b == null) moved.reset() else moved.set(b)
        moved.postTranslate(follower.dx, follower.dy)
        return moved
    }

    companion object {
        fun leanX(ev: MotionEvent, i: Int) = Lean.x(ev.getAxisValue(MotionEvent.AXIS_TILT, i), ev.getOrientation(i))
        fun leanY(ev: MotionEvent, i: Int) = Lean.y(ev.getAxisValue(MotionEvent.AXIS_TILT, i), ev.getOrientation(i))
    }
}
