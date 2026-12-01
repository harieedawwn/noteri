package vn.noteri.feature.editor.input

import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import vn.noteri.feature.editor.tools.ToolKind

/**
 * Routes each touch stream (ACTION_DOWN … UP) to ink, the eraser or navigation (docs/spec/ink.md, step 2–5).
 * The route is decided by the first pointer; a second finger during a short finger stroke turns it into a pinch.
 */
class InputRouter(
    context: Context,
    private val zoomPan: ZoomPan,
    private val ink: InkInput?,
    private val eraser: Eraser,
    private val host: Host,
    private val objects: Objects? = null,
) {
    interface Host {
        fun kind(): ToolKind
        fun undo()
        fun redo()
        fun stylusSeen()
        fun drawing(active: Boolean)
    }

    /** Eraser contract, implemented by the surface (it owns the page geometry). */
    interface Eraser {
        fun begin(sx: Float, sy: Float)
        fun moveTo(sx: Float, sy: Float)
        fun end()
    }

    /** Pen input of the object tools (lasso, text, image, shape), in screen px. Implemented by the surface. */
    interface Objects {
        fun begin(sx: Float, sy: Float, stylus: Boolean): Boolean
        fun move(sx: Float, sy: Float)
        fun end(sx: Float, sy: Float)
        fun cancel()
        /** A finger tap (the route was navigation): lets the object tools select / place with a finger. */
        fun tap(sx: Float, sy: Float)
    }

    private enum class Mode { NONE, INK, ERASE, GESTURE, IGNORE, OBJECT }

    val palm = PalmFilter()
    private val taps = MultiTapDetector(ViewConfiguration.get(context).scaledTouchSlop.toFloat())
    private var mode = Mode.NONE
    private var fingerInk = false
    private var strokeStart = 0L
    private var stylusEverSeen = false

    fun onTouch(ev: MotionEvent) {
        val idx = ev.actionIndex
        val stylus = isStylus(ev, idx)
        if (stylus && !stylusEverSeen) { stylusEverSeen = true; host.stylusSeen() }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                mode = when (palm.route(stylus, ev.eventTime, ev.getTouchMajor(idx))) {
                    PalmFilter.Route.IGNORE -> Mode.IGNORE
                    PalmFilter.Route.GESTURE -> Mode.GESTURE
                    PalmFilter.Route.INK -> if (eraserTool(ev, idx)) Mode.ERASE else if (objectTool()) Mode.OBJECT else Mode.INK
                }
                fingerInk = !stylus
                strokeStart = ev.eventTime
                taps.down(ev.eventTime, 0, ev.x, ev.y, 1)
                when (mode) {
                    Mode.INK -> if (ink == null || !ink.start(ev, stylus)) mode = Mode.IGNORE else host.drawing(true)
                    Mode.ERASE -> { eraser.begin(ev.x, ev.y); host.drawing(true) }
                    Mode.OBJECT -> if (objects?.begin(ev.x, ev.y, stylus) != true) mode = Mode.IGNORE
                    Mode.GESTURE -> zoomPan.onTouch(ev)
                    else -> Unit
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                taps.down(ev.eventTime, idx, ev.getX(idx), ev.getY(idx), ev.pointerCount)
                if (stylus) palm.stylusEvent(ev.eventTime, true)
                if (mode == Mode.INK && fingerInk && !stylus && ev.eventTime - strokeStart < PINCH_TAKEOVER_MS) {
                    // Second finger right after a finger stroke began: the user meant to pinch, not draw.
                    ink?.cancel(); host.drawing(false)
                    mode = Mode.GESTURE
                    val d = down(ev); zoomPan.onTouch(d); d.recycle(); zoomPan.onTouch(ev)
                } else if (mode == Mode.INK && fingerInk && stylus) {
                    ink?.cancel(); host.drawing(false); mode = Mode.IGNORE
                } else if (mode == Mode.OBJECT && fingerInk) {
                    objects?.cancel(); mode = Mode.IGNORE
                } else if (mode == Mode.GESTURE) zoomPan.onTouch(ev)
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until ev.pointerCount) taps.move(i, ev.getX(i), ev.getY(i))
                when (mode) {
                    Mode.INK -> ink?.move(ev)
                    Mode.ERASE -> eraser.moveTo(ev.x, ev.y)
                    Mode.OBJECT -> objects?.move(ev.x, ev.y)
                    Mode.GESTURE -> zoomPan.onTouch(ev)
                    else -> Unit
                }
            }
            MotionEvent.ACTION_POINTER_UP -> if (mode == Mode.GESTURE) zoomPan.onTouch(ev)
            MotionEvent.ACTION_UP -> {
                if (stylus) palm.stylusEvent(ev.eventTime, false)
                val n = taps.up(ev.eventTime)
                when (mode) {
                    Mode.INK -> { ink?.finish(ev); host.drawing(false) }
                    Mode.ERASE -> { eraser.end(); host.drawing(false) }
                    Mode.OBJECT -> objects?.end(ev.x, ev.y)
                    Mode.GESTURE -> zoomPan.onTouch(ev)
                    else -> Unit
                }
                if (mode == Mode.GESTURE || mode == Mode.IGNORE) {
                    if (n == 2) host.undo() else if (n == 3) host.redo()
                    else if (n == 1 && mode == Mode.GESTURE && objectTool()) objects?.tap(ev.x, ev.y)
                }
                mode = Mode.NONE
            }
            MotionEvent.ACTION_CANCEL -> {
                when (mode) {
                    Mode.INK -> { ink?.cancel(); host.drawing(false) }
                    Mode.ERASE -> { eraser.end(); host.drawing(false) }
                    Mode.OBJECT -> objects?.cancel()
                    Mode.GESTURE -> zoomPan.onTouch(ev)
                    else -> Unit
                }
                taps.cancel(); mode = Mode.NONE
            }
        }
    }

    /** Stylus hover keeps palm rejection armed (fingers ignored ≤ 300ms after). */
    fun onHover(ev: MotionEvent) {
        if (isStylus(ev, 0)) palm.stylusEvent(ev.eventTime, false)
    }

    private fun objectTool() = objects != null && host.kind().let { it == ToolKind.LASSO || it == ToolKind.TEXT || it == ToolKind.IMAGE || it == ToolKind.SHAPE }

    private fun eraserTool(ev: MotionEvent, idx: Int) =
        host.kind() == ToolKind.ERASER ||
            ev.getToolType(idx) == MotionEvent.TOOL_TYPE_ERASER ||
            (ev.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_SECONDARY)) != 0

    private fun down(ev: MotionEvent): MotionEvent =
        MotionEvent.obtain(ev.downTime, ev.eventTime, MotionEvent.ACTION_DOWN, ev.getX(0), ev.getY(0), ev.metaState)

    companion object {
        const val PINCH_TAKEOVER_MS = 200L

        fun isStylus(ev: MotionEvent, idx: Int): Boolean {
            val t = ev.getToolType(idx)
            return t == MotionEvent.TOOL_TYPE_STYLUS || t == MotionEvent.TOOL_TYPE_ERASER
        }
    }
}
