package vn.noteri.feature.editor.tools

import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.recognize.LineGrouper
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Paper colours of the strips (content colours, the same in both themes). */
private val TapeColors: List<Int> = listOf(0xFFE3C79A.toInt(), 0xFFA9C3CF.toInt(), 0xFFE2B3AE.toInt())

/** "Băng che": drag to put an opaque strip over what must be remembered. Size = strip height in points. */
val TapeTool = ToolSpec(
    id = "tape", label = R.string.tool_tape, icon = NoteriIcons.Tape, kind = ToolKind.TAPE,
    sizes = listOf(16f, 24f, 34f, 48f, 68f), defaultSize = 1, colors = TapeColors, minSize = 10f, maxSize = 140f,
)

/** Where a strip lands (page points, pure). */
object TapePlan {
    /** Top and height of what the finger covers: the handwritten line under it, else the ruled row(s), else [size] around it. */
    fun row(strokes: List<InkStroke>, step: Float, y: Float, size: Float): Pair<Float, Float> {
        val near = strokes.filter { it.bounds[1] - NEAR <= y && it.bounds[3] + NEAR >= y }
        val line = LineGrouper.group(near).firstOrNull { y >= it.top - SLACK && y <= it.bottom + SLACK && it.height <= size * MAX_LINE }
        if (line != null) {
            val h = maxOf(line.height + 2 * PAD, size)
            return (line.top + line.bottom) / 2 - h / 2 to h
        }
        if (step > 0f) {
            val rows = (size / step).roundToInt().coerceAtLeast(1)
            return (floor(y / step) - (rows - 1) / 2) * step to rows * step
        }
        return y - size / 2 to size
    }

    /** The strip for a drag; nearly level drags are levelled onto [row], others tilt. Null while it is too short. */
    fun strip(ax: Float, ay: Float, bx: Float, by: Float, row: Pair<Float, Float>, size: Float, pageW: Float): Frame? {
        val dx = bx - ax; val dy = by - ay
        if (abs(dy) <= abs(dx) * LEVEL) {
            val l = minOf(ax, bx).coerceIn(0f, pageW); val r = maxOf(ax, bx).coerceIn(0f, pageW)
            return if (r - l < MIN) null else Frame(l, row.first, r - l, row.second)
        }
        val len = hypot(dx, dy)
        return if (len < MIN) null else Frame((ax + bx) / 2 - len / 2, (ay + by) / 2 - size / 2, len, size, atan2(dy, dx))
    }

    private const val NEAR = 60f
    private const val SLACK = 4f
    private const val PAD = 3f
    /** A "line" taller than this many strip heights is a drawing, not writing. */
    private const val MAX_LINE = 3f
    private const val MIN = 10f
    /** tan 15°. */
    private const val LEVEL = 0.27f
}
