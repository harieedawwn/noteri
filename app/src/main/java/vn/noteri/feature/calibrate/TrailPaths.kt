package vn.noteri.feature.calibrate

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path

/** Touch trail of the try pad: one point list per stroke, so a new stroke never joins the previous one. */
class Trail {
    private val done = ArrayList<List<Offset>>()
    private var cur = ArrayList<Offset>()

    /** Closed strokes plus the one being drawn. */
    val strokes: List<List<Offset>> get() = if (cur.isEmpty()) done else done + listOf<List<Offset>>(cur)
    val isEmpty get() = done.isEmpty() && cur.isEmpty()
    val pointCount get() = done.sumOf { it.size } + cur.size

    fun clear() { done.clear(); cur = ArrayList() }
    fun startStroke() { if (cur.isNotEmpty()) done += cur; cur = ArrayList() }
    fun add(p: Offset) { cur += p }
}

/** One path with a `moveTo` at every stroke start; [map] corrects each point (identity for the raw path). */
fun pathOf(strokes: List<List<Offset>>, map: (Offset) -> Offset = { it }): Path = Path().apply {
    for (s in strokes) {
        if (s.isEmpty()) continue
        val a = map(s[0]); moveTo(a.x, a.y)
        for (i in 1 until s.size) { val p = map(s[i]); lineTo(p.x, p.y) }
        if (s.size == 1) lineTo(a.x + 0.1f, a.y)
    }
}
