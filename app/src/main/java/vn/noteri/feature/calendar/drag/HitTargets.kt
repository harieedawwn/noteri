package vn.noteri.feature.calendar.drag

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import java.time.LocalDate

/** What a finger can be over in the calendar. */
sealed interface HitTarget {
    data class Item(val item: DragItem) : HitTarget
    /** The 24-hour column of one day. */
    data class Hours(val day: LocalDate) : HitTarget
    /** The all-day row of one day: a to-do dropped here loses its time. */
    data class AllDay(val day: LocalDate) : HitTarget
    /** A month cell or a weekday header. */
    data class Day(val day: LocalDate) : HitTarget
    /** The agenda sheet: it covers what is behind it. */
    data object Panel : HitTarget
}

/** True inside the agenda sheet, so its rows win over the calendar behind them. */
val LocalInPanel = compositionLocalOf { false }

/**
 * Every hit target on screen. Targets add themselves when attached; their bounds are only read when a finger needs them, so
 * scrolling and paging cost nothing.
 */
@Stable
class HitTargets {
    internal val nodes = LinkedHashSet<HitNode>()
    /** The calendar body all positions are relative to. */
    var container: LayoutCoordinates? = null

    /** Topmost target under [p] for a long press: items first, then hours, all-day row, day. */
    fun at(p: Offset): HitTarget? {
        val panel = nodes.any { it.target == HitTarget.Panel && contains(it, p) }
        return nodes.filter { it.target != HitTarget.Panel && it.inPanel == panel && contains(it, p) }.minByOrNull { rank(it.target) }?.target
            ?: HitTarget.Panel.takeIf { panel }
    }

    /** The place under [p] where something can be dropped (never an item or the sheet). */
    internal fun place(p: Offset): HitNode? {
        var best: HitNode? = null
        for (n in nodes) {
            if (n.target is HitTarget.Item || n.target == HitTarget.Panel || !contains(n, p)) continue
            if (best == null || rank(n.target) < rank(best.target)) best = n
        }
        return best
    }

    /** The day under [p], whichever view shows it. */
    fun dayAt(p: Offset): LocalDate? = when (val t = place(p)?.target) {
        is HitTarget.Hours -> t.day; is HitTarget.AllDay -> t.day; is HitTarget.Day -> t.day; else -> null
    }

    internal fun visible(n: HitNode): Rect? = bounds(n, clip = true)
    internal fun full(n: HitNode): Rect? = bounds(n, clip = false)

    private fun bounds(n: HitNode, clip: Boolean): Rect? {
        val c = container?.takeIf { it.isAttached } ?: return null
        if (!n.isAttached) return null
        val lc = n.requireLayoutCoordinates()
        return if (lc.isAttached) c.localBoundingBoxOf(lc, clipBounds = clip) else null
    }

    private fun contains(n: HitNode, p: Offset) = visible(n)?.contains(p) == true

    private fun rank(t: HitTarget) = when (t) {
        is HitTarget.Item -> 0; is HitTarget.Hours -> 1; is HitTarget.AllDay -> 2; is HitTarget.Day -> 3; HitTarget.Panel -> 4
    }
}

internal class HitNode(var drag: CalendarDrag, var target: HitTarget, var inPanel: Boolean) : Modifier.Node(), DrawModifierNode {
    override fun onAttach() { drag.hits.nodes += this }
    override fun onDetach() { drag.hits.nodes -= this }

    /** The held item leaves a faint copy behind; a refused one lifts a little and shakes. Reads state only while drawing. */
    override fun ContentDrawScope.draw() {
        val key = (target as? HitTarget.Item)?.item?.key
        when {
            key == null -> drawContent()
            key == drag.heldKey -> drawIntoCanvas { c ->
                c.saveLayer(Rect(Offset.Zero, size), GHOST_PAINT)
                drawContent()
                c.restore()
            }
            key == drag.refusedKey -> {
                val swing = drag.shake.value * MAX_SHAKE.toPx()
                withTransform({ translate(swing); scale(REFUSED_SCALE, REFUSED_SCALE) }) { this@draw.drawContent() }
            }
            else -> drawContent()
        }
    }

    private companion object {
        val GHOST_PAINT = Paint().apply { alpha = HELD_ALPHA }
    }
}

private const val HELD_ALPHA = 0.3f
private const val REFUSED_SCALE = 1.04f
private val MAX_SHAKE = vn.noteri.core.design.CalendarDims.shake

private data class HitElement(val drag: CalendarDrag, val target: HitTarget, val inPanel: Boolean) : ModifierNodeElement<HitNode>() {
    override fun create() = HitNode(drag, target, inPanel)
    override fun update(node: HitNode) {
        node.drag = drag; node.inPanel = inPanel
        if (node.target != target) { node.target = target; node.invalidateDraw() }
    }
    override fun InspectorInfo.inspectableProperties() { name = "hitTarget" }
}

/** Marks this element as [target] for long presses and drops. */
fun Modifier.hitTarget(drag: CalendarDrag, target: HitTarget, inPanel: Boolean = false): Modifier = this then HitElement(drag, target, inPanel)
