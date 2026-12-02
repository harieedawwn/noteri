package vn.noteri.feature.editor.canvas

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.os.SystemClock
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.Paper

/**
 * Committed ink of each visible page as display lists in PAGE points ([DisplayList]): pan and zoom only change the
 * canvas transform, so strokes stay vector-sharp at any zoom and nothing is re-rendered while the user moves.
 * Per page: a paper list, and for highlighters and pens each a "main" list plus a small "recent" list that new
 * strokes are appended to (merged into main after [RECENT_MAX] strokes). Pages heavier than [BAND_STROKES] split main
 * into [BANDS] horizontal bands and skip the bands outside the viewport. Main thread only.
 */
class PageNodes(private val renderer: PageRenderer) {
    private class Group {
        var items: List<InkStroke> = emptyList()
        val bands = Array(BANDS) { DisplayList() }
        val top = FloatArray(BANDS)
        val bottom = FloatArray(BANDS)
        var bandCount = 0
        var recentItems: List<InkStroke> = emptyList()
        val recent = DisplayList()
        val isEmpty get() = items.isEmpty() && recentItems.isEmpty()

        fun discard() { for (b in bands) b.discard(); recent.discard(); items = emptyList(); recentItems = emptyList(); bandCount = 0 }
    }

    private class Entry {
        var version = -1
        var scale = 0f
        val pens = Group()
        val marks = Group()
        val paper = DisplayList()
        var paperKey: Paper? = null
        var paperH = 0f
    }

    private val entries = HashMap<Int, Entry>()
    private val toScreen = Matrix()

    /** Time of the last (re)record in ms, for the debug overlay. */
    var lastRecordMs = 0f; private set

    /**
     * Brings page [page]'s lists up to [version]. When [settled] and the zoom moved far from the one the lists were
     * recorded at, records again so Ink's anti-aliasing matches the screen (pan never re-records).
     */
    fun prepare(page: Int, version: Int, strokes: List<InkStroke>, w: Float, h: Float, scale: Float, settled: Boolean) {
        val e = entries.getOrPut(page) { Entry() }
        val rescale = settled && e.scale > 0f && (scale / e.scale > RESCALE || e.scale / scale > RESCALE)
        if (e.version == version && !rescale) return
        val t0 = SystemClock.elapsedRealtimeNanos()
        val full = rescale || e.scale == 0f
        if (full) e.scale = scale
        toScreen.setScale(e.scale, e.scale)
        val pens = ArrayList<InkStroke>(strokes.size); val marks = ArrayList<InkStroke>()
        for (i in strokes.indices) { val s = strokes[i]; if (s.tool == InkTool.HIGHLIGHTER) marks += s else pens += s }
        update(e.pens, pens, w, h, full)
        update(e.marks, marks, w, h, full)
        e.version = version
        lastRecordMs = (SystemClock.elapsedRealtimeNanos() - t0) / 1e6f
    }

    private fun update(g: Group, list: List<InkStroke>, w: Float, h: Float, full: Boolean) {
        val n = g.items.size
        if (!full && list.size >= n && list.size - n <= RECENT_MAX && samePrefix(list, g.items)) {
            if (list.size - n == g.recentItems.size && samePrefix(list.subList(n, list.size), g.recentItems)) return
            g.recentItems = list.subList(n, list.size).toList()
            g.recent.record(w, h) { c -> for (s in g.recentItems) renderer.painter.draw(c, s, toScreen) }
            return
        }
        recordMain(g, list, w, h)
    }

    private fun recordMain(g: Group, list: List<InkStroke>, w: Float, h: Float) {
        g.items = list; g.recentItems = emptyList(); g.recent.discard()
        val count = if (list.size > BAND_STROKES) BANDS else 1
        val parts = Array(count) { ArrayList<InkStroke>(list.size / count + 1) }
        for (s in list) {
            val cy = (s.bounds[1] + s.bounds[3]) / 2
            parts[if (count == 1) 0 else ((cy / h) * count).toInt().coerceIn(0, count - 1)] += s
        }
        for (b in 0 until BANDS) if (b >= count) g.bands[b].discard()
        for (b in 0 until count) {
            var top = Float.MAX_VALUE; var bottom = -Float.MAX_VALUE
            for (s in parts[b]) { top = minOf(top, s.bounds[1]); bottom = maxOf(bottom, s.bounds[3]) }
            g.top[b] = top; g.bottom[b] = bottom
            g.bands[b].record(w, h) { c -> for (s in parts[b]) renderer.painter.draw(c, s, toScreen) }
        }
        g.bandCount = count
    }

    /** Paper colour and pattern; recorded once per page size. Canvas is in page points. */
    fun drawPaper(canvas: Canvas, page: Int, paper: Paper, w: Float, h: Float) {
        val e = entries.getOrPut(page) { Entry() }
        if (e.paperKey != paper || e.paperH != h || !e.paper.recorded) {
            e.paper.record(w, h) { c -> renderer.drawPaper(c, paper, w, h) }
            e.paperKey = paper; e.paperH = h
        }
        e.paper.draw(canvas)
    }

    /** Highlighters in one layer blended with everything already drawn under them; [vy0]..[vy1] = visible page y. */
    fun drawHighlights(canvas: Canvas, page: Int, w: Float, vy0: Float, vy1: Float, blend: Paint) {
        val g = entries[page]?.marks ?: return
        if (g.isEmpty || vy1 <= vy0) return
        val save = canvas.saveLayer(0f, vy0, w, vy1, blend)
        drawGroup(canvas, g, vy0, vy1)
        canvas.restoreToCount(save)
    }

    fun drawPens(canvas: Canvas, page: Int, vy0: Float, vy1: Float) {
        val g = entries[page]?.pens ?: return
        drawGroup(canvas, g, vy0, vy1)
    }

    private fun drawGroup(canvas: Canvas, g: Group, vy0: Float, vy1: Float) {
        for (b in 0 until g.bandCount) {
            if (g.bandCount > 1 && (g.bottom[b] < vy0 || g.top[b] > vy1)) continue
            g.bands[b].draw(canvas)
        }
        g.recent.draw(canvas)
    }

    /** Frees pages outside [first]..[last]. */
    fun trim(first: Int, last: Int) {
        val it = entries.entries.iterator()
        while (it.hasNext()) {
            val (p, e) = it.next()
            if (p < first || p > last) { e.pens.discard(); e.marks.discard(); e.paper.discard(); it.remove() }
        }
    }

    /** Page indices shifted (page added/deleted) or the document changed: drop everything. */
    fun clear() = trim(Int.MAX_VALUE, Int.MIN_VALUE)

    companion object {
        /** New strokes kept in the small list before the page list is recorded again. */
        const val RECENT_MAX = 50
        /** Above this many strokes in a group the page is split into [BANDS] bands with viewport culling. */
        const val BAND_STROKES = 6000
        const val BANDS = 4
        /** Zoom ratio after which settled lists are recorded again for Ink's anti-aliasing. */
        const val RESCALE = 1.3f

        fun samePrefix(list: List<InkStroke>, prefix: List<InkStroke>): Boolean {
            if (list.size < prefix.size) return false
            for (i in prefix.indices) if (list[i] !== prefix[i]) return false
            return true
        }
    }
}
