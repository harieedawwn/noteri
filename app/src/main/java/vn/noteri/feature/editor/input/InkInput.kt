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
 * Wet ink through Ink's front-buffered [InProgressStrokesView] with motion prediction. Events flow through
 * [InputFeed]: moved by the pen offset BEFORE the predictor and Ink see them (so wet and dry ink agree), then mapped
 * to page-local points. Same event flow, brush, epsilon and prediction as the build the user liked (P17).
 */
class InkInput(view: View, private val wet: InProgressStrokesView, private val host: Host) : InputRouter.Ink {
    interface Host : InputFeed.Host {
        fun brush(): Brush
        fun tool(): InkTool
        fun onFinished(page: Int, tool: InkTool, argb: Int, size: Float, stroke: Stroke)
    }

    private class Meta(val page: Int, val tool: InkTool, val argb: Int, val size: Float)

    private val meta = HashMap<InProgressStrokeId, Meta>()
    private val predictor = MotionEventPredictor.newInstance(view)

    private val feed = InputFeed(
        object : InputFeed.Predictor {
            override fun record(ev: MotionEvent) = predictor.record(ev)
            override fun predict(): MotionEvent? = predictor.predict()
        },
        object : InputFeed.Sink {
            override fun start(ev: MotionEvent, pointerId: Int, page: Int, toPage: Matrix): Any {
                val brush = host.brush()
                val id = wet.startStroke(ev, pointerId, brush, toPage)
                meta[id] = Meta(page, host.tool(), brush.colorIntArgb, brush.size)
                return id
            }
            override fun add(ev: MotionEvent, pointerId: Int, id: Any, predicted: MotionEvent?) =
                wet.addToStroke(ev, pointerId, id as InProgressStrokeId, predicted)
            override fun finish(ev: MotionEvent, pointerId: Int, id: Any) =
                wet.finishStroke(ev, pointerId, id as InProgressStrokeId)
            override fun cancel(id: Any) {
                wet.cancelStroke(id as InProgressStrokeId, null)
                meta.remove(id)
            }
        },
        host,
    )

    val drawing get() = feed.drawing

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
    override fun start(ev: MotionEvent, stylus: Boolean): Boolean = feed.start(ev, stylus)
    override fun move(ev: MotionEvent) = feed.move(ev)
    override fun finish(ev: MotionEvent) = feed.finish(ev)
    override fun cancel() = feed.cancel()

    companion object {
        /** [vn.noteri.core.model.PenOffset] → Matrix (row-major affine). */
        fun matrixOf(o: vn.noteri.core.model.PenOffset, out: Matrix): Matrix? {
            if (o.isIdentity) return null
            out.setValues(floatArrayOf(o.a, o.b, o.c, o.d, o.e, o.f, 0f, 0f, 1f))
            return out
        }
    }
}
