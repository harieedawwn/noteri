package vn.noteri.feature.editor.input

import androidx.annotation.StringRes
import vn.noteri.R

/** What a multi-finger tap can do (IbisPaint-style). The mapping UI lives in settings (P23). */
enum class GestureAction(@StringRes val label: Int) {
    UNDO(R.string.gesture_undo),
    REDO(R.string.gesture_redo),
    TOGGLE_DOCK(R.string.gesture_toggle_dock),
    SWAP_ERASER(R.string.gesture_swap_eraser),
    FIT(R.string.gesture_fit),
    LOCK_PAGE(R.string.gesture_lock_page),
    COLORS(R.string.gesture_colors),
    CURSOR(R.string.gesture_cursor),
    NONE(R.string.gesture_none);

    /** What undoes this action when a double tap replaces the single tap that already ran, or null if nothing to undo. */
    fun inverse(): GestureAction? = when (this) {
        UNDO -> REDO
        REDO -> UNDO
        TOGGLE_DOCK, SWAP_ERASER, LOCK_PAGE -> this
        else -> null
    }
}

/** Finger count (2–4) and single/double tap → action. Stored as `2=UNDO,3=REDO,d2=FIT` in DataStore (`gesture_map`). */
class GestureMap private constructor(private val map: Map<String, GestureAction>) {
    fun action(fingers: Int, double: Boolean): GestureAction = map[key(fingers, double)] ?: GestureAction.NONE
    fun with(fingers: Int, double: Boolean, a: GestureAction) = GestureMap(map + (key(fingers, double) to a))
    fun encode(): String = map.entries.joinToString(",") { "${it.key}=${it.value.name}" }
    override fun equals(other: Any?) = other is GestureMap && other.map == map
    override fun hashCode() = map.hashCode()

    companion object {
        private fun key(fingers: Int, double: Boolean) = (if (double) "d" else "") + fingers

        val Default = GestureMap(linkedMapOf(
            "2" to GestureAction.UNDO, "3" to GestureAction.REDO, "4" to GestureAction.TOGGLE_DOCK,
            "d2" to GestureAction.FIT, "d3" to GestureAction.SWAP_ERASER, "d4" to GestureAction.NONE,
        ))

        /** Missing or unknown entries keep their default, so an old or damaged value never disables everything. */
        fun parse(s: String?): GestureMap {
            if (s.isNullOrBlank()) return Default
            val out = LinkedHashMap(Default.map)
            for (part in s.split(',')) {
                val kv = part.split('=')
                if (kv.size != 2 || kv[0] !in out) continue
                val a = GestureAction.entries.firstOrNull { it.name == kv[1] } ?: continue
                out[kv[0]] = a
            }
            return GestureMap(out)
        }
    }
}

/**
 * Turns finger taps into actions. A double tap (same finger count within [doubleMs]) runs the double action; because
 * the single tap already ran, it is first reverted when it was undo/redo/toggle so the pair does not leave a stray step.
 */
class GestureEngine(private val doubleMs: Long = 300L) {
    private var lastFingers = 0
    private var lastAt = 0L
    private var lastSingle = GestureAction.NONE
    private var lastWasDouble = false

    fun tap(fingers: Int, now: Long, map: GestureMap): List<GestureAction> {
        if (fingers < 2) return emptyList()
        val repeat = fingers == lastFingers && now - lastAt <= doubleMs && !lastWasDouble
        val dbl = map.action(fingers, true)
        val out = ArrayList<GestureAction>(2)
        if (repeat && dbl != GestureAction.NONE) {
            lastSingle.inverse()?.let { out += it }
            out += dbl
            lastWasDouble = true
        } else {
            val single = map.action(fingers, false)
            if (single != GestureAction.NONE) out += single
            lastSingle = single
            lastWasDouble = false
        }
        lastFingers = fingers; lastAt = now
        return out
    }

    fun reset() { lastFingers = 0; lastWasDouble = false; lastSingle = GestureAction.NONE }
}
