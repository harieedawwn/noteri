package vn.noteri.feature.editor.select

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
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
import vn.noteri.feature.editor.objects.MindMapOps
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.editor.objects.ObjectRegistry
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.ShapeKind
import vn.noteri.feature.editor.objects.ShapeObj
import vn.noteri.feature.editor.objects.TapeObj
import vn.noteri.feature.editor.objects.TapeState
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.tools.TapePlan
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
        val tapes: TapeState
        /** Distance between ruled rows of the paper, 0 = none (tape snaps to them). */
        fun rowStep(page: Int): Float
        /** A tap at ([x],[y]) of [page]: fills the bubble of an answer sheet under it. False = there is none. */
        fun tickSheet(page: Int, x: Float, y: Float): Boolean = false
        fun pageAt(sx: Float, sy: Float): Int
        fun offset(stylus: Boolean): Matrix?
        fun invalidateView()
    }

    private enum class M { NONE, LASSO, MANIP, SHAPE, TAP, PLUS, LINK, TAPE }

    val gesture = SelectionGesture()
    private var mode = M.NONE
    private var page = -1
    private var lasso = FloatArray(256); private var n = 0
    private var downSx = 0f; private var downSy = 0f
    private var moved = false
    private var downAt = 0L
    /** A finger is on a strip of tape that was not selected: a tap lifts it, a drag or a hold selects it. */
    private var quiet = false
    private var tapeRow = 0f to 0f
    private var ax = 0f; private var ay = 0f; private var bx = 0f; private var by = 0f
    private val pt = FloatArray(2)
    private val snapPt = FloatArray(2)
    private var heldStrokes: List<InkStroke> = emptyList()
    private var heldObjects: List<PageObject> = emptyList()
    private var stylusDown = false
    private var linkX = 0f; private var linkY = 0f
    /** Text tool ghost "Nhập văn bản…": placed by the first tap, typed into by a tap on it. */
    private var ghostOn = false; private var ghostPage = -1; private var ghostX = 0f; private var ghostY = 0f
    private val handlePt = FloatArray(2)

    private val base = Matrix(); private val live = Matrix(); private val xfm = Matrix()
    private val path = Path()
    private val corners = FloatArray(8)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // ---- InputRouter.Objects ----

    override fun begin(sx: Float, sy: Float, stylus: Boolean): Boolean {
        val d = h.doc ?: return false
        stylusDown = stylus
        pt[0] = sx; pt[1] = sy
        h.offset(stylus)?.mapPoints(pt)
        downSx = pt[0]; downSy = pt[1]
        val p = h.pageAt(pt[0], pt[1])
        if (p < 0) return false
        page = p; moved = false; downAt = SystemClock.uptimeMillis()
        val px = pageX(pt[0]); val py = pageY(p, pt[1])
        when (h.config.kind) {
            ToolKind.LASSO, ToolKind.CURSOR -> {
                val sel = h.selection
                val handle = mindHandle(d, px, py)
                if (handle != M.NONE) { mode = handle; linkX = px; linkY = py; h.invalidateView(); return true }
                if (!sel.isEmpty && sel.page == p && grab(d, sel, px, py)) { mode = M.MANIP; h.invalidateView(); return true }
                mode = M.LASSO; n = 0; addPoint(px, py)
            }
            ToolKind.MIND -> {
                val sel = h.selection
                val handle = mindHandle(d, px, py)
                if (handle != M.NONE) { mode = handle; linkX = px; linkY = py; h.invalidateView(); return true }
                if (!sel.isEmpty && sel.page == p && grab(d, sel, px, py)) { mode = M.MANIP; h.invalidateView(); return true }
                mode = M.TAP
            }
            ToolKind.TAPE -> {
                val sel = h.selection
                if (!sel.isEmpty && sel.page == p && grab(d, sel, px, py)) mode = M.MANIP
                else { mode = M.TAPE; ax = px; ay = py; bx = px; by = py; tapeRow = TapePlan.row(d.strokes(p), h.rowStep(p), py, h.config.size) }
            }
            ToolKind.SHAPE -> { mode = M.SHAPE; ax = px; ay = py; bx = px; by = py }
            else -> mode = M.TAP
        }
        h.invalidateView()
        return true
    }

    override fun move(sx: Float, sy: Float) {
        if (mode == M.NONE) return
        pt[0] = sx; pt[1] = sy
        h.offset(stylusDown)?.mapPoints(pt)
        if (!moved && hypot(pt[0] - downSx, pt[1] - downSy) > slop) { moved = true; if (quiet) pickUpTape() }
        val px = pageX(pt[0]); val py = pageY(page, pt[1])
        when (mode) {
            M.LASSO -> if (n == 0 || hypot(px - lasso[n * 2 - 2], py - lasso[n * 2 - 1]) >= MIN_STEP / h.transform.scale) addPoint(px, py)
            M.MANIP -> gesture.drag(px, py)
            M.SHAPE -> dragShape(px, py)
            M.LINK -> { linkX = px; linkY = py }
            M.TAPE -> { bx = px; by = py }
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
        val tap = !moved && SystemClock.uptimeMillis() - downAt < InputRouter.TAP_MS
        val wasQuiet = quiet; quiet = false
        if (wasQuiet) {
            gesture.finish(); gesture.xf.reset(); heldObjects = emptyList(); heldStrokes = emptyList()
            if (tap) { h.selection.clear(); toggleTape(d, px, py) }
            refresh(); h.callbacks?.selectionChanged(); h.invalidateView()
            return
        }
        if (tap && m != M.PLUS && m != M.LINK && m != M.TAPE && h.config.kind != ToolKind.TAPE && toggleTape(d, px, py)) {
            if (m == M.MANIP) d.hold(page, emptySet())
            gesture.finish(); gesture.xf.reset(); n = 0; h.invalidateView()
            return
        }
        // A bubble of an answer sheet, unless something lies on it.
        if (tap && m == M.LASSO && Lasso.top(d.objects(page), px, py, 0f) == null && h.tickSheet(page, px, py)) {
            n = 0
            if (!h.selection.isEmpty) { h.selection.clear(); refresh(); h.callbacks?.selectionChanged() }
            return
        }
        when (m) {
            M.LASSO -> finishLasso(d, px, py)
            M.MANIP -> finishManip(d)
            M.SHAPE -> { dragShape(px, py); finishShape(d) }
            M.TAP -> if (!moved) tapAction(d, px, py)
            M.PLUS -> if (!moved) mindNode(d)?.let { h.callbacks?.requestMind(page, it.id, 0f, 0f) }
            M.LINK -> finishLink(d, px, py)
            M.TAPE -> { bx = px; by = py; finishTape(d) }
            M.NONE -> Unit
        }
        h.invalidateView()
    }

    override fun cancel() {
        if (quiet) { quiet = false; mode = M.NONE; gesture.finish(); gesture.xf.reset(); h.selection.clear(); refresh(); h.callbacks?.selectionChanged() }
        if (mode == M.MANIP) { h.doc?.hold(page, emptySet()); gesture.finish(); gesture.xf.reset() }
        mode = M.NONE; n = 0
        h.invalidateView()
    }

    override fun tap(sx: Float, sy: Float) { if (begin(sx, sy, false)) end(sx, sy) }

    /** Cursor mode, finger down: select the unlocked object under the finger and report whether a drag would move it. */
    override fun grab(sx: Float, sy: Float): Boolean {
        val d = h.doc ?: return false
        pt[0] = sx; pt[1] = sy
        h.offset(false)?.mapPoints(pt)
        val p = h.pageAt(pt[0], pt[1])
        if (p < 0) return false
        page = p
        val px = pageX(pt[0]); val py = pageY(p, pt[1])
        val sel = h.selection
        if (mindHandle(d, px, py) != M.NONE) return true
        stylusDown = false
        if (!sel.isEmpty && sel.page == p && grabProbe(d, sel, px, py)) return true
        val reach = PICK_DP * h.density / h.transform.scale
        val hit = Lasso.top(d.objects(p).filter { !it.locked }, px, py, reach) ?: return false
        val r = Lasso.withGroups(Lasso.Result(emptySet(), setOf(hit.id)), d.objects(p))
        sel.set(p, r.strokes, r.objects)
        refresh()
        // Lifting tape must not bring up handles and the action bar each time: the selection shows once the strip is dragged.
        val ok = grabProbe(d, sel, px, py)
        quiet = ok && hit is TapeObj
        if (!quiet) h.callbacks?.selectionChanged()
        return ok
    }

    /** Whether a drag starting here would grab the selection frame or one of its handles (nothing is held yet). */
    private fun grabProbe(d: InkDocument, sel: SelectionModel, px: Float, py: Float): Boolean {
        refresh()
        if (!gesture.has || !gesture.canTransform) return false
        val sc = h.transform.scale
        val mode = gesture.grab(px, py, HANDLE_DP * h.density / sc, KNOB_DP * h.density / sc, emptyList(), h.layout.width, h.layout.height(page))
        gesture.finish(); gesture.xf.reset()
        return mode != SelectionGesture.Mode.NONE
    }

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
        for (o in d.objects(page)) if (o.id !in sel.objects && !o.ofPage && others.size < MAX_SNAP) others += FloatArray(4).also { o.bounds(it) }
        val mode = gesture.grab(px, py, HANDLE_DP * h.density / sc, KNOB_DP * h.density / sc, others, h.layout.width, h.layout.height(page))
        if (mode == SelectionGesture.Mode.NONE) return false
        heldStrokes = sel.selectedStrokes(d); heldObjects = sel.selectedObjects(d)
        if (!quiet) d.hold(page, sel.strokes + sel.objects)
        return true
    }

    private fun pickUpTape() {
        quiet = false
        h.doc?.hold(page, h.selection.strokes + h.selection.objects)
        h.callbacks?.selectionChanged()
    }

    private fun toggleTape(d: InkDocument, px: Float, py: Float): Boolean {
        val o = TapeState.at(d.objects(page), px, py, PICK_DP * h.density / h.transform.scale) ?: return false
        h.tapes.toggle(o.id)
        return true
    }

    private fun tape(id: Long): TapeObj? =
        TapePlan.strip(ax, ay, bx, by, tapeRow, h.config.size, h.layout.width)?.let { TapeObj(id, it, h.config.argb) }

    /** A drag puts a strip down; a tap selects the one under it (or clears the selection). */
    private fun finishTape(d: InkDocument) {
        if (moved) { tape(d.newId())?.let { h.callbacks?.edit(SelectionActions.add(page, it)) }; return }
        val o = TapeState.at(d.objects(page), ax, ay, PICK_DP * h.density / h.transform.scale)
        if (o != null) selectOnly(o) else if (!h.selection.isEmpty) { h.selection.clear(); refresh(); h.callbacks?.selectionChanged() }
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
        if (hit is vn.noteri.feature.editor.objects.LinkObj) { cb.openLink(hit.docId); return }
        when (h.config.kind) {
            ToolKind.TEXT -> textTap(cb, hit, px, py, reach)
            ToolKind.IMAGE -> cb.requestImage(page, px, py)
            ToolKind.STICKY -> if (hit is TextBox && hit.isSticky) cb.requestText(page, hit.id, px, py) else cb.requestSticky(page, px, py)
            ToolKind.MIND -> if (hit is MindNode) selectOnly(hit) else { h.selection.clear(); h.callbacks?.selectionChanged(); cb.requestMind(page, 0L, px, py) }
            else -> if (hit is vn.noteri.feature.editor.objects.AudioMark) cb.playAudioMark(hit.audioId, hit.posMs)
        }
    }

    /** First tap leaves a ghost box; a tap on the ghost starts typing there, a tap elsewhere moves it (no accidental boxes). */
    private fun textTap(cb: SurfaceCallbacks, hit: PageObject?, px: Float, py: Float, reach: Float) {
        if (hit is TextBox || hit is MindNode) { ghostOn = false; cb.requestText(page, hit.id, px, py); return }
        val onGhost = ghostOn && ghostPage == page && px >= ghostX - reach && px <= ghostX + GHOST_W + reach && py >= ghostY - reach && py <= ghostY + GHOST_H + reach
        if (onGhost) { ghostOn = false; cb.requestText(page, 0L, ghostX, ghostY) }
        else { ghostOn = true; ghostPage = page; ghostX = px; ghostY = py }
    }

    fun clearGhost() { if (ghostOn) { ghostOn = false; h.invalidateView() } }

    private fun selectOnly(o: PageObject) {
        val r = Lasso.withGroups(Lasso.Result(emptySet(), setOf(o.id)), h.doc?.objects(page).orEmpty())
        h.selection.set(page, r.strokes, r.objects)
        refresh()
        h.callbacks?.selectionChanged()
    }

    // ---- mind map handles ----

    /** The single selected, unlocked node on this page, or null. */
    private fun mindNode(d: InkDocument): MindNode? {
        val sel = h.selection
        if (sel.page != page || sel.strokes.isNotEmpty() || sel.objects.size != 1) return null
        return (d.objects(page).firstOrNull { it.id == sel.objects.first() } as? MindNode)?.takeIf { !it.locked }
    }

    /** [M.PLUS] / [M.LINK] when ([px],[py]) lands on a handle of the selected node, else [M.NONE]. */
    private fun mindHandle(d: InkDocument, px: Float, py: Float): M {
        val n = mindNode(d) ?: return M.NONE
        val sc = h.transform.scale
        val reach = HANDLE_HIT_DP * h.density / sc
        MindMapOps.plusAt(n, PLUS_GAP_DP * h.density / sc, handlePt)
        if (hypot(px - handlePt[0], py - handlePt[1]) <= reach) return M.PLUS
        MindMapOps.linkAt(n, handlePt)
        if (hypot(px - handlePt[0], py - handlePt[1]) <= reach) return M.LINK
        return M.NONE
    }

    private fun finishLink(d: InkDocument, px: Float, py: Float) {
        val n = mindNode(d) ?: return
        if (!moved) return
        val target = d.objects(page).lastOrNull { it is MindNode && it.id != n.id && it.hit(px, py, 0f) } as? MindNode ?: return
        val linked = MindMapOps.link(d.objects(page).filterIsInstance<MindNode>(), n.id, target.id) ?: return
        h.callbacks?.edit(SelectionActions.replace(page, n, linked))
        refresh()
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
        if (mode == M.SHAPE) drawPreview(canvas, buildShape(-1L))
        if (mode == M.TAPE && moved) drawPreview(canvas, tape(-1L))
        if (ghostOn && h.config.kind == ToolKind.TEXT && ghostPage in 0 until d.pageCount) drawGhost(canvas, dp)
        val sel = h.selection
        if (sel.isEmpty || quiet || !gesture.has || sel.page !in 0 until d.pageCount) return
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
            ObjectRegistry.drawOver(canvas, heldObjects, h.objectContext, h.tapes.lifted)
            canvas.restore()
        }
        drawFrame(canvas, dp)
        drawMindHandles(canvas, d, dp)
    }

    private fun drawGhost(canvas: Canvas, dp: Float) {
        pageMatrix(ghostPage)
        canvas.save(); canvas.concat(base)
        line.strokeWidth = 1.5f * dp / h.transform.scale; line.pathEffect = DASH
        canvas.drawRoundRect(ghostX, ghostY, ghostX + GHOST_W, ghostY + GHOST_H, 6f, 6f, line)
        line.pathEffect = null
        textPaint.color = h.config.accentArgb; textPaint.alpha = GHOST_ALPHA; textPaint.textSize = GHOST_TEXT
        canvas.drawText(h.config.ghostText, ghostX + 8f, ghostY + GHOST_H / 2 + GHOST_TEXT * 0.35f, textPaint)
        canvas.restore()
    }

    /** "+" under and link handle on the right edge of the selected mind-map node; a rubber line while linking. */
    private fun drawMindHandles(canvas: Canvas, d: InkDocument, dp: Float) {
        val kind = h.config.kind
        if (kind != ToolKind.MIND && kind != ToolKind.CURSOR) return
        val sel = h.selection
        if (mode == M.MANIP || sel.page !in 0 until d.pageCount) return
        val saved = page; page = sel.page
        val node = mindNode(d); page = saved
        node ?: return
        pageMatrix(sel.page)
        val r = HANDLE_VISUAL_DP * 1.7f * dp
        MindMapOps.plusAt(node, PLUS_GAP_DP * dp / h.transform.scale, handlePt); base.mapPoints(handlePt)
        fillPaint.color = h.config.accentArgb
        canvas.drawCircle(handlePt[0], handlePt[1], r, fillPaint)
        line.color = 0xFFFFFFFF.toInt(); line.strokeWidth = 1.8f * dp
        canvas.drawLine(handlePt[0] - r / 2, handlePt[1], handlePt[0] + r / 2, handlePt[1], line)
        canvas.drawLine(handlePt[0], handlePt[1] - r / 2, handlePt[0], handlePt[1] + r / 2, line)
        line.color = h.config.accentArgb
        MindMapOps.linkAt(node, handlePt); base.mapPoints(handlePt)
        val lx = handlePt[0]; val ly = handlePt[1]
        fillPaint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(lx, ly, r * 0.8f, fillPaint)
        line.strokeWidth = 1.8f * dp
        canvas.drawCircle(lx, ly, r * 0.8f, line)
        if (mode == M.LINK) {
            handlePt[0] = linkX; handlePt[1] = linkY; base.mapPoints(handlePt)
            line.strokeWidth = 2f * dp; line.pathEffect = DASH
            canvas.drawLine(lx, ly, handlePt[0], handlePt[1], line); line.pathEffect = null
            val over = d.objects(sel.page).lastOrNull { it is MindNode && it.id != node.id && it.hit(linkX, linkY, 0f) } as? MindNode
            if (over != null) {
                val f = FloatArray(4); over.bounds(f)
                val rect = FloatArray(4); rect[0] = f[0]; rect[1] = f[1]; rect[2] = f[2]; rect[3] = f[3]
                base.mapPoints(rect)
                canvas.drawRoundRect(rect[0] - 4 * dp, rect[1] - 4 * dp, rect[2] + 4 * dp, rect[3] + 4 * dp, 10f * dp, 10f * dp, line)
            }
        }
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

    private fun drawPreview(canvas: Canvas, o: PageObject?) {
        o ?: return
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
        const val HANDLE_HIT_DP = 22f
        const val PLUS_GAP_DP = 26f
        const val GHOST_W = 150f
        const val GHOST_H = 32f
        const val GHOST_TEXT = 15f
        const val GHOST_ALPHA = 170
        const val PICK_DP = 10f
        val DASH = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }
}
