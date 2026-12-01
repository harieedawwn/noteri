package vn.noteri.feature.editor.select

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.canvas.SurfaceConfig
import vn.noteri.feature.editor.canvas.ViewTransform
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.input.InputRouter
import vn.noteri.feature.editor.objects.ArrowObj
import vn.noteri.feature.editor.objects.ArrowStyle
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.HeadStyle
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.editor.objects.ObjectRegistry
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.ShapeKind
import vn.noteri.feature.editor.objects.ShapeObj
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.tools.ShapeMode
import vn.noteri.feature.editor.tools.ToolKind
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pen input for the object tools (lasso, text, image, shape/mind map) on the notebook surface. It turns screen points
 * into page points, runs the selection gesture, previews live moves/shapes on the overlay and reports finished edits
 * as undoable commands through [SurfaceCallbacks]. Pointer paths allocate nothing except when a gesture starts or ends.
 */
class ObjectInput(private val h: Host, private val slop: Float) : InputRouter.Objects {
    interface Host {
        val doc: InkDocument?
        val layout: PageLayout
        val transform: ViewTransform
        val selection: SelectionModel
        val config: SurfaceConfig
        val callbacks: SurfaceCallbacks?
        val density: Float
        val renderer: PageRenderer
        val objectContext: ObjectContext
        fun pageAt(sx: Float, sy: Float): Int
        fun offset(stylus: Boolean): Matrix?
        fun invalidateView()
    }

    private enum class M { NONE, LASSO, MANIP, SHAPE, TAP }

    val gesture = SelectionGesture()
    private var mode = M.NONE
    private var page = -1
    private var lasso = FloatArray(256); private var n = 0
    private var downSx = 0f; private var downSy = 0f
    private var moved = false
    private var ax = 0f; private var ay = 0f; private var bx = 0f; private var by = 0f
    private val pt = FloatArray(2)
    private val snapPt = FloatArray(2)
    private var heldStrokes: List<InkStroke> = emptyList()
    private var heldObjects: List<PageObject> = emptyList()
    private var stylusDown = false

    private val base = Matrix(); private val live = Matrix(); private val xfm = Matrix()
    private val path = Path()
    private val corners = FloatArray(8)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    // ---- InputRouter.Objects ----

    override fun begin(sx: Float, sy: Float, stylus: Boolean): Boolean {
        val d = h.doc ?: return false
        stylusDown = stylus
        pt[0] = sx; pt[1] = sy
        h.offset(stylus)?.mapPoints(pt)
        downSx = pt[0]; downSy = pt[1]
        val p = h.pageAt(pt[0], pt[1])
        if (p < 0) return false
        page = p; moved = false
        val px = pageX(pt[0]); val py = pageY(p, pt[1])
        when (h.config.kind) {
            ToolKind.LASSO -> {
                val sel = h.selection
                if (!sel.isEmpty && sel.page == p && grab(d, sel, px, py)) { mode = M.MANIP; h.invalidateView(); return true }
                mode = M.LASSO; n = 0; addPoint(px, py)
            }
            ToolKind.SHAPE -> if (h.config.shape == ShapeMode.MIND) mode = M.TAP else { mode = M.SHAPE; ax = px; ay = py; bx = px; by = py }
            else -> mode = M.TAP
        }
        h.invalidateView()
        return true
    }

    override fun move(sx: Float, sy: Float) {
        if (mode == M.NONE) return
        pt[0] = sx; pt[1] = sy
        h.offset(stylusDown)?.mapPoints(pt)
        if (!moved && hypot(pt[0] - downSx, pt[1] - downSy) > slop) moved = true
        val px = pageX(pt[0]); val py = pageY(page, pt[1])
        when (mode) {
            M.LASSO -> if (n == 0 || hypot(px - lasso[n * 2 - 2], py - lasso[n * 2 - 1]) >= MIN_STEP / h.transform.scale) addPoint(px, py)
            M.MANIP -> gesture.drag(px, py)
            M.SHAPE -> dragShape(px, py)
            else -> Unit
        }
        h.invalidateView()
    }

    override fun end(sx: Float, sy: Float) {
        val d = h.doc
        pt[0] = sx; pt[1] = sy
        h.offset(stylusDown)?.mapPoints(pt)
        val px = pageX(pt[0]); val py = pageY(page.coerceAtLeast(0), pt[1])
        val m = mode
        mode = M.NONE
        if (d == null || page !in 0 until d.pageCount) { h.invalidateView(); return }
        when (m) {
            M.LASSO -> finishLasso(d, px, py)
            M.MANIP -> finishManip(d)
            M.SHAPE -> { dragShape(px, py); finishShape(d) }
            M.TAP -> if (!moved) tapAction(d, px, py)
            M.NONE -> Unit
        }
        h.invalidateView()
    }

    override fun cancel() {
        if (mode == M.MANIP) { h.doc?.hold(page, emptySet()); gesture.finish(); gesture.xf.reset() }
        mode = M.NONE; n = 0
        h.invalidateView()
    }

    override fun tap(sx: Float, sy: Float) { if (begin(sx, sy, false)) end(sx, sy) }

    // ---- selection ----

    /** Rebuilds the selection box after the document changed (undo/redo, edit). */
    fun refresh() {
        val d = h.doc ?: return
        val sel = h.selection
        sel.prune(d)
        if (sel.isEmpty) { gesture.clear(); return }
        val objs = sel.selectedObjects(d)
        gesture.level = h.config.snap
        gesture.setItems(sel.selectedStrokes(d), objs, sel.strokes.isEmpty() && objs.isNotEmpty() && objs.all { it.locked })
    }

    private fun grab(d: InkDocument, sel: SelectionModel, px: Float, py: Float): Boolean {
        refresh()
        if (!gesture.has) return false
        val sc = h.transform.scale
        val others = ArrayList<FloatArray>()
        for (o in d.objects(page)) if (o.id !in sel.objects && others.size < MAX_SNAP) others += FloatArray(4).also { o.bounds(it) }
        val mode = gesture.grab(px, py, HANDLE_DP * h.density / sc, KNOB_DP * h.density / sc, others, h.layout.width, h.layout.height(page))
        if (mode == SelectionGesture.Mode.NONE) return false
        heldStrokes = sel.selectedStrokes(d); heldObjects = sel.selectedObjects(d)
        d.hold(page, sel.strokes + sel.objects)
        return true
    }

    private fun finishManip(d: InkDocument) {
        gesture.finish()
        d.hold(page, emptySet())
        val cmd = SelectionActions.transform(d, h.selection, gesture.xf)
        gesture.xf.reset()
        heldStrokes = emptyList(); heldObjects = emptyList()
        if (cmd != null) h.callbacks?.edit(cmd)
        refresh()
        h.callbacks?.selectionChanged()
    }

    private fun finishLasso(d: InkDocument, px: Float, py: Float) {
        val r = if (!moved) Lasso.pick(d.strokes(page), d.objects(page), px, py, PICK_DP * h.density / h.transform.scale)
        else Lasso.select(d.strokes(page), d.objects(page), lasso, n)
        n = 0
        val grouped = Lasso.withGroups(r, d.objects(page))
        if (grouped.isEmpty) h.selection.clear() else h.selection.set(page, grouped.strokes, grouped.objects)
        refresh()
        h.callbacks?.selectionChanged()
    }

    // ---- taps (text, image, mind map) ----

    private fun tapAction(d: InkDocument, px: Float, py: Float) {
        val cb = h.callbacks ?: return
        val reach = PICK_DP * h.density / h.transform.scale
        val hit = d.objects(page).lastOrNull { it.hit(px, py, reach) }
        when (h.config.kind) {
            ToolKind.TEXT -> cb.requestText(page, if (hit is TextBox || hit is MindNode) hit.id else 0L, px, py)
            ToolKind.IMAGE -> cb.requestImage(page, px, py)
            ToolKind.SHAPE -> cb.requestMind(page, if (hit is MindNode) hit.id else 0L, px, py)
            else -> if (hit is vn.noteri.feature.editor.objects.AudioMark) cb.playAudioMark(hit.audioId, hit.posMs)
        }
    }

    // ---- shapes ----

    private fun dragShape(px: Float, py: Float) {
        val level = h.config.snap
        when (h.config.shape) {
            ShapeMode.LINE, ShapeMode.ARROW, ShapeMode.CURVE_ARROW -> { Snapping.snapLineEnd(ax, ay, px, py, level, snapPt); bx = snapPt[0]; by = snapPt[1] }
            else -> { Snapping.snapSquare(px - ax, py - ay, level, snapPt); bx = ax + snapPt[0]; by = ay + snapPt[1] }
        }
    }

    private fun finishShape(d: InkDocument) {
        val o = buildShape(d.newId()) ?: return
        h.callbacks?.edit(SelectionActions.add(page, o))
    }

    private fun buildShape(id: Long): PageObject? {
        val len = hypot(bx - ax, by - ay)
        val cfg = h.config
        val w = abs(bx - ax); val hh = abs(by - ay)
        return when (cfg.shape) {
            ShapeMode.LINE -> if (len < MIN_SHAPE) null
            else ShapeObj(id, ShapeKind.LINE, Frame((ax + bx) / 2 - len / 2, (ay + by) / 2, len, 0f, atan2(by - ay, bx - ax)), cfg.argb, cfg.size)
            ShapeMode.ELLIPSE, ShapeMode.RECT, ShapeMode.TRIANGLE ->
                if (w < MIN_SHAPE || hh < MIN_SHAPE) null
                else ShapeObj(id, if (cfg.shape == ShapeMode.ELLIPSE) ShapeKind.ELLIPSE else if (cfg.shape == ShapeMode.RECT) ShapeKind.RECT else ShapeKind.TRIANGLE,
                    Frame(minOf(ax, bx), minOf(ay, by), w, hh), cfg.argb, cfg.size)
            ShapeMode.ARROW -> if (len < MIN_SHAPE) null
            else ArrowObj(id, floatArrayOf(ax, ay, bx, by), ArrowStyle.STRAIGHT, HeadStyle.OPEN, cfg.argb, cfg.size)
            ShapeMode.CURVE_ARROW -> if (len < MIN_SHAPE) null else {
                val mx = (ax + bx) / 2 - (by - ay) * CURVE_BOW; val my = (ay + by) / 2 + (bx - ax) * CURVE_BOW
                ArrowObj(id, floatArrayOf(ax, ay, mx, my, bx, by), ArrowStyle.CURVE, HeadStyle.OPEN, cfg.argb, cfg.size)
            }
            ShapeMode.MIND -> null
        }
    }

    // ---- overlay ----

    fun draw(canvas: Canvas) {
        val d = h.doc ?: return
        val t = h.transform
        val accent = h.config.accentArgb
        val dp = h.density
        line.color = accent
        if (mode == M.LASSO && n > 1) {
            pageMatrix(page)
            path.rewind()
            for (i in 0 until n) { val x = lasso[i * 2]; val y = lasso[i * 2 + 1]; if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
            canvas.save(); canvas.concat(base)
            line.strokeWidth = 2f * dp / t.scale; line.pathEffect = DASH.also { }
            canvas.drawPath(path, line); line.pathEffect = null
            canvas.restore()
        }
        if (mode == M.SHAPE) { drawShapePreview(canvas, d) }
        val sel = h.selection
        if (sel.isEmpty || !gesture.has || sel.page !in 0 until d.pageCount) return
        pageMatrix(sel.page)
        if (mode == M.MANIP) {
            val w = h.layout.width; val hgt = h.layout.height(sel.page)
            gesture.xf.toMatrix(xfm)
            live.set(xfm); live.postConcat(base)
            canvas.save()
            val l = t.toScreenX(0f); val tp = t.toScreenY(h.layout.top(sel.page))
            canvas.clipRect(l, tp, t.toScreenX(w), t.toScreenY(h.layout.bottom(sel.page)))
            canvas.concat(live)
            h.renderer.drawInk(canvas, w, hgt, heldStrokes, live)
            ObjectRegistry.drawAll(canvas, heldObjects, h.objectContext)
            canvas.restore()
        }
        drawFrame(canvas, dp)
    }

    private fun drawFrame(canvas: Canvas, dp: Float) {
        val g = gesture
        val moving = mode == M.MANIP
        // Corners of the selection box through the live transform, then page → screen.
        val f = Frame(g.cx - g.w / 2, g.cy - g.h / 2, g.w, g.h, g.rot)
        f.corners(corners)
        if (moving) for (i in 0 until 4) {
            val x = corners[i * 2]; val y = corners[i * 2 + 1]
            corners[i * 2] = g.xf.mapX(x, y); corners[i * 2 + 1] = g.xf.mapY(x, y)
        }
        base.mapPoints(corners)
        line.strokeWidth = 1.5f * dp; line.color = h.config.accentArgb
        path.rewind(); path.moveTo(corners[0], corners[1])
        for (i in 1 until 4) path.lineTo(corners[i * 2], corners[i * 2 + 1])
        path.close()
        line.pathEffect = if (g.canTransform) null else DASH
        canvas.drawPath(path, line); line.pathEffect = null
        if (!g.canTransform) return
        fillPaint.color = 0xFFFFFFFF.toInt()
        val r = HANDLE_VISUAL_DP * dp
        for (i in 0 until 4) { canvas.drawCircle(corners[i * 2], corners[i * 2 + 1], r, fillPaint); canvas.drawCircle(corners[i * 2], corners[i * 2 + 1], r, line) }
        // Knob above the top edge (middle of TL–TR, pushed outwards).
        val mx = (corners[0] + corners[2]) / 2; val my = (corners[1] + corners[3]) / 2
        val ex = (corners[0] + corners[2] + corners[4] + corners[6]) / 4; val ey = (corners[1] + corners[3] + corners[5] + corners[7]) / 4
        val dx = mx - ex; val dy = my - ey; val len = hypot(dx, dy).coerceAtLeast(1f)
        val kx = mx + dx / len * KNOB_DP * dp; val ky = my + dy / len * KNOB_DP * dp
        canvas.drawLine(mx, my, kx, ky, line)
        canvas.drawCircle(kx, ky, r, fillPaint); canvas.drawCircle(kx, ky, r, line)
    }

    private fun drawShapePreview(canvas: Canvas, d: InkDocument) {
        val o = buildShape(-1L) ?: return
        pageMatrix(page)
        canvas.save()
        val t = h.transform
        canvas.clipRect(t.toScreenX(0f), t.toScreenY(h.layout.top(page)), t.toScreenX(h.layout.width), t.toScreenY(h.layout.bottom(page)))
        canvas.concat(base)
        ObjectRegistry.draw(canvas, o, h.objectContext)
        canvas.restore()
    }

    // ---- helpers ----

    private fun pageMatrix(p: Int) {
        val t = h.transform
        base.setScale(t.scale, t.scale)
        base.postTranslate(t.toScreenX(0f), t.toScreenY(h.layout.top(p)))
    }

    private fun pageX(sx: Float) = h.transform.toWorldX(sx)
    private fun pageY(p: Int, sy: Float) = h.transform.toWorldY(sy) - h.layout.top(p)

    private fun addPoint(x: Float, y: Float) {
        if (n * 2 + 2 > lasso.size) lasso = lasso.copyOf(lasso.size * 2)
        lasso[n * 2] = x; lasso[n * 2 + 1] = y; n++
    }

    private companion object {
        const val MIN_STEP = 2f
        const val MIN_SHAPE = 6f
        const val CURVE_BOW = 0.25f
        const val MAX_SNAP = 40
        const val HANDLE_DP = 24f
        const val HANDLE_VISUAL_DP = 6f
        const val KNOB_DP = 34f
        const val PICK_DP = 10f
        val DASH = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }
}
