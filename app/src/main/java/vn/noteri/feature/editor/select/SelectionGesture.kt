package vn.noteri.feature.editor.select

import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.ImageObj
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.SelTransform
import vn.noteri.feature.editor.objects.ShapeObj
import vn.noteri.feature.editor.objects.TextBox
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Selection box + handles math (page points). The box is the rotated frame of a single frame-object, otherwise the
 * axis-aligned union of everything selected. [grab] decides what a pen-down does (move, scale from a corner, rotate
 * from the knob above the top edge) and [drag] fills [xf] with the live transform. Allocation-free after setup.
 */
class SelectionGesture {
    enum class Mode { NONE, MOVE, SCALE, ROTATE }

    var mode = Mode.NONE; private set
    var has = false; private set
    var canTransform = true; private set
    /** Selection box: centre, size, rotation. */
    var cx = 0f; var cy = 0f; var w = 0f; var h = 0f; var rot = 0f; private set
    val xf = SelTransform()

    private val bb = FloatArray(4)
    private val corner = FloatArray(8)
    private var startX = 0f; private var startY = 0f
    private var pvx = 0f; private var pvy = 0f
    private var startDist = 1f
    private var startAngle = 0f
    private var baseL = 0f; private var baseT = 0f; private var baseR = 0f; private var baseB = 0f
    private var snapX = FloatArray(0); private var snapY = FloatArray(0)
    private var snapNx = 0; private var snapNy = 0

    var level = SnapLevel.MEDIUM

    fun clear() { has = false; mode = Mode.NONE; xf.reset() }

    /** Sets the box from the selected items. */
    fun setItems(strokes: List<InkStroke>, objects: List<PageObject>, allLocked: Boolean) {
        canTransform = !allLocked
        if (strokes.isEmpty() && objects.size == 1) {
            val f = frameOf(objects[0])
            if (f != null) { set(f.cx, f.cy, f.w + 2 * PAD, f.h + 2 * PAD, f.rot); return }
        }
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        for (s in strokes) { val q = s.bounds; l = minOf(l, q[0]); t = minOf(t, q[1]); r = maxOf(r, q[2]); b = maxOf(b, q[3]) }
        for (o in objects) { o.bounds(bb); l = minOf(l, bb[0]); t = minOf(t, bb[1]); r = maxOf(r, bb[2]); b = maxOf(b, bb[3]) }
        if (l > r) { has = false; return }
        set((l + r) / 2, (t + b) / 2, r - l + 2 * PAD, b - t + 2 * PAD, 0f)
    }

    private fun set(cx: Float, cy: Float, w: Float, h: Float, rot: Float) {
        this.cx = cx; this.cy = cy; this.w = maxOf(w, MIN_BOX); this.h = maxOf(h, MIN_BOX); this.rot = rot
        has = true; xf.reset(); mode = Mode.NONE
    }

    /** Rotated frame of single objects that have one; null for arrows. */
    private fun frameOf(o: PageObject): Frame? = when (o) {
        is TextBox -> o.frame
        is ImageObj -> o.frame
        is MindNode -> o.frame
        is vn.noteri.feature.editor.objects.AudioMark -> o.frame
        is vn.noteri.feature.editor.objects.LinkObj -> o.frame
        is ShapeObj -> o.frame.let { if (it.h < MIN_BOX) it.withSize(it.w, MIN_BOX) else it }
        else -> null
    }

    private fun frame() = Frame(cx - w / 2, cy - h / 2, w, h, rot)

    /** Corner [i] (0 TL, 1 TR, 2 BR, 3 BL) of the box in page points. */
    fun cornerX(i: Int): Float { frame().corners(corner); return corner[i * 2] }
    fun cornerY(i: Int): Float { frame().corners(corner); return corner[i * 2 + 1] }

    /** Rotation knob position. */
    fun knobX(offset: Float) = cx + (-(h / 2 + offset)) * -kotlin.math.sin(rot)
    fun knobY(offset: Float) = cy + (-(h / 2 + offset)) * kotlin.math.cos(rot)

    /**
     * Pen down at ([x],[y]) with [r] = handle radius in page points. [others] are bounds (4 floats) of objects not
     * in the selection, used for snapping while moving; [pageW]/[pageH] give the page edges.
     */
    fun grab(x: Float, y: Float, r: Float, knobOffset: Float, others: List<FloatArray>, pageW: Float, pageH: Float): Mode {
        mode = Mode.NONE
        if (!has || !canTransform) return mode
        xf.reset()
        startX = x; startY = y
        if (hypot(x - knobX(knobOffset), y - knobY(knobOffset)) <= r) {
            mode = Mode.ROTATE; startAngle = atan2(y - cy, x - cx); xf.reset(cx, cy); return mode
        }
        frame().corners(corner)
        for (i in 0 until 4) {
            if (hypot(x - corner[i * 2], y - corner[i * 2 + 1]) <= r) {
                val o = (i + 2) % 4
                pvx = corner[o * 2]; pvy = corner[o * 2 + 1]
                startDist = hypot(x - pvx, y - pvy).coerceAtLeast(1f)
                mode = Mode.SCALE; xf.reset(pvx, pvy); return mode
            }
        }
        if (frame().contains(x, y, r * 0.4f)) {
            mode = Mode.MOVE; xf.reset()
            val fr = frame(); val q = FloatArray(4); fr.bounds(q)
            baseL = q[0] + PAD; baseT = q[1] + PAD; baseR = q[2] - PAD; baseB = q[3] - PAD   // snap the content, not the padded box
            if (level != SnapLevel.OFF) {
                snapX = FloatArray(3 + 3 * others.size); snapY = FloatArray(3 + 3 * others.size)
                val n = Snapping.targets(pageW, pageH, others, snapX, snapY)
                snapNx = n[0]; snapNy = n[1]
            } else { snapNx = 0; snapNy = 0 }
        }
        return mode
    }

    fun drag(x: Float, y: Float) {
        when (mode) {
            Mode.MOVE -> {
                var dx = x - startX; var dy = y - startY
                if (level != SnapLevel.OFF) {
                    dx += Snapping.snapSpan(baseL + dx, baseR + dx, snapX, snapNx, level)
                    dy += Snapping.snapSpan(baseT + dy, baseB + dy, snapY, snapNy, level)
                }
                xf.set(0f, 0f, dx, dy, 1f, 0f)
            }
            Mode.SCALE -> {
                val s = (hypot(x - pvx, y - pvy) / startDist).coerceIn(MIN_SCALE, MAX_SCALE)
                xf.set(pvx, pvy, 0f, 0f, s, 0f)
            }
            Mode.ROTATE -> {
                var a = atan2(y - cy, x - cx) - startAngle
                a = Snapping.snapRotation(rot + a, level) - rot
                xf.set(cx, cy, 0f, 0f, 1f, a)
            }
            Mode.NONE -> Unit
        }
    }

    fun finish() { mode = Mode.NONE }

    companion object {
        const val PAD = 4f
        const val MIN_BOX = 12f
        const val MIN_SCALE = 0.1f
        const val MAX_SCALE = 20f
    }
}
