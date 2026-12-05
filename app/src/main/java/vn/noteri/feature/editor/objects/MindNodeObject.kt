package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.atan2

/** Line from a mind-map node to its parent. [argb] 0 follows the node colour. */
@Serializable
data class EdgeSpec(val style: ArrowStyle = ArrowStyle.CURVE, val head: HeadStyle = HeadStyle.NONE, val width: Float = 2.2f, val argb: Int = 0)

/**
 * One node of a mind map. [parentId] 0 = root. Edges are not stored: a node draws a curve to its parent
 * ([MindNodeType.drawUnder]). Layout is [MindMapLayout].
 */
@Serializable
@SerialName("mind")
data class MindNode(
    override val id: Long,
    val frame: Frame,
    val text: String,
    val argb: Int,
    val parentId: Long = 0L,
    override val locked: Boolean = false,
    override val meta: ObjMeta = ObjMeta(),
    /** Look of the line to the parent ("Đường thẳng / cong / gấp khúc", arrow head, width, colour). */
    val edge: EdgeSpec = EdgeSpec(),
) : PageObject() {
    override fun bounds(out: FloatArray) = frame.bounds(out)
    override fun hit(x: Float, y: Float, pad: Float) = frame.contains(x, y, pad)
    override fun transformed(t: SelTransform) = copy(frame = frame.transformed(t))
    override fun withId(id: Long) = copy(id = id)
    override fun withLocked(locked: Boolean) = copy(locked = locked)
    override fun withMeta(meta: ObjMeta) = copy(meta = meta)
    override val colorArgb get() = argb
    override fun withColor(argb: Int) = copy(argb = argb)

    val isRoot get() = parentId == 0L
    fun fontSize() = if (isRoot) ROOT_TEXT else TEXT

    /** Same node re-measured for its text (size follows the wrapped text). */
    fun fitted(): MindNode {
        val fs = fontSize()
        val textW = TextMetrics.contentWidth(text.ifEmpty { " " }, fs, isRoot, MAX_W - 2 * PAD_X)
        val w = (textW + 2 * PAD_X).coerceIn(MIN_W, MAX_W)
        val h = TextMetrics.height(text, fs, isRoot, w - 2 * PAD_X) + 2 * PAD_Y
        return copy(frame = Frame(frame.cx - w / 2, frame.cy - h / 2, w, h, frame.rot))
    }

    companion object {
        const val TEXT = 15f
        const val ROOT_TEXT = 18f
        const val MIN_W = 70f
        const val MAX_W = 190f
        const val PAD_X = 12f
        const val PAD_Y = 9f
        const val RADIUS = 12f

        fun create(id: Long, cx: Float, cy: Float, text: String, argb: Int, parentId: Long): MindNode =
            MindNode(id, Frame(cx - MIN_W / 2, cy - 18f, MIN_W, 36f), text, argb, parentId).fitted()
    }
}

object MindNodeType : ObjectType<MindNode> {
    override val id = "mind"
    private val fillLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val fill: Paint get() = fillLocal.get()
    private val edgeLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.2f; strokeCap = Paint.Cap.ROUND } }
    private val edge: Paint get() = edgeLocal.get()
    private val pathLocal = PerThread { Path() }
    private val path: Path get() = pathLocal.get()
    private val rectLocal = PerThread { RectF() }
    private val rect: RectF get() = rectLocal.get()

    override fun draw(canvas: Canvas, o: MindNode, ctx: ObjectContext) {
        val f = o.frame
        rect.set(f.x, f.y, f.x + f.w, f.y + f.h)
        fill.color = o.argb
        canvas.save()
        if (f.rot != 0f) canvas.rotate(Math.toDegrees(f.rot.toDouble()).toFloat(), f.cx, f.cy)
        canvas.drawRoundRect(rect, MindNode.RADIUS, MindNode.RADIUS, fill)
        if (o.text.isNotEmpty()) {
            val l = TextMetrics.layout(o.text, o.fontSize(), o.isRoot, f.w - 2 * MindNode.PAD_X, center = true)
            l.paint.color = onColor(o.argb)
            canvas.translate(f.x + MindNode.PAD_X, f.y + MindNode.PAD_Y)
            l.draw(canvas)
        }
        canvas.restore()
    }

    /** Curves from each node to its parent, under every node. */
    override fun drawUnder(canvas: Canvas, all: List<PageObject>) {
        for (i in all.indices) {
            val n = all[i] as? MindNode ?: continue
            if (n.isRoot) continue
            var p: MindNode? = null
            for (j in all.indices) { val c = all[j]; if (c is MindNode && c.id == n.parentId) { p = c; break } }
            p ?: continue
            val right = n.frame.cx >= p.frame.cx
            val sx = if (right) p.frame.x + p.frame.w else p.frame.x
            val ex = if (right) n.frame.x else n.frame.x + n.frame.w
            val sy = p.frame.cy; val ey = n.frame.cy
            val mx = (sx + ex) / 2
            val spec = n.edge
            val col = if (spec.argb != 0) spec.argb else n.argb
            edge.color = col; edge.strokeWidth = spec.width
            path.rewind(); path.moveTo(sx, sy)
            // Direction the line travels when it reaches the child (for the arrow head).
            val angle: Float
            when (spec.style) {
                ArrowStyle.STRAIGHT -> { path.lineTo(ex, ey); angle = atan2(ey - sy, ex - sx) }
                ArrowStyle.POLYLINE -> { path.lineTo(mx, sy); path.lineTo(mx, ey); path.lineTo(ex, ey); angle = if (right) 0f else Math.PI.toFloat() }
                ArrowStyle.CURVE -> { path.cubicTo(mx, sy, mx, ey, ex, ey); angle = if (right) 0f else Math.PI.toFloat() }
            }
            canvas.drawPath(path, edge)
            ArrowHeads.draw(canvas, ex, ey, angle, spec.head, spec.width, col)
        }
    }

    /** Black or white text, whichever contrasts more with [bg]. */
    fun onColor(bg: Int): Int {
        val r = (bg shr 16 and 0xFF) / 255f; val g = (bg shr 8 and 0xFF) / 255f; val b = (bg and 0xFF) / 255f
        val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
        return if (lum > 0.55f) 0xFF1E2433.toInt() else 0xFFFFFFFF.toInt()
    }
}
