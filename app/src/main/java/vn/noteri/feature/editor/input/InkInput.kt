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
        /** "Độ mượt nét", 0..1. */
        fun smoothing(): Float = 0f
    }

    private class Meta(val page: Int, val tool: InkTool, val argb: Int, val size: Float)

    private val predictor = MotionEventPredictor.newInstance(view)
    private val toPage = Matrix()
    private val meta = HashMap<InProgressStrokeId, Meta>()
    private var current: InProgressStrokeId? = null
    private var pointerId = -1
    private var offset: Matrix? = null
    private val filter = OneEuroFilter()
    private val peek = OneEuroFilter()
    private val props = arrayOf(MotionEvent.PointerProperties())
    private val coords = arrayOf(MotionEvent.PointerCoords())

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
        pointerId = ev.getPointerId(idx)
        val sm = host.smoothing()
        filter.reset(); filter.fcMin = WritingFeel.fcMin(sm); filter.beta = WritingFeel.beta(sm)
        val copy = filtered(ev, MotionEvent.ACTION_DOWN, filter, rawLast = false)
        val page = host.pageAt(copy.getX(0), copy.getY(0))
        if (page < 0) { copy.recycle(); return false }
        host.screenToPage(page, toPage)
        predictor.record(ev)
        val brush = host.brush()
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
        val copy = filtered(ev, MotionEvent.ACTION_MOVE, filter, rawLast = false)
        val predicted = predictor.predict()?.let { p ->
            peek.copyFrom(filter)
            (if (p.findPointerIndex(pointerId) >= 0) filtered(p, MotionEvent.ACTION_MOVE, peek, rawLast = false) else null).also { p.recycle() }
        }
        wet.addToStroke(copy, pointerId, id, predicted)
        predicted?.recycle()
        copy.recycle()
    }

    fun finish(ev: MotionEvent) {
        val id = current ?: return
        if (ev.findPointerIndex(pointerId) < 0) { cancel(); return }
        // The lift point itself is kept raw so the stroke ends exactly where the pen left.
        val copy = filtered(ev, MotionEvent.ACTION_UP, filter, rawLast = true)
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

    /**
     * A one-pointer copy of [ev] (our pointer only, every historical sample) with positions run through the One
     * Euro [f] and then moved by the pen offset. Uses pooled events and preallocated coords: no allocation.
     */
    private fun filtered(ev: MotionEvent, action: Int, f: OneEuroFilter, rawLast: Boolean): MotionEvent {
        val idx = ev.findPointerIndex(pointerId).coerceAtLeast(0)
        ev.getPointerProperties(idx, props[0])
        val c = coords[0]
        val hs = ev.historySize
        var out: MotionEvent? = null
        for (h in 0..hs) {
            val t: Long
            if (h < hs) { ev.getHistoricalPointerCoords(idx, h, c); t = ev.getHistoricalEventTime(h) }
            else { ev.getPointerCoords(idx, c); t = ev.eventTime }
            f.filter(c.x, c.y, t)
            if (!(rawLast && h == hs)) { c.x = f.x; c.y = f.y }
            if (out == null) {
                out = MotionEvent.obtain(ev.downTime, t, action, 1, props, coords, ev.metaState, ev.buttonState,
                    ev.xPrecision, ev.yPrecision, ev.deviceId, ev.edgeFlags, ev.source, ev.flags)
            } else out.addBatch(t, coords, ev.metaState)
        }
        val e = out!!
        offset?.let { e.transform(it) }
        return e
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
