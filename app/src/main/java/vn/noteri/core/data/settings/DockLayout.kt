package vn.noteri.core.data.settings

import androidx.compose.runtime.Immutable
import vn.noteri.core.model.InkTool

/** A favourite pen in the dock: a tool with its own colour and size. [key] ("p1"…) is stable while pens are reordered. */
@Immutable
data class FavPen(val key: String, val tool: InkTool, val argb: Int, val size: Float)

/**
 * What the tool dock shows after the cursor: [order] holds pen keys and tool ids, [hidden] the ones moved to "Thêm".
 * At least one pen or the eraser always stays in the dock.
 */
@Immutable
data class DockLayout(val pens: List<FavPen>, val order: List<String>, val hidden: Set<String> = emptySet()) {
    val shown get() = order.filter { it !in hidden }
    fun pen(key: String?) = pens.firstOrNull { it.key == key }

    fun canHide(key: String) = shown.any { it != key && (it == ERASER || pen(it) != null) }
    fun hide(key: String) = if (key in order && canHide(key)) copy(hidden = hidden + key) else this
    fun show(key: String) = copy(hidden = hidden - key)

    /** Puts [key] where [target] is; the tiles between them move over by one. */
    fun move(key: String, target: String): DockLayout {
        val from = order.indexOf(key); val to = order.indexOf(target)
        if (from < 0 || to < 0 || from == to) return this
        return copy(order = order.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun update(key: String, tool: InkTool, argb: Int, size: Float) =
        copy(pens = pens.map { if (it.key == key) FavPen(key, tool, argb, size) else it })

    val canAdd get() = pens.size < MAX_PENS

    /** A copy of a pen as a new favourite, right after [after]. Returns the layout and the new key. */
    fun add(tool: InkTool, argb: Int, size: Float, after: String?): Pair<DockLayout, String> {
        val key = (1..MAX_PENS + 1).map { "p$it" }.first { k -> pens.none { it.key == k } }
        val at = order.indexOf(after).let { if (it < 0) 0 else it + 1 }
        return copy(pens = pens + FavPen(key, tool, argb, size), order = order.toMutableList().apply { add(at, key) }) to key
    }

    /** Keeps at least one pen and the "pen or eraser" rule. */
    fun canRemove(key: String) = pens.size > 1 && pen(key) != null && canHide(key)
    fun remove(key: String) = if (!canRemove(key)) this else copy(pens = pens.filter { it.key != key }, order = order - key, hidden = hidden - key)

    /** Fits a stored layout to the tools this version has: unknown keys go, missing ones are appended. */
    fun normalized(tools: List<String>): DockLayout {
        val known = pens.map { it.key } + tools
        val o = order.filter { it in known }.distinct()
        val fixed = copy(order = o + known.filter { it !in o }, hidden = hidden.filterTo(LinkedHashSet()) { it in known })
        return if (fixed.shown.any { it == ERASER || fixed.pen(it) != null }) fixed else fixed.copy(hidden = fixed.hidden - ERASER)
    }

    fun encode(): String = pens.joinToString(";") { "${it.key}:${it.tool.name}:${it.argb}:${it.size}" } + "|" +
        order.joinToString(",") { if (it in hidden) "-$it" else it }

    companion object {
        const val ERASER = "eraser"
        const val MAX_PENS = 5

        fun parse(s: String?): DockLayout? {
            val (p, o) = s?.split('|')?.takeIf { it.size == 2 } ?: return null
            val pens = p.split(';').mapNotNull { e ->
                val f = e.split(':')
                val tool = InkTool.entries.firstOrNull { it.name == f.getOrNull(1) } ?: return@mapNotNull null
                FavPen(f[0], tool, f.getOrNull(2)?.toIntOrNull() ?: return@mapNotNull null, f.getOrNull(3)?.toFloatOrNull()?.takeIf { it > 0f } ?: return@mapNotNull null)
            }.distinctBy { it.key }.take(MAX_PENS)
            if (pens.isEmpty()) return null
            val items = o.split(',').filter { it.isNotEmpty() }
            return DockLayout(pens, items.map { it.removePrefix("-") }, items.filter { it.startsWith("-") }.mapTo(LinkedHashSet()) { it.drop(1) })
        }
    }
}
