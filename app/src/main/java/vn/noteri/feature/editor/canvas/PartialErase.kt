package vn.noteri.feature.editor.canvas

import vn.noteri.core.model.InkStroke
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.tools.EraserHit
import vn.noteri.feature.editor.undo.Command

/**
 * "Từng phần" eraser geometry (page points): a stroke touched by the eraser capsule (x0,y0)→(x1,y1) is resampled
 * at [STEP] so cuts land at the capsule edge, then split into the runs of points outside the capsule. Runs shorter
 * than two points vanish. Pure; ids for the pieces come from [newId].
 */
object PartialErase {
    const val STEP = 1f

    /** Pieces left of [s] (empty = all gone), or null when the eraser does not touch it. */
    fun split(s: InkStroke, x0: Float, y0: Float, x1: Float, y1: Float, radius: Float, newId: () -> Long): List<InkStroke>? {
        if (!EraserHit.hits(s, x0, y0, x1, y1, radius)) return null
        val st = InkStroke.STRIDE
        val pts = if (s.count >= 2) StrokeRefine.resample(s, STEP) else s.points
        val n = pts.size / st
        val r = radius + s.size / 2
        val r2 = r * r
        val out = ArrayList<InkStroke>()
        var start = -1
        for (i in 0..n) {
            val inside = i == n || EraserHit.segPointDist2(x0, y0, x1, y1, pts[i * st], pts[i * st + 1]) <= r2
            if (!inside && start < 0) start = i
            if (inside && start >= 0) {
                if (i - start >= 2) out += InkStroke(newId(), s.tool, s.argb, s.size, pts.copyOfRange(start * st, i * st), s.stylus)
                start = -1
            }
        }
        return out
    }

    /** Applies the eraser segment to every stroke of [list]; returns the new list, or null when nothing changed. */
    fun apply(list: List<InkStroke>, x0: Float, y0: Float, x1: Float, y1: Float, radius: Float, newId: () -> Long): List<InkStroke>? {
        var out: ArrayList<InkStroke>? = null
        for (i in list.indices) {
            val pieces = split(list[i], x0, y0, x1, y1, radius, newId)
            if (pieces == null) { out?.add(list[i]); continue }
            if (out == null) out = ArrayList<InkStroke>(list.size + 2).apply { addAll(list.subList(0, i)) }
            out.addAll(pieces)
        }
        return out
    }
}

/** One partial-eraser gesture on a page: the strokes before and after (one undo step). */
class ReplaceStrokes(override val page: Int, private val before: List<InkStroke>, private val after: List<InkStroke>) : Command {
    override fun redo(doc: InkDocument) = doc.replace(page, after)
    override fun undo(doc: InkDocument) = doc.replace(page, before)
}
