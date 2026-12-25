package vn.noteri.feature.editor.input

import android.animation.ValueAnimator
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.PathInterpolator
import android.widget.OverScroller
import vn.noteri.core.design.Motion
import vn.noteri.feature.editor.canvas.ViewTransform
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Finger navigation: one-finger pan, two-finger pinch + pan, fling with decay, rubber band at the edges,
 * double-tap toggles fit-width / 2×. Mutates [t] in place and tells [host]; no allocation per move.
 */
class ZoomPan(private val view: View, private val t: ViewTransform, private val host: Host) {
    interface Host {
        /** Legal translation range for the current scale: minTx, maxTx, minTy, maxTy. */
        fun bounds(out: FloatArray)
        /** px per point when the page fills the width (zoom 1). */
        fun fitScale(): Float
        fun reducedMotion(): Boolean
        fun onTransform()
        /** Gesture and any fling/settle animation ended; re-render at the new scale. */
        fun onSettled()
        /** "Khóa trang vào giữa": no sideways panning, the page stays centred; zoom and vertical scroll still work. */
        fun lockCenter(): Boolean = false
        /** PDF magnet: where ty should come to rest after a fling (nearest page), or null for free scrolling. */
        fun magnetTy(ty: Float): Float? = null
    }

    private val cfg = ViewConfiguration.get(view.context)
    private val scroller = OverScroller(view.context)
    private var velocity: VelocityTracker? = null
    private val b = FloatArray(4)
    private var lastFx = 0f; private var lastFy = 0f; private var lastSpan = 0f
    private var animator: ValueAnimator? = null
    private var lastTapAt = 0L; private var lastTapX = 0f; private var lastTapY = 0f
    private var downAt = 0L; private var downX = 0f; private var downY = 0f
    private var moved = false
    var active = false; private set

    fun onTouch(ev: MotionEvent) {
        val v = velocity ?: VelocityTracker.obtain().also { velocity = it }
        v.addMovement(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                stopMotion(); active = true; moved = false
                downAt = ev.eventTime; downX = ev.x; downY = ev.y
                focus(ev, -1)
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                moved = true
                // The focus jumps when a finger joins or leaves; samples from before the jump would fake a fling.
                v.clear()
                focus(ev, if (ev.actionMasked == MotionEvent.ACTION_POINTER_UP) ev.actionIndex else -1)
            }
            MotionEvent.ACTION_MOVE -> move(ev)
            MotionEvent.ACTION_UP -> {
                active = false
                if (!moved && ev.eventTime - downAt < ViewConfiguration.getTapTimeout() * 2) tap(ev) else release(v)
                v.recycle(); velocity = null
            }
            MotionEvent.ACTION_CANCEL -> { active = false; v.recycle(); velocity = null; settle() }
        }
    }

    private fun focus(ev: MotionEvent, skip: Int) {
        var sx = 0f; var sy = 0f; var n = 0
        for (i in 0 until ev.pointerCount) if (i != skip) { sx += ev.getX(i); sy += ev.getY(i); n++ }
        if (n == 0) return
        lastFx = sx / n; lastFy = sy / n
        var span = 0f
        for (i in 0 until ev.pointerCount) if (i != skip) span += hypot(ev.getX(i) - lastFx, ev.getY(i) - lastFy)
        lastSpan = span / n
    }

    private fun move(ev: MotionEvent) {
        val prevFx = lastFx; val prevFy = lastFy; val prevSpan = lastSpan
        focus(ev, -1)
        if (!moved && abs(ev.x - downX) < cfg.scaledTouchSlop && abs(ev.y - downY) < cfg.scaledTouchSlop && ev.pointerCount == 1) {
            lastFx = prevFx; lastFy = prevFy; return
        }
        moved = true
        if (ev.pointerCount > 1 && prevSpan > 0f && lastSpan > 0f) {
            val fit = host.fitScale()
            t.zoomAround(prevFx, prevFy, lastSpan / prevSpan, fit * ViewTransform.MIN_ZOOM, fit * ViewTransform.MAX_ZOOM)
        }
        host.bounds(b)
        var dx = lastFx - prevFx; var dy = lastFy - prevFy
        if (t.overscrollX(b) != 0f) dx *= resist(t.overscrollX(b), view.width.toFloat())
        if (t.overscrollY(b) != 0f) dy *= resist(t.overscrollY(b), view.height.toFloat())
        if (host.lockCenter()) dx = 0f
        t.panBy(dx, dy)
        if (host.lockCenter()) t.tx = (b[0] + b[1]) / 2
        host.onTransform()
    }

    private fun resist(over: Float, dim: Float) = (1f - abs(over) / (dim * 0.5f)).coerceIn(0.1f, 1f) * 0.5f

    private fun release(v: VelocityTracker) {
        v.computeCurrentVelocity(1000, cfg.scaledMaximumFlingVelocity.toFloat())
        val vx = if (host.lockCenter()) 0f else v.xVelocity; val vy = v.yVelocity
        host.bounds(b)
        val inside = t.overscrollX(b) == 0f && t.overscrollY(b) == 0f
        if (inside && hypot(vx, vy) > cfg.scaledMinimumFlingVelocity) {
            scroller.fling(t.tx.toInt(), t.ty.toInt(), vx.toInt(), vy.toInt(),
                b[0].toInt(), b[1].toInt(), b[2].toInt(), b[3].toInt(), view.width / 8, view.height / 8)
            view.postInvalidateOnAnimation()
        } else settle()
    }

    /** Called from View.computeScroll each frame while a fling runs. */
    fun computeScroll() {
        if (!scroller.computeScrollOffset()) return
        t.tx = scroller.currX.toFloat(); t.ty = scroller.currY.toFloat()
        host.onTransform()
        if (!scroller.isFinished) view.postInvalidateOnAnimation()
        else if (!magnet()) settle()
    }

    /** After a fling: glides to the nearest page when the host asks for it. True when it took over. */
    private fun magnet(): Boolean {
        val target = host.magnetTy(t.ty) ?: return false
        if (abs(target - t.ty) < 1f) return false
        val from = ViewTransform(t.scale, t.tx, t.ty)
        host.bounds(b)
        val to = ViewTransform(t.scale, t.tx, target).also { it.clampTo(b) }
        run(from, to)
        return true
    }

    /** Glides to an exact camera ([scale], [tx], [ty]); used by "Vừa khung". */
    fun animateToCamera(scale: Float, tx: Float, ty: Float) {
        run(ViewTransform(t.scale, t.tx, t.ty), ViewTransform(scale, tx, ty))
    }

    /** The last tap was used for something else: it cannot be the first half of a double tap. */
    fun forgetTap() { lastTapAt = 0L }

    private fun tap(ev: MotionEvent) {
        val near = hypot(ev.x - lastTapX, ev.y - lastTapY) < cfg.scaledDoubleTapSlop
        if (ev.eventTime - lastTapAt < ViewConfiguration.getDoubleTapTimeout() && near) {
            lastTapAt = 0L
            val fit = host.fitScale()
            val target = if (t.scale > fit * 1.2f) fit else fit * 2f
            animateTo(ev.x, ev.y, target)
        } else {
            lastTapAt = ev.eventTime; lastTapX = ev.x; lastTapY = ev.y
            settle()
        }
    }

    /** Springs back inside the bounds (rubber band) and then reports settled. */
    fun settle() {
        host.bounds(b)
        val from = ViewTransform(t.scale, t.tx, t.ty)
        val to = ViewTransform(t.scale, t.tx, t.ty).also { it.clampTo(b); if (host.lockCenter()) it.tx = (b[0] + b[1]) / 2 }
        if (from.tx == to.tx && from.ty == to.ty) { host.onSettled(); return }
        run(from, to)
    }

    private fun animateTo(fx: Float, fy: Float, scale: Float) {
        val from = ViewTransform(t.scale, t.tx, t.ty)
        val to = ViewTransform(t.scale, t.tx, t.ty)
        to.zoomAround(fx, fy, scale / t.scale, 0f, Float.MAX_VALUE)
        // Clamp at the target scale so the end state is legal.
        t.set(to); host.bounds(b); to.clampTo(b); t.set(from)
        run(from, to)
    }

    private fun run(from: ViewTransform, to: ViewTransform) {
        animator?.cancel()
        if (host.reducedMotion()) { t.set(to); host.onTransform(); host.onSettled(); return }
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = Motion.MEDIUM_MS.toLong()
            interpolator = EASE
            addUpdateListener {
                val f = it.animatedValue as Float
                t.scale = from.scale + (to.scale - from.scale) * f
                t.tx = from.tx + (to.tx - from.tx) * f
                t.ty = from.ty + (to.ty - from.ty) * f
                host.onTransform()
                if (f == 1f) host.onSettled()
            }
            start()
        }
    }

    fun stopMotion() {
        animator?.cancel(); animator = null
        if (!scroller.isFinished) scroller.forceFinished(true)
    }

    private companion object {
        /** Motion.standard as an Android interpolator. */
        val EASE = PathInterpolator(0.2f, 0f, 0f, 1f)
    }
}
