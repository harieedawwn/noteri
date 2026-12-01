package vn.noteri.feature.editor.canvas

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.ink.authoring.InProgressStrokesView
import androidx.ink.brush.Brush
import androidx.ink.strokes.Stroke
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import androidx.compose.ui.graphics.toArgb
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.PaperColors
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.input.InkInput
import vn.noteri.feature.editor.input.InputRouter
import vn.noteri.feature.editor.input.ZoomPan
import vn.noteri.feature.editor.tools.HoldToShape
import vn.noteri.feature.editor.tools.ToolKind
import vn.noteri.feature.pdf.PdfBackdrop

/**
 * The notebook canvas: a vertical column of pages under a pan/zoom camera, committed ink from cached page
 * bitmaps ([PageLayers]) and wet ink from Ink's front buffer on top. A plain View (not Compose) because Ink
 * authoring needs raw MotionEvents and the draw loop must not allocate.
 */
@SuppressLint("ViewConstructor")
class InkSurfaceView(context: Context) : FrameLayout(context), ZoomPan.Host, InkInput.Host,
    InputRouter.Host {

    val transform = ViewTransform()
    var callbacks: SurfaceCallbacks? = null
    var config = SurfaceConfig()
        set(v) {
            field = v; brush = null
            router.palm.drawWithFinger = v.drawWithFinger; router.palm.palmRejection = v.palmRejection
            rebuildOffsets()
            invalidate()
        }

    private var doc: InkDocument? = null
    /** PDF documents only: draws the PDF page under the ink (owned by the ViewModel). */
    private var backdrop: PdfBackdrop? = null
    private var paper = Paper()
    var layout = PageLayout(paper, 1); private set
    private var structure = -1
    private val density = resources.displayMetrics.density
    private val scope = MainScope()
    private val layers = PageLayers(scope, maxPagePixels(context)) { invalidate() }
    private val vector by lazy { PageRenderer() }
    private val wet: InProgressStrokesView? =
        if (InkRuntime.available) InProgressStrokesView(context).also { addView(it, LayoutParams(-1, -1)) } else null
    private val zoomPan = ZoomPan(this, transform, this)
    private val inkInput = wet?.let { InkInput(this, it, this) }
    private val eraser = SurfaceEraser(this, transform, { doc }, { layout }, { callbacks }, { config.eraserRadius })
    private val router = InputRouter(context, zoomPan, inkInput, eraser, this)

    private val stylusM = Matrix(); private val fingerM = Matrix()
    private var stylusOn = false; private var fingerOn = false
    private var brush: Brush? = null
    private var settled = true
    private var placed = false
    private var startPage = 0
    private var reportedPage = -1
    private val range = IntArray(2)
    private val bounds = FloatArray(4)
    private val drawM = Matrix()
    private val pagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val debugPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var hoverX = 0f; private var hoverY = 0f; private var hoverOn = false
    private val hideHover = Runnable { hoverOn = false; invalidate() }
    private val settleRunnable = Runnable { settled = true; invalidate() }
    private var lastFrameNs = 0L; private var frameMs = 0f

    private val loc = IntArray(2)
    private val hoverPt = FloatArray(2)

    init { setWillNotDraw(false) }

    /** Offsets are calibrated in window px; conjugate them into this view's local coordinates. */
    private fun rebuildOffsets() {
        getLocationInWindow(loc)
        val ox = loc[0].toFloat(); val oy = loc[1].toFloat()
        stylusOn = InkInput.matrixOf(config.stylusOffset, stylusM)?.let { localise(it, ox, oy) } != null
        fingerOn = InkInput.matrixOf(config.fingerOffset, fingerM)?.let { localise(it, ox, oy) } != null
    }

    private fun localise(m: Matrix, ox: Float, oy: Float) = m.apply { preTranslate(ox, oy); postTranslate(-ox, -oy) }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (changed) rebuildOffsets()
    }

    private fun px(dp: androidx.compose.ui.unit.Dp) = dp.value * density

    fun bind(document: InkDocument, paper: Paper, page: Int, backdrop: PdfBackdrop? = null) {
        doc = document; this.paper = paper
        this.backdrop = backdrop?.also {
            it.onChange = { postInvalidateOnAnimation() }
            it.paperArgb = PaperColors.all[paper.colorIndex.coerceIn(0, PaperColors.all.lastIndex)].toArgb()
        }
        layout = PageLayout(paper, document.pageCount)
        document.worldHeights(layout.width)?.let { layout.setCount(document.pageCount, it) }
        structure = document.structureVersion
        startPage = page.coerceIn(0, document.pageCount - 1)
        if (layout.infinite) growForInk(0)
        layers.clear(); placed = false
        requestLayout(); invalidate()
    }

    /** Doc changed outside a stroke (undo/redo, page added/removed). */
    fun refresh() {
        val d = doc ?: return
        if (d.structureVersion != structure) {
            structure = d.structureVersion
            layout.setCount(d.pageCount, d.worldHeights(layout.width))
            layers.clear(); backdrop?.reset()
        }
        invalidate()
    }

    fun scrollToPage(page: Int, animate: Boolean = false) {
        if (!placed || page !in 0 until layout.count) { startPage = page; return }
        val visibleTop = transform.toWorldY(0f); val visibleBottom = transform.toWorldY(height.toFloat())
        if (!animate || layout.top(page) < visibleTop || layout.bottom(page) > visibleBottom) {
            transform.ty = px(EditorTokens.pageTop) - layout.top(page) * transform.scale
            clampNow(); settle()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w == 0) return
        if (!placed) {
            transform.scale = fitScale(); transform.tx = px(EditorTokens.pageMargin)
            placed = true
            scrollToPage(startPage)
        } else { clampNow(); settle() }
    }

    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); scope.cancel() }

    // ---- drawing ----

    override fun onDraw(canvas: Canvas) {
        val d = doc ?: return
        val now = System.nanoTime()
        if (lastFrameNs != 0L) frameMs = frameMs * 0.9f + (now - lastFrameNs) / 1e6f * 0.1f
        lastFrameNs = now
        canvas.clipRect(0, 0, width, height)
        canvas.drawColor(config.deskArgb)
        layout.visibleRange(transform.toWorldY(0f), transform.toWorldY(height.toFloat()), range)
        val first = range[0]; val last = range[1]
        if (first >= 0) {
            backdrop?.let { b ->
                b.reducedMotion = config.reducedMotion; b.skeletonArgb = config.lineArgb
                b.update(layout, first, last, transform.toWorldX(0f), transform.toWorldY(0f), transform.toWorldX(width.toFloat()),
                    transform.toWorldY(height.toFloat()), transform.scale, fitScale())
            }
            pagePaint.color = config.lineArgb; pagePaint.strokeWidth = 1f
            for (p in first..last) drawPage(canvas, d, p)
            layers.trim(first - 1, last + 1)
        }
        reportPage()
        if (hoverOn) {
            ringPaint.color = config.accentArgb; ringPaint.strokeWidth = px(EditorTokens.hoverStroke)
            canvas.drawCircle(hoverX, hoverY, px(EditorTokens.hoverRing), ringPaint)
        }
        if (config.debugOverlay) drawDebug(canvas, d)
    }

    private fun drawPage(canvas: Canvas, d: InkDocument, p: Int) {
        val w = layout.width; val h = layout.height(p)
        val l = transform.toScreenX(0f); val t = transform.toScreenY(layout.top(p))
        val r = transform.toScreenX(w); val b = transform.toScreenY(layout.bottom(p))
        val version = d.version(p)
        val pdf = backdrop?.draw(canvas, p, l, t, r, b) == true
        if (settled || !layers.hasCurrent(p, version)) {
            layers.request(p, version, layers.scaleFor(transform.scale, w, h), paper, w, h, withPaper = !pdf) { d.strokes(p) }
        }
        val current = layers.hasCurrent(p, version)
        val strokes = d.strokes(p)
        if (current) layers.draw(canvas, p, l, t, r, b)
        else if (strokes.size > VECTOR_LIMIT && layers.draw(canvas, p, l, t, r, b)) Unit
        else {
            canvas.save()
            canvas.clipRect(l, t, r, b)
            drawM.setScale(transform.scale, transform.scale); drawM.postTranslate(l, t)
            canvas.concat(drawM)
            vector.draw(canvas, paper, w, h, strokes, drawM, withPaper = !pdf)
            canvas.restore()
        }
        canvas.drawRect(l, t, r, b, pagePaint)
    }

    private fun drawDebug(canvas: Canvas, d: InkDocument) {
        debugPaint.color = config.accentArgb; debugPaint.textSize = px(EditorTokens.debugText)
        canvas.drawText("%.1f ms · %d".format(frameMs, d.strokeCount()), px(EditorTokens.pageMargin),
            px(EditorTokens.pageMargin) + debugPaint.textSize, debugPaint)
    }

    private fun reportPage() {
        val p = layout.pageAt(transform.toWorldY(height / 2f))
        if (p != reportedPage) { reportedPage = p; callbacks?.visiblePage(p) }
    }

    // ---- input ----

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (doc == null) return false
        router.onTouch(event)
        return true
    }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        if (!InputRouter.isStylus(event, 0)) return super.onHoverEvent(event)
        router.onHover(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                hoverPt[0] = event.x; hoverPt[1] = event.y
                if (stylusOn) stylusM.mapPoints(hoverPt)
                hoverX = hoverPt[0]; hoverY = hoverPt[1]
                hoverOn = true; removeCallbacks(hideHover); invalidate()
            }
            MotionEvent.ACTION_HOVER_EXIT -> { removeCallbacks(hideHover); postDelayed(hideHover, HOVER_HIDE_MS) }
        }
        return true
    }

    override fun computeScroll() = zoomPan.computeScroll()

    // InputRouter.Host
    override fun kind() = config.kind
    override fun undo() { callbacks?.undo() }
    override fun redo() { callbacks?.redo() }
    override fun stylusSeen() { callbacks?.stylusSeen() }
    override fun drawing(active: Boolean) {
        if (active) { hoverOn = false; removeCallbacks(hideHover) }
        callbacks?.drawing(active)
    }

    // InkInput.Host
    override fun pageAt(sx: Float, sy: Float): Int {
        val wx = transform.toWorldX(sx); val wy = transform.toWorldY(sy)
        if (wx < 0 || wx > layout.width) return -1
        val p = layout.pageAt(wy)
        return if (wy >= layout.top(p) && wy <= layout.bottom(p)) p else -1
    }

    override fun screenToPage(page: Int, out: Matrix) {
        out.setTranslate(-transform.tx, -transform.ty)
        out.postScale(1f / transform.scale, 1f / transform.scale)
        out.postTranslate(0f, -layout.top(page))
    }

    override fun offset(stylus: Boolean): Matrix? = if (stylus) stylusM.takeIf { stylusOn } else fingerM.takeIf { fingerOn }

    override fun brush(): Brush = brush ?: Brushes.create(config.ink, config.argb, config.size,
        Brushes.epsilon(config.smoothing)).also { brush = it }

    override fun tool(): InkTool = config.ink

    override fun onFinished(page: Int, tool: InkTool, argb: Int, size: Float, stroke: Stroke) {
        val d = doc ?: return
        if (page >= d.pageCount) return
        val raw = Brushes.fromInk(d.newId(), tool, argb, size, stroke)
        val s = HoldToShape.apply(raw)
        val before = d.version(page)
        if (s === raw) vector.painter.seed(s, stroke)
        callbacks?.commit(page, s)
        layers.append(page, before, d.version(page), s, layout.width, layout.height(page))
        if (layout.infinite && growForInk(page)) layers.clear()
        invalidate()
    }

    // ZoomPan.Host
    override fun bounds(out: FloatArray) {
        val extra = px(EditorTokens.pageBottom) / transform.scale
        transform.bounds(layout.width, layout.totalHeight + extra, width.toFloat(), height.toFloat(),
            px(EditorTokens.pageMargin), px(EditorTokens.pageTop), out)
    }

    override fun fitScale() = ((width - 2 * px(EditorTokens.pageMargin)) / layout.width).coerceAtLeast(0.1f)
    override fun reducedMotion() = config.reducedMotion
    override fun onTransform() { settled = false; removeCallbacks(settleRunnable); invalidate() }
    override fun onSettled() { removeCallbacks(settleRunnable); postDelayed(settleRunnable, SETTLE_MS) }

    private fun settle() = onSettled()
    private fun clampNow() { bounds(bounds); transform.clampTo(bounds) }

    private fun growForInk(page: Int): Boolean {
        val d = doc ?: return false
        var bottom = 0f
        for (s in d.strokes(page)) bottom = maxOf(bottom, s.bounds[3])
        val screen = if (height > 0) height / transform.scale.coerceAtLeast(0.1f) else layout.width
        return layout.growTo(page, layout.top(page) + bottom, screen)
    }

    companion object {
        const val SETTLE_MS = 150L
        const val HOVER_HIDE_MS = 600L
        /** Above this many strokes a stale bitmap is shown until the fresh one arrives, instead of vectors. */
        const val VECTOR_LIMIT = 800

        fun maxPagePixels(context: Context): Int {
            val mb = (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).memoryClass
            // 1/6 of the heap for page bitmaps, ~3 pages alive, 4 bytes per pixel.
            return (mb * 1024 * 1024 / 6 / 3 / 4).coerceIn(1_000_000, 12_000_000)
        }
    }
}
