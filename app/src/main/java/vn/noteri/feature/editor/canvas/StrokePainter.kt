package vn.noteri.feature.editor.canvas

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.ink.brush.Brush
import androidx.ink.brush.InputToolType
import androidx.ink.brush.SelfOverlap
import androidx.ink.brush.StockBrushes
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool

/** Draws committed strokes in world (page point) coordinates onto a canvas whose matrix maps world → pixels. */
interface StrokePainter {
    /** [toScreen] = the canvas's current world → pixel matrix (Ink picks anti-aliasing / LOD from it). */
    fun draw(canvas: Canvas, stroke: InkStroke, toScreen: Matrix)
    val tessellations: Long
    /** Reuses the mesh Ink already built for a just-finished wet stroke. */
    fun seed(stroke: InkStroke, ink: Stroke) {}
}

/** Whether the Ink native core loads here (false in JVM unit tests, where [PathStrokePainter] stands in). */
object InkRuntime {
    val available: Boolean by lazy {
        try { StockBrushes.marker(); true } catch (_: Throwable) { false }
    }

    /** Meshes shared by every painter (editor layers, thumbnails): a stroke is tessellated once per process. */
    val inkMeshes by lazy { StrokeMeshCache { Brushes.toInk(it) } }
    val pathMeshes by lazy { StrokeMeshCache { PathStrokePainter.buildPath(it) } }

    fun painter(): StrokePainter = if (available) InkStrokePainter(inkMeshes) else PathStrokePainter(pathMeshes)
}

/** Ink brush for a tool. Highlighter colour is applied at 55% and drawn in its own multiply layer. */
object Brushes {
    /** 1pt in cm; lets Ink pressure behaviours work in physical units whatever the zoom. */
    const val PT_TO_CM = 2.54f / 72f
    const val HIGHLIGHTER_ALPHA = 0.55f

    fun epsilon(smoothing: Float) = 0.05f + smoothing.coerceIn(0f, 1f) * 0.45f

    fun create(tool: InkTool, argb: Int, size: Float, epsilon: Float = epsilon(0f)): Brush {
        val family = when (tool) {
            InkTool.PEN -> if (vn.noteri.feature.editor.input.WritingFeel.ENABLED) InkPenBrush.family else StockBrushes.pressurePen()
            InkTool.MARKER -> StockBrushes.marker()
            InkTool.HIGHLIGHTER -> StockBrushes.highlighter(SelfOverlap.DISCARD)
        }
        val color = if (tool == InkTool.HIGHLIGHTER) withAlpha(argb, HIGHLIGHTER_ALPHA) else argb
        return Brush.createWithColorIntArgb(family, color, size, epsilon)
    }

    fun withAlpha(argb: Int, a: Float) = (argb and 0x00FFFFFF) or ((255 * a).toInt() shl 24)

    /** Our stored stroke → an Ink Stroke (tessellates). */
    fun toInk(s: InkStroke, epsilon: Float = epsilon(0f)): Stroke {
        val batch = MutableStrokeInputBatch()
        val type = if (s.stylus) InputToolType.STYLUS else InputToolType.TOUCH
        var lastT = 0L
        for (i in 0 until s.count) {
            val o = i * InkStroke.STRIDE
            val t = maxOf(lastT, s.points[o + 2].toLong()); lastT = t
            batch.add(type, s.points[o], s.points[o + 1], t, PT_TO_CM, s.points[o + 3], s.points[o + 4], s.points[o + 5])
        }
        return Stroke(create(s.tool, s.argb, s.size, epsilon), batch)
    }

    /** A finished Ink stroke → our stored form. */
    fun fromInk(id: Long, tool: InkTool, argb: Int, size: Float, stroke: Stroke): InkStroke {
        val inputs = stroke.inputs
        val n = inputs.size
        val pts = FloatArray(n * InkStroke.STRIDE)
        val tmp = StrokeInput()
        var stylus = false
        for (i in 0 until n) {
            inputs.populate(i, tmp)
            val o = i * InkStroke.STRIDE
            pts[o] = tmp.x; pts[o + 1] = tmp.y; pts[o + 2] = tmp.elapsedTimeMillis.toFloat()
            pts[o + 3] = tmp.pressure; pts[o + 4] = tmp.tiltRadians; pts[o + 5] = tmp.orientationRadians
            stylus = tmp.toolType == InputToolType.STYLUS
        }
        return InkStroke(id, tool, argb, size, pts, stylus)
    }
}

class InkStrokePainter(private val cache: StrokeMeshCache<Stroke>) : StrokePainter {
    private val renderer = CanvasStrokeRenderer.create()
    override val tessellations get() = cache.builds
    override fun seed(stroke: InkStroke, ink: Stroke) = cache.put(stroke, ink)
    override fun draw(canvas: Canvas, stroke: InkStroke, toScreen: Matrix) =
        renderer.draw(canvas, cache.get(stroke), toScreen)
}

/** Vector fallback (JVM tests, devices where the native core fails): smoothed path, width from mean pressure. */
class PathStrokePainter(
    private val cache: StrokeMeshCache<Pair<Path, Float>> = StrokeMeshCache { buildPath(it) },
) : StrokePainter {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    override val tessellations get() = cache.builds

    override fun draw(canvas: Canvas, stroke: InkStroke, toScreen: Matrix) {
        val (path, width) = cache.get(stroke)
        paint.color = if (stroke.tool == InkTool.HIGHLIGHTER) Brushes.withAlpha(stroke.argb, Brushes.HIGHLIGHTER_ALPHA) else stroke.argb
        paint.strokeWidth = width
        paint.strokeCap = if (stroke.tool == InkTool.HIGHLIGHTER) Paint.Cap.SQUARE else Paint.Cap.ROUND
        canvas.drawPath(path, paint)
    }

    companion object {
        fun buildPath(s: InkStroke): Pair<Path, Float> {
            val p = Path()
            if (s.count == 0) return p to s.size
            p.moveTo(s.x(0), s.y(0))
            if (s.count == 1) p.lineTo(s.x(0) + 0.01f, s.y(0))
            for (i in 1 until s.count) {
                val mx = (s.x(i - 1) + s.x(i)) / 2; val my = (s.y(i - 1) + s.y(i)) / 2
                p.quadTo(s.x(i - 1), s.y(i - 1), mx, my)
            }
            p.lineTo(s.x(s.count - 1), s.y(s.count - 1))
            var pr = 0f; var n = 0
            for (i in 0 until s.count) if (s.pressure(i) >= 0) { pr += s.pressure(i); n++ }
            val w = if (s.tool == InkTool.PEN && n > 0) s.size * (0.6f + 0.6f * pr / n) else s.size
            return p to w
        }
    }
}
