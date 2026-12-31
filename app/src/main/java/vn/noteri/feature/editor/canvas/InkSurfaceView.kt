package vn.noteri.feature.editor.canvas

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.view.MotionEvent
import vn.noteri.core.design.Motion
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
import vn.noteri.feature.editor.input.TiltAim
import vn.noteri.feature.editor.input.WritingFeel
import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.input.InputRouter
import vn.noteri.feature.editor.input.ZoomPan
import vn.noteri.feature.editor.objects.ImageStore
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.editor.objects.ObjectRegistry
import vn.noteri.feature.editor.objects.TapeState
import vn.noteri.feature.editor.select.ObjectInput
import vn.noteri.feature.editor.select.SelectionModel
import vn.noteri.feature.editor.tools.HoldToShape
import vn.noteri.feature.editor.tools.ToolKind
import vn.noteri.feature.pdf.Backdrop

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
    /** Shared with the ViewModel (action bar, edits); set before [bind]. */
    var selection = SelectionModel()
    var images: ImageStore? = null
    /** Which strips of tape are lifted; shared with the ⋯ menu. */
    var tapes = TapeState().also { it.onChange = ::invalidate }
        set(v) { field = v; v.onChange = ::invalidate }
    /** The text being typed on the page; shared with the view model. */
    var typing: vn.noteri.feature.editor.select.Typing
        get() = typingLayer.typing
        set(v) { typingLayer.typing = v }
    /** Everything below this y (px) is covered by the keyboard and the typing bar; 0 = nothing is. */
    var typingEdge: Float
        get() = typingLayer.edge
        set(v) { typingLayer.edge = v }
    /** Set from Compose on every recomposition: a no-op unless something changed (QA §I.6.6). */
    var config = SurfaceConfig()
        set(v) {
            if (field == v) return
            val old = field
            if (old.kind != v.kind) {
                if (v.kind != ToolKind.LASSO && v.kind != ToolKind.CURSOR && v.kind != ToolKind.MIND && v.kind != ToolKind.TAPE && !selection.isEmpty) { selection.clear(); callbacks?.selectionChanged() }
            }
            field = v
            if (old.ink != v.ink || old.argb != v.argb || old.size != v.size || old.smoothing != v.smoothing) brush = null
            router.palm.drawWithFinger = v.drawWithFinger; router.palm.palmRejection = v.palmRejection
            if (old.stylusOffset != v.stylusOffset || old.fingerOffset != v.fingerOffset) rebuildOffsets()
            invalidate()
        }

    private var doc: InkDocument? = null
    /** PDF documents only: draws the PDF page under the ink (owned by the ViewModel). */
    private var backdrop: Backdrop? = null
    private val objectCtx: ObjectContext get() = images?.main ?: ObjectContext.None
    private var paper = Paper()
    var layout = PageLayout(paper, 1); private set
    private var structure = -1
    private var shift = 0
    /** The page that was just put below the others, fading in since [newAt]. */
    private var newPage = -1; private var newAt = 0L
    private var panned = false
    private val density = resources.displayMetrics.density
    private val scope = MainScope()
    private val vector by lazy { PageRenderer() }
    private val cache: PageCache = if (RenderCache.TILED) TileLayers(scope, tileBudget(context), { invalidate() })
        else LegacyPageCache(PageLayers(scope, maxPagePixels(context)) { invalidate() })
    private val source = object : PageSource {
        override val paper get() = this@InkSurfaceView.paper
        override fun strokes(page: Int) = eraser.preview(page) ?: doc!!.renderStrokes(page)
        override fun objects(page: Int) = doc!!.renderObjects(page)
        override val mainContext get() = objectCtx
        override val workerContext get() = images?.worker ?: ObjectContext.None
    }
    private val sheets = SheetTaps(cache)
    private val frame = PageFrame().also { it.source = source }
    private var paperLight = true
    private val wet: InProgressStrokesView? =
        if (InkRuntime.available) InProgressStrokesView(context).also { addView(it, LayoutParams(-1, -1)) } else null
    private val zoomPan = ZoomPan(this, transform, this)
    private val hoverRing = HoverRing(context).also { addView(it, LayoutParams(-1, -1)) }
    private val inkInput = wet?.let { InkInput(this, it, this) }
    private var downStylus = false
    private val eraserHost = object : SurfaceEraser.Host {
        override fun pageAt(sx: Float, sy: Float) = this@InkSurfaceView.pageAt(sx, sy)
        override fun fitScale() = this@InkSurfaceView.fitScale()
        override fun invalidate() = this@InkSurfaceView.invalidate()
    }
    private val eraser = SurfaceEraser(eraserHost, transform, { doc }, { layout }, { callbacks }, { config.eraserRadius }, { config.eraserWhole },
        { cache }, { aimed(downStylus) }, { p, x, y -> doc?.objects(p)?.let { TapeState.at(it, x, y, 0f) }?.let { it.id !in tapes.lifted } == true })
    private val objectHost = object : ObjectInput.Host {
        override val doc get() = this@InkSurfaceView.doc
        override val layout get() = this@InkSurfaceView.layout
        override val transform get() = this@InkSurfaceView.transform
        override val selection get() = this@InkSurfaceView.selection
        override val config get() = this@InkSurfaceView.config
        override val callbacks get() = this@InkSurfaceView.callbacks
        override val density get() = this@InkSurfaceView.density
        override val renderer get() = vector
        override val objectContext get() = objectCtx
        override val tapes get() = this@InkSurfaceView.tapes
        override fun rowStep(page: Int): Float {
            val own = doc?.ownPaper(page)
            return if (own == null && backdrop != null) 0f else PageRenderer.rowStep(own ?: paper)
        }
        override fun tickSheet(page: Int, x: Float, y: Float) = tick(page, x, y, x, y, stylus = false, tap = true)
        override fun pageAt(sx: Float, sy: Float) = this@InkSurfaceView.pageAt(sx, sy)
        override fun offset(stylus: Boolean) = this@InkSurfaceView.aimed(stylus)
        override fun invalidateView() = invalidate()
    }
    private val objectInput = ObjectInput(objectHost, android.view.ViewConfiguration.get(context).scaledTouchSlop.toFloat())
    private val typingLayer = TypingLayer(this, objectHost, zoomPan) { cache }
    private val router = InputRouter(context, zoomPan, inkInput, eraser, this, objectInput) { config.gestures }

    private val stylusM = Matrix(); private val fingerM = Matrix()
    private var stylusOn = false; private var fingerOn = false
    private var brush: Brush? = null
    private var settled = true
    private var placed = false
    private var startPage = 0
    /** "Resume exactly": applied once, when the view is first laid out (set before [bind]). */
    var restore: ViewState? = null
    private var reportedPage = -1
    private val range = IntArray(2)
    private val bounds = FloatArray(4)
    private val pagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val debugPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val hideHover = Runnable { hoverRing.hide() }
    private val settleRunnable = Runnable {
        settled = true; invalidate()
        if (panned && !typingLayer.active) { panned = false; bounds(bounds); if (bounds[2] < bounds[3] && transform.ty <= bounds[2] + 1f) { callbacks?.reachedEnd(); followPages() } }
    }
    private var lastFrameNs = 0L; private var frameMs = 0f

    /** Lean-following matrix for what is not ink: eraser and object tools ([aim]), hover ring ([hoverAim]). */
    private val aim = TiltAim(); private val hoverAim = TiltAim()
    private var aimM: Matrix? = null
    /** A finger or pen touched the page (the tool popover closes); the touch itself goes on as usual. */
    var onTouched: (() -> Unit)? = null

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

    fun bind(document: InkDocument, paper: Paper, page: Int, backdrop: Backdrop? = null) {
        doc = document; this.paper = paper
        this.backdrop = backdrop?.also {
            it.onChange = { postInvalidateOnAnimation() }
            it.paperArgb = PaperColors.all[paper.colorIndex.coerceIn(0, PaperColors.all.lastIndex)].toArgb()
        }
        layout = PageLayout(paper, document.pageCount)
        document.worldHeights(layout.width)?.let { layout.setCount(document.pageCount, it) }
        structure = document.structureVersion; shift = document.shiftVersion; newPage = -1
        startPage = page.coerceIn(0, document.pageCount - 1)
        if (layout.infinite) for (p in 0 until document.pageCount) growForInk(p)
        paperLight = HighlightBlend.isLight(vector.paperLuminance(paper))
        cache.clear(); placed = false
        objectInput.refresh()
        requestLayout(); invalidate()
    }

    /** Doc changed outside a stroke (undo/redo, page added/removed). */
    fun refresh() {
        val d = doc ?: return
        if (d.structureVersion != structure) {
            structure = d.structureVersion
            layout.setCount(d.pageCount, d.worldHeights(layout.width))
            if (layout.infinite) for (p in 0 until d.pageCount) growForInk(p)
            // A page added below the others changes none of them: what is on screen stays, the new one fades in.
            if (d.shiftVersion == shift) { newPage = d.pageCount - 1; newAt = android.os.SystemClock.uptimeMillis() }
            else { shift = d.shiftVersion; cache.clear(); backdrop?.reset() }
        }
        objectInput.refresh()
        invalidate()
    }

    /** The document may have put a page below the last one while a stroke or a scroll ended. */
    private fun followPages() { if (doc?.structureVersion != structure) refresh() }

    /** Current camera for [ViewMemory]; null before the first layout. */
    fun viewState(): ViewState? =
        if (!placed || width == 0) null else ViewState(transform.scale / fitScale(), transform.toWorldX(0f), transform.toWorldY(0f))

    /** What lies in the middle of the screen: page, x, y (page points), kept inside the page. */
    fun viewCentre(): Triple<Int, Float, Float> {
        val p = layout.pageAt(transform.toWorldY(height / 2f)).coerceIn(0, (layout.count - 1).coerceAtLeast(0))
        val h = layout.height(p)
        return Triple(p, transform.toWorldX(width / 2f).coerceIn(CENTRE_INSET, layout.width - CENTRE_INSET), (transform.toWorldY(height / 2f) - layout.top(p)).coerceIn(CENTRE_INSET, maxOf(CENTRE_INSET, h - CENTRE_INSET)))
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
            val r = restore.also { restore = null }
            if (r != null) {
                // ViewState.zoom is a multiple of the fit-width scale, so the clamp is too (QA §II.15).
                transform.scale = fitScale() * r.zoom.coerceIn(ViewTransform.MIN_ZOOM, ViewTransform.MAX_ZOOM)
                transform.tx = -r.worldX * transform.scale; transform.ty = -r.worldY * transform.scale
                clampNow(); settle()
            } else scrollToPage(startPage)
        } else {
            if (oldw > 0 && oldw != w) refit(oldw, oldh, w, h)
            clampNow(); settle()
            typingLayer.resized()
        }
    }

    /** Rotation / window resize: keep the zoom relative to the fit width and the point at the centre (QA §I.5.4). */
    private fun refit(oldw: Int, oldh: Int, w: Int, h: Int) {
        val m = px(EditorTokens.pageMargin)
        val oldFit = ((oldw - 2 * m) / layout.width).coerceAtLeast(0.1f)
        val ratio = transform.scale / oldFit
        val cx = transform.toWorldX(oldw / 2f); val cy = transform.toWorldY(oldh / 2f)
        transform.scale = fitScale() * ratio
        transform.tx = w / 2f - cx * transform.scale; transform.ty = h / 2f - cy * transform.scale
    }

    /** Detached (editor closed or view recycled): stop every render job and timer; nothing stays cached. */
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        removeCallbacks(settleRunnable); removeCallbacks(hideHover)
        cache.release(); scope.cancel()
    }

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
                b.reducedMotion = config.reducedMotion || config.smooth; b.skeletonArgb = config.lineArgb; b.gesturing = !settled
                b.update(layout, first, last, transform.toWorldX(0f), transform.toWorldY(0f), transform.toWorldX(width.toFloat()),
                    transform.toWorldY(height.toFloat()), transform.scale, fitScale())
            }
            pagePaint.color = config.lineArgb; pagePaint.strokeWidth = 1f
            for (p in first..last) drawPage(canvas, d, p)
            if (newPage in first..last) fadeIn(canvas)
            // "Chế độ mượt": only the pages on screen stay cached.
            val keep = if (config.smooth) 0 else 1
            cache.trim(first - keep, last + keep)
        }
        reportPage()
        if (!typingLayer.draw(canvas)) objectInput.draw(canvas)
        if (config.debugOverlay) drawDebug(canvas, d)
    }

    /**
     * Paper → PDF/photo → objects → highlighter layer → pen ink → tape; all but the tape from the page cache ([TileLayers]: tiles rendered
     * off the main thread at the settled zoom bucket). On PDF/photo pages the highlighter is drawn here, between the
     * backdrop and the ink layer, so it blends with the page below; only the visible highlights, in a layer no
     * bigger than they are.
     */
    private fun drawPage(canvas: Canvas, d: InkDocument, p: Int) {
        val f = frame
        val w = layout.width; val h = layout.height(p)
        f.page = p; f.version = d.version(p); f.w = w; f.h = h
        f.l = transform.toScreenX(0f); f.t = transform.toScreenY(layout.top(p))
        f.r = transform.toScreenX(w); f.b = transform.toScreenY(layout.bottom(p))
        f.scale = transform.scale; f.fit = fitScale(); f.settled = settled
        f.visible.set(maxOf(transform.toWorldX(0f), 0f), maxOf(transform.toWorldY(0f) - layout.top(p), 0f),
            minOf(transform.toWorldX(width.toFloat()), w), minOf(transform.toWorldY(height.toFloat()) - layout.top(p), h))
        f.toScreen.setScale(transform.scale, transform.scale); f.toScreen.postTranslate(f.l, f.t)
        val bd = backdrop
        f.pdf = bd?.draw(canvas, p, f.l, f.t, f.r, f.b) == true
        f.light = if (f.pdf) HighlightBlend.isLight(bd!!.luminance(p)) else lightPaper(d, p)
        if (f.pdf) {
            canvas.save()
            canvas.clipRect(f.l, f.t, f.r, f.b)
            canvas.concat(f.toScreen)
            vector.drawHighlights(canvas, w, h, source.strokes(p), f.toScreen, f.light, f.visible)
            canvas.restore()
        }
        cache.draw(canvas, f)
        val objects = source.objects(p)
        if (objects.isNotEmpty()) {
            canvas.save()
            canvas.clipRect(f.l, f.t, f.r, f.b)
            canvas.concat(f.toScreen)
            if (sheets.draw(canvas, p)) postInvalidateOnAnimation()
            ObjectRegistry.drawOver(canvas, objects, objectCtx, tapes.lifted)
            canvas.restore()
        }
        canvas.drawRect(f.l, f.t, f.r, f.b, pagePaint)
    }

    private fun lightPaper(d: InkDocument, p: Int): Boolean = d.ownPaper(p)?.let { HighlightBlend.isLight(vector.paperLuminance(it)) } ?: paperLight

    private fun fadeIn(canvas: Canvas) {
        val t = if (config.reducedMotion) 1f else (android.os.SystemClock.uptimeMillis() - newAt) / Motion.LONG_MS.toFloat()
        if (t >= 1f || newPage >= layout.count) { newPage = -1; return }
        val rest = Motion.exit.transform(1f - t.coerceIn(0f, 1f))
        debugPaint.color = config.deskArgb; debugPaint.alpha = (255 * rest).toInt()
        canvas.drawRect(transform.toScreenX(0f) - 1f, transform.toScreenY(layout.top(newPage)) - 1f, transform.toScreenX(layout.width) + 1f, transform.toScreenY(layout.bottom(newPage)) + 1f, debugPaint)
        postInvalidateOnAnimation()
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
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            downStylus = InputRouter.isStylus(event, 0)
            aimM = aim.begin(offset(downStylus), tilt(downStylus), event, 0)
            onTouched?.invoke()
        } else aimM = aim.next(event, 0)
        if (typingLayer.onTouch(event)) return true
        eraser.cancelNext = event.actionMasked == MotionEvent.ACTION_CANCEL
        router.onTouch(event)
        return true
    }

    override fun onHoverEvent(event: MotionEvent): Boolean {
        if (!InputRouter.isStylus(event, 0)) return super.onHoverEvent(event)
        router.onHover(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                hoverPt[0] = event.x; hoverPt[1] = event.y
                val m = if (event.actionMasked == MotionEvent.ACTION_HOVER_ENTER) hoverAim.begin(offset(true), tilt(true), event, 0) else hoverAim.next(event, 0)
                m?.mapPoints(hoverPt)
                removeCallbacks(hideHover)
                hoverRing.show(hoverPt[0], hoverPt[1], px(EditorTokens.hoverRing), px(EditorTokens.hoverStroke), config.accentArgb)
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
    override fun gesture(action: vn.noteri.feature.editor.input.GestureAction) {
        if (callbacks?.gesture(action) == true) performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
    }
    override fun stylusSeen() { callbacks?.stylusSeen() }
    override fun tapTape(sx: Float, sy: Float, stylus: Boolean): Boolean {
        val d = doc ?: return false
        hoverPt[0] = sx; hoverPt[1] = sy
        aimed(stylus)?.mapPoints(hoverPt)
        val p = pageAt(hoverPt[0], hoverPt[1])
        if (p !in 0 until d.pageCount) return false
        // A pen dot right beside a strip is writing; a finger is blunter.
        val pad = if (stylus) 0f else px(EditorTokens.tapeReach) / transform.scale
        // A finger opens a link while any writing tool is active; the pen only writes there.
        if (!stylus) d.objects(p).lastOrNull { it is vn.noteri.feature.editor.objects.LinkObj && it.hit(transform.toWorldX(hoverPt[0]), transform.toWorldY(hoverPt[1]) - layout.top(p), 0f) }
            ?.let { callbacks?.openLink((it as vn.noteri.feature.editor.objects.LinkObj).docId); return true }
        val o = TapeState.at(d.objects(p), transform.toWorldX(hoverPt[0]), transform.toWorldY(hoverPt[1]) - layout.top(p), pad) ?: return false
        tapes.toggle(o.id)
        return true
    }
    override fun tapSheet(l: Float, t: Float, r: Float, b: Float, stylus: Boolean, tap: Boolean): Boolean {
        hoverPt[0] = (l + r) / 2; hoverPt[1] = (t + b) / 2
        aimed(stylus)?.mapPoints(hoverPt)
        val p = pageAt(hoverPt[0], hoverPt[1])
        if (p < 0) return false
        val x = transform.toWorldX(hoverPt[0]); val y = transform.toWorldY(hoverPt[1]) - layout.top(p)
        val w = (r - l) / 2 / transform.scale; val h = (b - t) / 2 / transform.scale
        return tick(p, x - w, y - h, x + w, y + h, stylus, tap)
    }

    /** Fills the bubble a touch spanning ([l],[t])–([r],[b]) (page points) means. False = the touch is not for the answer sheet. */
    private fun tick(p: Int, l: Float, t: Float, r: Float, b: Float, stylus: Boolean, tap: Boolean): Boolean {
        val d = doc ?: return false
        if (p !in 0 until d.pageCount || backdrop != null && d.ownPaper(p) == null) return false
        // What lies under a closed strip of tape cannot be ticked: the tap is for the tape.
        if (TapeState.at(d.objects(p), (l + r) / 2, (t + b) / 2, 0f)?.let { it.id !in tapes.lifted } == true) return false
        val on = SheetTaps.paperOf(d, p, paper)
        val bubble = sheets.find(on, l, t, r, b, stylus, tap) ?: return false
        val scribble = !(tap && !stylus) && maxOf(r - l, b - t) > bubble.r * SheetTaps.MM
        if (sheets.choose(d, p, on, bubble, keep = scribble, pop = !config.reducedMotion) { callbacks?.edit(it) })
            performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        invalidate()
        return true
    }

    override fun drawing(active: Boolean) {
        if (active) { hoverRing.hide(); removeCallbacks(hideHover) }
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

    override fun tilt(stylus: Boolean) = (if (stylus) config.stylusOffset else config.fingerOffset).activeTilt

    /** [offset] of the touch in progress, moved with the pen's lean. */
    private fun aimed(stylus: Boolean): Matrix? = if (stylus == downStylus) aimM else offset(stylus)

    override fun brush(): Brush = brush ?: Brushes.create(config.ink, config.argb, config.size,
        Brushes.epsilon(config.smoothing)).also { brush = it }

    override fun tool(): InkTool = config.ink

    override fun onFinished(page: Int, tool: InkTool, argb: Int, size: Float, stroke: Stroke) {
        val d = doc ?: return
        if (page >= d.pageCount) return
        val raw = Brushes.fromInk(d.newId(), tool, argb, size, stroke)
        val s = if (config.holdToShape && tool != InkTool.HIGHLIGHTER) HoldToShape.apply(raw) else raw
        val before = d.version(page)
        if (s === raw) vector.painter.seed(s, stroke)
        callbacks?.commit(page, s)
        val light = if (backdrop != null && d.ownPaper(page) == null) HighlightBlend.isLight(backdrop!!.luminance(page)) else lightPaper(d, page)
        // Objects sit under the ink, so a new stroke is drawn on top whether or not the page has any (QA §I.6.2).
        cache.append(page, before, d.version(page), s, layout.width, layout.height(page), light)
        if (WritingFeel.ENABLED && s === raw) postDelayed(RefineLater(page, s), WritingFeel.REFINE_DELAY_MS)
        if (layout.infinite && growForInk(page)) cache.clear()
        followPages()
        invalidate()
    }

    /** Swaps a just-finished stroke for its micro-refined twin once the hand is idle (never mid-stroke or mid-pan). */
    private inner class RefineLater(private val page: Int, private val stroke: InkStroke) : Runnable {
        override fun run() {
            val d = doc ?: return
            if (inkInput?.drawing == true || !settled) { postDelayed(this, WritingFeel.REFINE_DELAY_MS); return }
            if (page >= d.pageCount) return
            val i = d.strokes(page).indexOfFirst { it === stroke }
            if (i < 0) return
            val refined = StrokeRefine.refine(stroke)
            if (refined === stroke) return
            d.edit(page) { strokes, _ -> strokes[i] = refined }
            invalidate()
        }
    }

    // ZoomPan.Host
    override fun bounds(out: FloatArray) {
        val extra = px(EditorTokens.pageBottom) / transform.scale
        transform.bounds(layout.width, layout.totalHeight + extra, width.toFloat(), height.toFloat(),
            px(EditorTokens.pageMargin), px(EditorTokens.pageTop), out)
        out[2] -= typingLayer.extraRoom
    }

    override fun lockCenter() = config.lockCenter

    /** Nearest page top to rest on, only while zoomed out (near fit-width) in a PDF. */
    override fun magnetTy(ty: Float): Float? {
        if (!config.magnet || layout.count < 2 || transform.scale > fitScale() * MAGNET_MAX_ZOOM) return null
        val s = transform.scale
        var best = ty; var bestD = Float.MAX_VALUE
        for (i in 0 until layout.count) {
            val target = px(EditorTokens.pageTop) - layout.top(i) * s
            val d = kotlin.math.abs(target - ty)
            if (d < bestD) { bestD = d; best = target }
        }
        return best
    }

    /** "Vừa khung": the whole current page fits the screen, centred. */
    fun fitPage() {
        if (!placed || layout.count == 0 || width == 0) return
        val page = layout.pageAt(transform.toWorldY(height / 2f))
        val m = px(EditorTokens.pageMargin)
        val s = minOf((width - 2 * m) / layout.width, (height - 2 * m) / layout.height(page)).coerceAtLeast(0.1f)
        val tx = (width - layout.width * s) / 2
        val ty = (height - layout.height(page) * s) / 2 - layout.top(page) * s
        zoomPan.animateToCamera(s, tx, ty)
    }

    override fun fitScale() = ((width - 2 * px(EditorTokens.pageMargin)) / layout.width).coerceAtLeast(0.1f)
    override fun reducedMotion() = config.reducedMotion
    override fun onTransform() { typingLayer.place(); settled = false; panned = true; removeCallbacks(settleRunnable); invalidate() }
    override fun onSettled() { removeCallbacks(settleRunnable); postDelayed(settleRunnable, SETTLE_MS) }

    private fun settle() = onSettled()
    private fun clampNow() { bounds(bounds); transform.clampTo(bounds) }

    private fun growForInk(page: Int): Boolean {
        val d = doc ?: return false
        if (d.ownPaper(page) != null) return false
        var bottom = 0f
        for (s in d.strokes(page)) bottom = maxOf(bottom, s.bounds[3])
        val screen = if (height > 0) height / transform.scale.coerceAtLeast(0.1f) else layout.width
        return layout.growTo(page, layout.top(page) + bottom, screen)
    }

    companion object {
        const val SETTLE_MS = 200L
        /** Something added at the middle of the screen stays at least this far (points) inside the page. */
        const val CENTRE_INSET = 60f
        /** The PDF magnet works up to this multiple of the fit-width zoom. */
        const val MAGNET_MAX_ZOOM = 1.15f
        const val HOVER_HIDE_MS = 600L
        fun tileBudget(context: Context): Long =
            TileLayers.budgetBytes((context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).memoryClass)

        fun maxPagePixels(context: Context): Int {
            val mb = (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).memoryClass
            // 1/6 of the heap for page bitmaps, ~3 pages alive, 4 bytes per pixel.
            return (mb * 1024 * 1024 / 6 / 3 / 4).coerceIn(1_000_000, 12_000_000)
        }
    }
}
