package vn.noteri.feature.editor.select

import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.objects.Geom
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.TapeState
import vn.noteri.feature.editor.tools.EraserHit

/** Which strokes and objects a lasso loop or a tap picks. Pure geometry in page points. */
object Lasso {
    class Result(val strokes: Set<Long>, val objects: Set<Long>) {
        val isEmpty get() = strokes.isEmpty() && objects.isEmpty()
    }

    /** Fraction of a stroke's points that must lie inside the loop. */
    const val STROKE_INSIDE = 0.6f
    /** Of an object's 5 sample points at least this many must lie inside the loop. */
    const val OBJECT_INSIDE = 3

    fun select(strokes: List<InkStroke>, objects: List<PageObject>, poly: FloatArray, n: Int): Result {
        if (n < 3) return Result(emptySet(), emptySet())
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        for (i in 0 until n) {
            val x = poly[i * 2]; val y = poly[i * 2 + 1]
            if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
        }
        val s = LinkedHashSet<Long>()
        for (st in strokes) {
            val bb = st.bounds
            if (bb[2] < l || bb[0] > r || bb[3] < t || bb[1] > b) continue
            var inside = 0
            for (i in 0 until st.count) if (Geom.inPolygon(poly, n, st.x(i), st.y(i))) inside++
            if (st.count > 0 && inside >= st.count * STROKE_INSIDE) s += st.id
        }
        val o = LinkedHashSet<Long>()
        val pts = FloatArray(10)
        for (ob in objects) {
            ob.samples(pts)
            var inside = 0
            for (i in 0 until 5) if (Geom.inPolygon(poly, n, pts[i * 2], pts[i * 2 + 1])) inside++
            if (inside >= OBJECT_INSIDE) o += ob.id
        }
        return Result(s, o)
    }

    /** A group moves as one: every member of a touched group joins the result. */
    fun withGroups(r: Result, objects: List<PageObject>): Result {
        if (r.objects.isEmpty()) return r
        val groups = objects.filter { it.id in r.objects && it.group != 0L }.mapTo(HashSet()) { it.group }
        if (groups.isEmpty()) return r
        val all = LinkedHashSet(r.objects)
        for (o in objects) if (o.group in groups) all += o.id
        return Result(r.strokes, all)
    }

    /** The object a press at ([x],[y]) means: tape lies above everything, then the last in the list. */
    fun top(objects: List<PageObject>, x: Float, y: Float, radius: Float): PageObject? =
        TapeState.at(objects, x, y, radius) ?: objects.lastOrNull { it.hit(x, y, radius) }

    /** Topmost thing under a tap: objects first, then the newest stroke. */
    fun pick(strokes: List<InkStroke>, objects: List<PageObject>, x: Float, y: Float, radius: Float): Result {
        top(objects, x, y, radius)?.let { return Result(emptySet(), setOf(it.id)) }
        for (i in strokes.indices.reversed()) if (EraserHit.hits(strokes[i], x, y, x, y, radius)) return Result(setOf(strokes[i].id), emptySet())
        return Result(emptySet(), emptySet())
    }
}
