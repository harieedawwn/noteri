package vn.noteri.feature.editor.input

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewConfiguration
import vn.noteri.feature.editor.tools.ToolKind

/**
 * Routes each touch stream (ACTION_DOWN … UP) to ink, the eraser or navigation (docs/spec/ink.md, step 2–5).
 * The route is decided by the first pointer; a second finger at any time (any tool, any state) cancels the one-finger
 * action and turns it into pan/zoom, unless a pen is down (then the finger is a palm).
 */
class InputRouter(
    context: Context,
    private val zoomPan: ZoomPan,
    private val ink: Ink?,
    private val eraser: Eraser,
    private val host: Host,
    private val objects: Objects? = null,
    private val gestures: () -> GestureMap = { GestureMap.Default },
) {
    interface Host {
        fun kind(): ToolKind
        fun undo()
        fun redo()
        fun stylusSeen()
        fun drawing(active: Boolean)
        /** A multi-finger tap resolved to [action] (see [GestureMap]). */
        fun gesture(action: GestureAction) {}
        /** A tap: lifts or lowers the strip of tape under it. False = there is none, the tap means what it always means. */
        fun tapTape(sx: Float, sy: Float, stylus: Boolean): Boolean = false
        /**
         * A finished touch that never left ([l],[t])–([r],[b]): fills the bubble of an answer sheet it belongs to. [tap] =
         * short and still. False = it is no bubble, the touch means what it always means.
         */
        fun tapSheet(l: Float, t: Float, r: Float, b: Float, stylus: Boolean, tap: Boolean): Boolean = false
    }

    /** Pen/finger ink of the pen and highlighter tools; implemented by [InkInput]. */
    interface Ink {
        /** Starts a stroke at the action pointer. False when the point is off any page. */
        fun start(ev: MotionEvent, stylus: Boolean): Boolean
        fun move(ev: MotionEvent)
        fun finish(ev: MotionEvent)
        fun cancel()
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
        /**
         * Cursor mode, finger down: true when it landed on the selection frame / a handle or on an unlocked object
         * (which gets selected), so the drag moves or transforms it. False = empty paper (pan, or hold for lasso).
         */
        fun grab(sx: Float, sy: Float): Boolean = false
    }

    private enum class Mode { NONE, INK, ERASE, GESTURE, IGNORE, OBJECT, PENDING }

    val palm = PalmFilter()
    private val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val taps = MultiTapDetector(slop)
    private val engine = GestureEngine()
    private val hold = CursorHold(slop)
    private val handler = Handler(Looper.getMainLooper())
    private var holdDownAt = 0L; private var holdX = 0f; private var holdY = 0f
    private val holdTimer = Runnable { onHoldTimeout() }
    private var mode = Mode.NONE
    private var fingerInk = false
    /** Where the first pointer landed, whether it left that spot, and when the last stroke ended (tape taps). */
    private var tapX = 0f; private var tapY = 0f; private var strayed = false; private var inkUpAt = -WRITING_MS; private var writing = false
    /** Everything the first pointer touched since it landed, and whether another one joined. */
    private var minX = 0f; private var minY = 0f; private var maxX = 0f; private var maxY = 0f; private var joined = false
    private var stylusEverSeen = false

    fun onTouch(ev: MotionEvent) {
        val idx = ev.actionIndex
        val stylus = isStylus(ev, idx)
        if (stylus && !stylusEverSeen) { stylusEverSeen = true; host.stylusSeen() }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val route = palm.route(stylus, ev.eventTime, ev.getTouchMajor(idx))
                val cursorFinger = !stylus && cursorTool() && route != PalmFilter.Route.IGNORE
                mode = when {
                    cursorFinger -> if (objects?.grab(ev.x, ev.y) == true) Mode.OBJECT else Mode.PENDING
                    route == PalmFilter.Route.IGNORE -> Mode.IGNORE
                    route == PalmFilter.Route.GESTURE -> Mode.GESTURE
                    else -> if (eraserTool(ev, idx)) Mode.ERASE else if (objectTool()) Mode.OBJECT else Mode.INK
                }
                fingerInk = !stylus
                tapX = ev.x; tapY = ev.y; strayed = false; writing = ev.eventTime - inkUpAt < WRITING_MS
                minX = ev.x; maxX = ev.x; minY = ev.y; maxY = ev.y; joined = false
                taps.down(ev.eventTime, ev.getPointerId(0), ev.x, ev.y, 1)
                if (stylus) taps.cancel()
                when (mode) {
                    Mode.PENDING -> startHold(ev)
                    Mode.INK -> if (ink != null && ink.start(ev, stylus)) host.drawing(true)
                    // Off the paper (the desk margin): a finger navigates, a pen does nothing.
                    else if (stylus || ink == null) mode = Mode.IGNORE else { mode = Mode.GESTURE; zoomPan.onTouch(ev) }
                    Mode.ERASE -> { eraser.begin(ev.x, ev.y); host.drawing(true) }
                    Mode.OBJECT -> if (objects?.begin(ev.x, ev.y, stylus) != true) mode = Mode.IGNORE
                    Mode.GESTURE -> zoomPan.onTouch(ev)
                    else -> Unit
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                strayed = true; joined = true
                taps.down(ev.eventTime, ev.getPointerId(idx), ev.getX(idx), ev.getY(idx), ev.pointerCount)
                if (stylus) { palm.stylusEvent(ev.eventTime, true); taps.cancel() }
                when {
                    mode == Mode.GESTURE -> zoomPan.onTouch(ev)
                    // A pen landed while a finger acted: the pen wins, the finger action is dropped.
                    stylus && fingerInk -> { cancelAction(); mode = Mode.IGNORE }
                    // The first pointer was a pen (or a pen is down now): this finger is a resting hand.
                    !fingerInk || palm.stylusIsDown -> Unit
                    // A second finger in any tool, in any state (ink, eraser, object, cursor hold, margin): navigate.
                    else -> { cancelAction(); mode = Mode.GESTURE; val d = down(ev); zoomPan.onTouch(d); d.recycle(); zoomPan.onTouch(ev) }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until ev.pointerCount) taps.move(ev.getPointerId(i), ev.getX(i), ev.getY(i))
                if (kotlin.math.hypot(ev.x - tapX, ev.y - tapY) > slop) strayed = true
                for (i in 0 until ev.historySize) reach(ev.getHistoricalX(i), ev.getHistoricalY(i))
                reach(ev.x, ev.y)
                if (mode == Mode.PENDING && ev.pointerCount == 1) movePending(ev)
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
                if (mode == Mode.PENDING) {
                    // A tap in cursor mode: let ZoomPan see a full tap (double tap = fit), then select / clear below.
                    endHold()
                    val d = down(ev, holdDownAt, holdX, holdY); zoomPan.onTouch(d); d.recycle()
                    mode = Mode.GESTURE
                }
                when (mode) {
                    Mode.INK -> {
                        // A dot in the middle of writing stays a dot, also on a lifted strip.
                        val short = !strayed && ev.eventTime - ev.downTime < TAP_MS
                        if (tapSheet(stylus, short) || short && !writing && host.tapTape(ev.x, ev.y, stylus)) ink?.cancel() else { ink?.finish(ev); inkUpAt = ev.eventTime }
                        host.drawing(false)
                    }
                    Mode.ERASE -> { eraser.end(); host.drawing(false) }
                    Mode.OBJECT -> objects?.end(ev.x, ev.y)
                    Mode.GESTURE -> zoomPan.onTouch(ev)
                    else -> Unit
                }
                if (mode == Mode.GESTURE || mode == Mode.IGNORE) {
                    if (n >= 2) { for (a in engine.tap(n, ev.eventTime, gestures())) host.gesture(a) }
                    else if (n == 1 && mode == Mode.GESTURE) {
                        // Tape and links first; a tap they do not want goes to the object tool.
                        if (host.kind() == ToolKind.INK && tapSheet(stylus, ev.eventTime - ev.downTime < TAP_MS)) Unit
                        else if (tapeTool() && host.tapTape(ev.x, ev.y, stylus)) Unit
                        else if (objectTool()) objects?.tap(ev.x, ev.y)
                    }
                }
                mode = Mode.NONE
            }
            MotionEvent.ACTION_CANCEL -> {
                endHold()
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

    private fun reach(x: Float, y: Float) { minX = minOf(minX, x); maxX = maxOf(maxX, x); minY = minOf(minY, y); maxY = maxOf(maxY, y) }

    private fun tapSheet(stylus: Boolean, tap: Boolean) = !joined && host.tapSheet(minX, minY, maxX, maxY, stylus, tap)

    /** Drops whatever the first finger was doing (stroke, erase, object drag, cursor hold) before navigation takes over. */
    private fun cancelAction() {
        endHold()
        when (mode) {
            Mode.INK -> { ink?.cancel(); host.drawing(false) }
            Mode.ERASE -> { eraser.end(); host.drawing(false) }
            Mode.OBJECT -> objects?.cancel()
            else -> Unit
        }
    }

    /** Stylus hover keeps palm rejection armed (fingers ignored ≤ 300ms after). */
    fun onHover(ev: MotionEvent) {
        if (isStylus(ev, 0)) palm.stylusEvent(ev.eventTime, false)
    }

    private fun objectTool() = objects != null && host.kind().let {
        it == ToolKind.LASSO || it == ToolKind.TEXT || it == ToolKind.IMAGE || it == ToolKind.SHAPE ||
            it == ToolKind.CURSOR || it == ToolKind.STICKY || it == ToolKind.MIND || it == ToolKind.TAPE
    }

    /** Tools in which a tap on tape lifts it. */
    private fun tapeTool() = host.kind() != ToolKind.ERASER && host.kind() != ToolKind.TAPE

    private fun cursorTool() = objects != null && host.kind() == ToolKind.CURSOR

    private fun startHold(ev: MotionEvent) {
        holdDownAt = ev.downTime; holdX = ev.x; holdY = ev.y
        hold.down(ev.eventTime, ev.x, ev.y)
        handler.postDelayed(holdTimer, hold.holdMs)
    }

    private fun endHold() { handler.removeCallbacks(holdTimer) }

    private fun movePending(ev: MotionEvent) {
        when (hold.move(ev.eventTime, ev.x, ev.y)) {
            CursorHold.Decision.PAN -> {
                endHold(); mode = Mode.GESTURE
                val d = down(ev, holdDownAt, holdX, holdY); zoomPan.onTouch(d); d.recycle(); zoomPan.onTouch(ev)
            }
            CursorHold.Decision.LASSO -> startLasso()
            CursorHold.Decision.UNDECIDED -> Unit
        }
    }

    private fun onHoldTimeout() {
        if (mode == Mode.PENDING && hold.timeout(android.os.SystemClock.uptimeMillis()) == CursorHold.Decision.LASSO) startLasso()
    }

    /** Held still long enough: the finger now draws a lasso (or, when it just lifts, picks what is under it). */
    private fun startLasso() {
        endHold()
        mode = if (objects?.begin(holdX, holdY, false) == true) Mode.OBJECT else Mode.IGNORE
    }

    private fun eraserTool(ev: MotionEvent, idx: Int) =
        host.kind() == ToolKind.ERASER ||
            ev.getToolType(idx) == MotionEvent.TOOL_TYPE_ERASER ||
            (ev.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_SECONDARY)) != 0

    private fun down(ev: MotionEvent): MotionEvent =
        MotionEvent.obtain(ev.downTime, ev.eventTime, MotionEvent.ACTION_DOWN, ev.getX(0), ev.getY(0), ev.metaState)

    /** A synthetic DOWN at the place and time the finger first touched, for ZoomPan to start from. */
    private fun down(ev: MotionEvent, at: Long, x: Float, y: Float): MotionEvent =
        MotionEvent.obtain(ev.downTime, at, MotionEvent.ACTION_DOWN, x, y, ev.metaState)

    companion object {
        /** A press longer than this is not a tape tap; a dot sooner than [WRITING_MS] after a stroke is writing. */
        const val TAP_MS = 300L
        const val WRITING_MS = 900L

        fun isStylus(ev: MotionEvent, idx: Int): Boolean {
            val t = ev.getToolType(idx)
            return t == MotionEvent.TOOL_TYPE_STYLUS || t == MotionEvent.TOOL_TYPE_ERASER
        }
    }
}
