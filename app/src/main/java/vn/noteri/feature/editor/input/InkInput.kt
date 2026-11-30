package vn.noteri.feature.editor.input

import android.graphics.Matrix
import android.view.MotionEvent
import android.view.View
import androidx.ink.authoring.InProgressStrokeId
import androidx.ink.authoring.InProgressStrokesFinishedListener
import androidx.ink.authoring.InProgressStrokesView
import androidx.ink.brush.Brush
import androidx.ink.strokes.Stroke
import androidx.input.motionprediction.MotionEventPredictor
import vn.noteri.core.model.InkTool

/**
 * Wet ink through Ink's front-buffered [InProgressStrokesView] with motion prediction. Every event is copied and
 * moved by the pen offset BEFORE Ink sees it (so wet and dry ink agree), then mapped to page-local points.
 */
class InkInput(view: View, private val wet: InProgressStrokesView, private val host: Host) {
    interface Host {
        /** Page under the screen point, or -1 (desk). */
        fun pageAt(sx: Float, sy: Float): Int
        /** Fills [out] with screen px → page-local points for [page]. */
        fun screenToPage(page: Int, out: Matrix)
        /** Offset matrix for this input type, or null when calibration is off. */
        fun offset(stylus: Boolean): Matrix?
        fun brush(): Brush
        fun tool(): InkTool
        fun onFinished(page: Int, tool: InkTool, argb: Int, size: Float, stroke: Stroke)
    }

    private class Meta(val page: Int, val tool: InkTool, val argb: Int, val size: Float)

    private val predictor = MotionEventPredictor.newInstance(view)
    private val toPage = Matrix()
    private val meta = HashMap<InProgressStrokeId, Meta>()
    private var current: InProgressStrokeId? = null
    private var pointerId = -1
    private var offset: Matrix? = null

    val drawing get() = current != null

    init {
        wet.addFinishedStrokesListener(object : InProgressStrokesFinishedListener {
            override fun onStrokesFinished(strokes: Map<InProgressStrokeId, Stroke>) {
                for ((id, s) in strokes) {
                    val m = meta.remove(id) ?: continue
                    host.onFinished(m.page, m.tool, m.argb, m.size, s)
                }
                wet.removeFinishedStrokes(strokes.keys)
            }
        })
    }

    /** Starts a stroke at the action pointer. Returns false when the point is off any page. */
    fun start(ev: MotionEvent, stylus: Boolean): Boolean {
        val idx = ev.actionIndex
        offset = host.offset(stylus)
        val copy = copy(ev)
        val page = host.pageAt(copy.getX(idx), copy.getY(idx))
        if (page < 0) { copy.recycle(); return false }
        host.screenToPage(page, toPage)
        predictor.record(ev)
        val brush = host.brush()
        pointerId = ev.getPointerId(idx)
        val id = wet.startStroke(copy, pointerId, brush, toPage)
        meta[id] = Meta(page, host.tool(), brush.colorIntArgb, brush.size)
        current = id
        copy.recycle()
        return true
    }

    fun move(ev: MotionEvent) {
        val id = current ?: return
        if (ev.findPointerIndex(pointerId) < 0) return
        predictor.record(ev)
        val copy = copy(ev)
        val predicted = predictor.predict()?.let { p -> copy(p).also { p.recycle() } }
        wet.addToStroke(copy, pointerId, id, predicted)
        predicted?.recycle()
        copy.recycle()
    }

    fun finish(ev: MotionEvent) {
        val id = current ?: return
        if (ev.findPointerIndex(pointerId) < 0) { cancel(); return }
        val copy = copy(ev)
        wet.finishStroke(copy, pointerId, id)
        copy.recycle()
        current = null
    }

    fun cancel() {
        val id = current ?: return
        wet.cancelStroke(id, null)
        meta.remove(id)
        current = null
    }

    private fun copy(ev: MotionEvent): MotionEvent {
        val c = MotionEvent.obtain(ev)
        offset?.let { c.transform(it) }
        return c
    }

    companion object {
        /** [vn.noteri.core.model.PenOffset] → Matrix (row-major affine). */
        fun matrixOf(o: vn.noteri.core.model.PenOffset, out: Matrix): Matrix? {
            if (o.isIdentity) return null
            out.setValues(floatArrayOf(o.a, o.b, o.c, o.d, o.e, o.f, 0f, 0f, 1f))
            return out
        }
    }
}
