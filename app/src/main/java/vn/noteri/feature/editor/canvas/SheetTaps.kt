package vn.noteri.feature.editor.canvas

import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import vn.noteri.core.design.Motion
import vn.noteri.core.design.paper.AnswerLayouts
import vn.noteri.core.design.paper.Bubble
import vn.noteri.core.design.paper.MarkPainter
import vn.noteri.core.design.paper.Sheet
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.Answers
import vn.noteri.feature.editor.select.EditItems
import vn.noteri.feature.editor.objects.PagePaper
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/**
 * Filling bubbles on an answer sheet: which touch means a bubble, the edit it makes, and the short pop of the bubble that
 * was just filled. A touch counts when it is a finger tap near a bubble, or when all of it (pen or finger) stays inside
 * one, so filling a circle by scribbling works too; anything that leaves the circle is writing.
 */
class SheetTaps(private val cache: PageCache) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var page = -1; private var x = 0f; private var y = 0f; private var r = 0f; private var at = 0L

    /** The bubble under a touch whose track spans ([l],[t])–([r],[b]) in page points; null = not meant for the sheet. */
    fun find(paper: Paper, l: Float, t: Float, r: Float, b: Float, stylus: Boolean, tap: Boolean): Bubble? {
        val a = AnswerLayouts.of(paper.style) ?: return null
        val cx = (l + r) / 2 / MM; val cy = (t + b) / 2 / MM
        val hit = a.at(cx, cy, if (stylus) PEN_REACH else FINGER_REACH) ?: return null
        if (tap && !stylus) return hit
        val out = max(abs(cx - hit.x) + (r - l) / 2 / MM, abs(cy - hit.y) + (b - t) / 2 / MM)
        return hit.takeIf { out <= it.r * PEN_REACH }
    }

    /** Fills, moves or clears the answer at [b]; [keep] = a scribble, which never clears. False = nothing to change. */
    fun choose(doc: InkDocument, p: Int, paper: Paper, b: Bubble, keep: Boolean, pop: Boolean, edit: (EditItems) -> Unit): Boolean {
        val before = Answers.on(doc.objects(p)); val from = doc.version(p)
        edit(Answers.edit(doc, p, paper.style, b, keep) ?: return false)
        val after = Answers.on(doc.objects(p)); val to = doc.version(p)
        // Only the tiles under what changed are drawn again.
        cache.advance(p, from, to)
        val a = AnswerLayouts.of(paper.style) ?: return true
        for (i in a.groups.indices) {
            val g = a.groups[i]
            if ((before?.marks?.get(g.key) ?: -1) != (after?.marks?.get(g.key) ?: -1)) cache.invalidate(p, g.l * MM, g.t * MM, g.r * MM, g.b * MM)
        }
        for (s in a.parts) cache.invalidate(p, (s.right - TALLY_W) * MM, (s.y - TALLY_H) * MM, s.right * MM, s.y * MM)
        val filled = after?.values?.getOrNull(b.group) == b.value
        if (filled && pop) { page = p; x = b.x * MM; y = b.y * MM; r = b.r * MM; at = SystemClock.uptimeMillis(); paint.color = MarkPainter.argb(paper.colorIndex) }
        else page = -1
        return true
    }

    /** Draws the pop over page [p] in its points; true while it still runs. */
    fun draw(canvas: Canvas, p: Int): Boolean {
        if (p != page) return false
        val t = (SystemClock.uptimeMillis() - at) / Motion.CHECK_MS.toFloat()
        if (t >= 1f) { page = -1; return false }
        canvas.drawCircle(x, y, r * (1f + POP * sin(PI.toFloat() * t)), paint)
        return true
    }

    companion object {
        /** Page points per millimetre of the printed form. */
        const val MM = PageLayout.PAGE_W / Sheet.WIDTH
        const val FINGER_REACH = 1.7f
        const val PEN_REACH = 1.2f
        private const val POP = 0.3f
        private const val TALLY_W = 14f
        private const val TALLY_H = 4f

        fun paperOf(doc: InkDocument, page: Int, paper: Paper): Paper = PagePaper.own(doc.objects(page)) ?: paper
    }
}
