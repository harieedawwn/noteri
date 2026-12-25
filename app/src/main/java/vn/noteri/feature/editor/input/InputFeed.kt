package vn.noteri.feature.editor.input

import android.graphics.Matrix
import android.view.MotionEvent
import vn.noteri.core.model.TiltTerm

/**
 * The pen-input pipeline in front of Ink. EVERY event (DOWN, each historical MOVE sample, UP, and every predicted
 * event) is moved by one pen-offset matrix ([TiltAim] shifts it with the pen's lean when tilt is calibrated); the predictor is fed the already-offset events, so predicted points
 * live in the corrected space too and nothing from the raw touch position can leak into the stroke.
 * Events are not filtered or smoothed here (the pre-P18 writing feel, see [WritingFeel.ENABLED]).
 */
class InputFeed(private val predictor: Predictor, private val sink: Sink, private val host: Host) {
    interface Host {
        /** Page under the screen point, or -1 (desk). */
        fun pageAt(sx: Float, sy: Float): Int
        /** Fills [out] with screen px → page-local points for [page]. */
        fun screenToPage(page: Int, out: Matrix)
        /** Offset matrix for this input type, or null when calibration is off. */
        fun offset(stylus: Boolean): Matrix?
        /** Tilt part of that offset, or null (no tilt calibration, or switched off): the matrix then stays as it is. */
        fun tilt(stylus: Boolean): TiltTerm? = null
    }

    interface Predictor {
        fun record(ev: MotionEvent)
        fun predict(): MotionEvent?
    }

    interface Sink {
        fun start(ev: MotionEvent, pointerId: Int, page: Int, toPage: Matrix): Any
        fun add(ev: MotionEvent, pointerId: Int, id: Any, predicted: MotionEvent?)
        fun finish(ev: MotionEvent, pointerId: Int, id: Any)
        fun cancel(id: Any)
    }

    private val toPage = Matrix()
    private var current: Any? = null
    private var pointerId = -1
    private var offset: Matrix? = null
    private val aim = TiltAim()

    val drawing get() = current != null

    /** Starts a stroke at the action pointer. Returns false when the point is off any page. */
    fun start(ev: MotionEvent, stylus: Boolean): Boolean {
        val idx = ev.actionIndex
        offset = aim.begin(host.offset(stylus), host.tilt(stylus), ev, idx)
        val copy = shifted(ev)
        val page = host.pageAt(copy.getX(idx), copy.getY(idx))
        if (page < 0) { copy.recycle(); return false }
        host.screenToPage(page, toPage)
        predictor.record(copy)
        pointerId = ev.getPointerId(idx)
        current = sink.start(copy, pointerId, page, toPage)
        copy.recycle()
        return true
    }

    fun move(ev: MotionEvent) {
        val id = current ?: return
        val idx = ev.findPointerIndex(pointerId)
        if (idx < 0) return
        offset = aim.next(ev, idx)
        val copy = shifted(ev)
        predictor.record(copy)
        // The predictor saw only offset events, so its output needs no further shift.
        val predicted = predictor.predict()
        sink.add(copy, pointerId, id, predicted)
        predicted?.recycle()
        copy.recycle()
    }

    fun finish(ev: MotionEvent) {
        val id = current ?: return
        val idx = ev.findPointerIndex(pointerId)
        if (idx < 0) { cancel(); return }
        offset = aim.next(ev, idx)
        val copy = shifted(ev)
        sink.finish(copy, pointerId, id)
        copy.recycle()
        current = null
    }

    fun cancel() {
        val id = current ?: return
        sink.cancel(id)
        current = null
    }

    private fun shifted(ev: MotionEvent): MotionEvent {
        val c = MotionEvent.obtain(ev)
        offset?.let { c.transform(it) }
        return c
    }
}
