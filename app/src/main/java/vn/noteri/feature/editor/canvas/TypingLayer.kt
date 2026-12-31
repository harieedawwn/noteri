package vn.noteri.feature.editor.canvas

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.input.ZoomPan
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.MindNodeType
import vn.noteri.feature.editor.objects.ObjectRegistry
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.objects.TextMetrics
import vn.noteri.feature.editor.select.ObjectInput
import vn.noteri.feature.editor.select.Typing
import kotlin.math.hypot

/**
 * Typing on the page ([Typing]): draws the object being typed into, keeps the [TypingField] exactly over its text, and
 * moves the page just enough for the caret to stay above the keyboard; the page goes back when typing ends.
 */
class TypingLayer(private val view: FrameLayout, private val h: ObjectInput.Host, private val zoomPan: ZoomPan, private val cache: () -> PageCache) {
    var typing = Typing()
        set(v) { field.onChange = {}; field = v; v.onChange = ::sync; if (v.active) sync() }
    /** Screen y (px in the view) above which the page can be seen; below it are the keyboard and its bar. 0 = all of it. */
    var edge = 0f
        set(v) { if (field != v) { field = v; if (active) follow(animate = false) } }

    private var field: TypingField? = null
    private var openId = 0L
    val active get() = field != null
    /** The camera from before typing; null once the user moved the page. */
    private var home: ViewTransform? = null
    /** Page of an ended session that is still drawn here until the page cache has caught up; −1 = none. */
    private var lingering = -1
    private var page = 0

    private val base = Matrix()
    private val shape = Path()
    private val pt = FloatArray(2)
    private val box = FloatArray(4)
    private var above: List<PageObject> = emptyList()
    private var ink: List<InkStroke> = emptyList()
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val hint = Paint(Paint.ANTI_ALIAS_FLAG)

    // ---- session ----

    private fun sync() {
        val e = typing.edit; val o = typing.target
        if (e == null || o == null) { close(); return }
        page = e.page
        var f = field
        if (f != null && openId != e.id) { view.removeView(f); f = null }
        if (f == null) {
            lingering = -1; openId = e.id
            home = ViewTransform().also { it.set(h.transform) }
            f = TypingField(view.context).also { n ->
                n.open(e.text, caretAt(o, e.x, e.y))
                n.onText = { h.callbacks?.typed(it) }
                n.onCaret = { follow(animate = true) }
                view.addView(n, FrameLayout.LayoutParams(1, 1))
                field = n
                n.requestFocus()
                n.post { if (field === n) keyboard().showSoftInput(n, 0) }
            }
        }
        val t = textOf(o)
        f.look(t.size, t.bold, t.center)
        val height = TextMetrics.layout(e.text.ifEmpty { " " }, t.size, t.bold, t.w, t.center).height
        val lp = f.layoutParams
        if (lp.width != t.w.toInt() || lp.height != height) { lp.width = t.w.toInt().coerceAtLeast(1); lp.height = height; f.layoutParams = lp }
        cover(o)
        place()
        follow(animate = true)
        h.invalidateView()
    }

    private fun close() {
        val f = field ?: return
        field = null; lingering = page
        if (view.isAttachedToWindow) keyboard().hideSoftInputFromWindow(view.windowToken, 0)
        view.removeView(f)
        val back = home; home = null
        if (back != null && view.isAttachedToWindow) zoomPan.animateToCamera(back.scale, back.tx, back.ty) else zoomPan.settle()
        h.invalidateView()
    }

    private fun keyboard() = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

    /** Screen turned or resized: the old camera means nothing any more. */
    fun resized() { home = null; if (active) { place(); follow(animate = false) } }

    // ---- where the text is ----

    /** Text of an object: [x],[y] = its top-left inside the unturned frame, [w] = wrap width. */
    private class Text(val frame: Frame, val x: Float, val y: Float, val w: Float, val size: Float, val bold: Boolean, val center: Boolean)

    private fun textOf(o: PageObject): Text = when (o) {
        is MindNode -> Text(o.frame, MindNode.PAD_X, MindNode.PAD_Y, o.frame.w - 2 * MindNode.PAD_X, o.fontSize(), o.isRoot, true)
        is TextBox -> (if (o.isSticky) TextBox.STICKY_PAD else 0f).let { Text(o.frame, it, it, o.frame.w - 2 * it, o.fontSize, o.bold, false) }
        else -> error("no text in $o")
    }

    private fun caretAt(o: PageObject, px: Float, py: Float): Int {
        val e = typing.edit ?: return 0
        if (px.isNaN() || e.text.isEmpty() || !o.hit(px, py, 0f)) return e.text.length
        val t = textOf(o)
        val l = TextMetrics.layout(e.text, t.size, t.bold, t.w, t.center)
        val y = t.frame.localY(px, py) + t.frame.h / 2 - t.y
        return if (y >= l.height) e.text.length else l.getOffsetForHorizontal(l.getLineForVertical(y.toInt()), t.frame.localX(px, py) + t.frame.w / 2 - t.x)
    }

    /** Screen position of the point ([lx],[ly]) of the text into [pt]. */
    private fun toScreen(t: Text, lx: Float, ly: Float) {
        pt[0] = t.x + lx - t.frame.w / 2; pt[1] = t.y + ly - t.frame.h / 2
        val c = kotlin.math.cos(t.frame.rot); val s = kotlin.math.sin(t.frame.rot)
        val x = t.frame.cx + pt[0] * c - pt[1] * s; val y = t.frame.cy + pt[0] * s + pt[1] * c
        pt[0] = h.transform.toScreenX(x); pt[1] = h.transform.toScreenY(h.layout.top(page) + y)
    }

    /** Puts the field over the text; called whenever the camera moves. */
    fun place() {
        val f = field ?: return; val o = typing.target ?: return
        if (page >= h.layout.count) return
        val t = textOf(o); val sc = h.transform.scale
        toScreen(t, 0f, 0f)
        f.pivotX = 0f; f.pivotY = 0f
        f.scaleX = sc; f.scaleY = sc; f.rotation = Math.toDegrees(t.frame.rot.toDouble()).toFloat()
        f.translationX = pt[0]; f.translationY = pt[1]
        f.caret(h.config.accentArgb, Math.round(CARET_DP * h.density / sc).coerceAtLeast(1))
    }

    /** Moves the page by as little as it takes to show the whole object, or the line with the caret when it is too big for the room left. */
    private fun follow(animate: Boolean) {
        val f = field ?: return; val o = typing.target ?: return; val e = typing.edit ?: return
        if (view.width == 0 || page >= h.layout.count) return
        val t = textOf(o)
        val l = TextMetrics.layout(e.text.ifEmpty { " " }, t.size, t.bold, t.w, t.center)
        val at = f.selectionEnd.coerceIn(0, e.text.length)
        val row = l.getLineForOffset(at); val x = l.getPrimaryHorizontal(at)
        toScreen(t, x, l.getLineTop(row).toFloat())
        val x0 = pt[0]; val y0 = pt[1]
        toScreen(t, x, l.getLineBottom(row).toFloat())
        val m = EditorTokens.typingRoom.value * h.density
        val bottom = if (edge > 0f) edge else view.height.toFloat()
        o.bounds(box)
        val c = h.transform; val top = h.layout.top(page)
        val oy0 = c.toScreenY(top + box[1]); val oy1 = c.toScreenY(top + box[3]); val ox0 = c.toScreenX(box[0]); val ox1 = c.toScreenX(box[2])
        val dy = if (oy1 - oy0 <= bottom - 2 * m) shift(oy0, oy1, 0f, bottom - m) else shift(minOf(y0, pt[1]), maxOf(y0, pt[1]), m, bottom - m)
        val dx = if (h.config.lockCenter) 0f else if (ox1 - ox0 <= view.width) shift(ox0, ox1, 0f, view.width.toFloat()) else shift(minOf(x0, pt[0]), maxOf(x0, pt[0]), m, view.width - m)
        if (dx == 0f && dy == 0f) return
        if (animate) zoomPan.animateToCamera(c.scale, c.tx + dx, c.ty + dy) else zoomPan.jumpTo(c.tx + dx, c.ty + dy)
    }

    private fun shift(from: Float, to: Float, min: Float, max: Float) = if (to > max) max - to else if (from < min) min - from else 0f

    /** How far below its usual end the page may be pushed up while the keyboard covers part of it. */
    val extraRoom: Float get() = if (active && edge > 0f) (view.height - edge).coerceAtLeast(0f) else 0f

    // ---- touch: outside the text a tap ends typing, a drag moves the page ----

    private var own = false; private var strayed = false; private var downX = 0f; private var downY = 0f
    private val slop = ViewConfiguration.get(view.context).scaledTouchSlop

    fun onTouch(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) { own = active; strayed = false; downX = ev.x; downY = ev.y }
        if (!own) return false
        if (ev.pointerCount > 1 || hypot(ev.x - downX, ev.y - downY) > slop) { strayed = true; home = null }
        zoomPan.onTouch(ev)
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
            own = false
            if (!strayed && ev.actionMasked == MotionEvent.ACTION_UP) h.callbacks?.typingDone()
        }
        return true
    }

    // ---- drawing ----

    /** What lies on top of an opaque paper or node, so that writing on a sticky stays visible while it is edited. */
    private fun cover(o: PageObject) {
        above = emptyList(); ink = emptyList()
        val d = h.doc ?: return
        if (o is TextBox && !o.isSticky || page >= d.pageCount) return
        o.bounds(box)
        ink = d.strokes(page).filter { it.bounds.let { b -> b[0] <= box[2] && b[2] >= box[0] && b[1] <= box[3] && b[3] >= box[1] } }
        val all = d.objects(page); val i = all.indexOfFirst { it.id == o.id }
        if (i < 0) return
        val now = typing.live.associateBy { it.id }; val b = FloatArray(4)
        above = all.subList(i + 1, all.size).filter { it.id !in now && !it.ofPage && !ObjectRegistry.isOver(it) && run { it.bounds(b); b[0] <= box[2] && b[2] >= box[0] && b[1] <= box[3] && b[3] >= box[1] } }
    }

    /** True when it drew the page's selection layer (nothing else belongs on top while typing). */
    fun draw(canvas: Canvas): Boolean {
        if (!active) {
            if (lingering < 0) return false
            if (lingering >= h.layout.count || cache().fresh(lingering)) { lingering = -1; return false }
        }
        val o = typing.target ?: return false
        val t = h.transform
        base.setScale(t.scale, t.scale); base.postTranslate(t.toScreenX(0f), t.toScreenY(h.layout.top(page)))
        canvas.save()
        canvas.clipRect(t.toScreenX(0f), t.toScreenY(h.layout.top(page)), t.toScreenX(h.layout.width), t.toScreenY(h.layout.bottom(page)))
        canvas.concat(base)
        if (typing.links.isNotEmpty()) MindNodeType.drawUnder(canvas, typing.links)
        for (i in typing.live.indices) ObjectRegistry.draw(canvas, typing.live[i], h.objectContext)
        if (above.isNotEmpty() || ink.isNotEmpty()) {
            canvas.save()
            outline(textOf(o).frame, 0f); canvas.clipPath(shape)
            for (i in above.indices) ObjectRegistry.draw(canvas, above[i], h.objectContext)
            h.renderer.drawInk(canvas, h.layout.width, h.layout.height(page), ink, base)
            canvas.restore()
        }
        if (active && o is TextBox && !o.isSticky) drawBox(canvas, o, t.scale)
        canvas.restore()
        return active
    }

    /** A text box has no paper of its own: a dashed frame shows where it is, a hint what to do in it. */
    private fun drawBox(canvas: Canvas, o: TextBox, scale: Float) {
        val dp = h.density / scale
        line.color = h.config.accentArgb; line.strokeWidth = LINE_DP * dp; line.pathEffect = DASH
        outline(o.frame, FRAME_GAP_DP * dp)
        canvas.drawPath(shape, line)
        if (o.text.isNotEmpty()) return
        val l = TextMetrics.layout(h.config.textHint, o.fontSize, o.bold, o.frame.w)
        canvas.save()
        canvas.translate(o.frame.cx, o.frame.cy); canvas.rotate(Math.toDegrees(o.frame.rot.toDouble()).toFloat()); canvas.translate(-o.frame.w / 2, -o.frame.h / 2)
        hint.set(l.paint); hint.color = h.config.accentArgb; hint.alpha = HINT_ALPHA
        canvas.drawText(h.config.textHint, 0f, l.getLineBaseline(0).toFloat(), hint)
        canvas.restore()
    }

    private fun outline(f: Frame, gap: Float) {
        shape.rewind()
        shape.addRect(-f.w / 2 - gap, -f.h / 2 - gap, f.w / 2 + gap, f.h / 2 + gap, Path.Direction.CW)
        turn.setRotate(Math.toDegrees(f.rot.toDouble()).toFloat()); turn.postTranslate(f.cx, f.cy)
        shape.transform(turn)
    }
    private val turn = Matrix()

    private companion object {
        const val CARET_DP = 2f
        const val LINE_DP = 1.5f
        const val FRAME_GAP_DP = 5f
        const val HINT_ALPHA = 150
        val DASH = DashPathEffect(floatArrayOf(6f, 5f), 0f)
    }
}
