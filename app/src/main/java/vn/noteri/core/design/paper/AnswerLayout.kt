package vn.noteri.core.design.paper

import vn.noteri.core.model.PaperStyle
import kotlin.math.hypot

/** One circle to fill: centre and radius in mm of the A4 page, the group it belongs to and what choosing it means. */
class Bubble(val x: Float, val y: Float, val r: Float, val group: Int, val value: Int, val label: String)

/** Bubbles of which at most one is filled. [key] is what the page file stores: never change the keys of a style. */
class AnswerGroup(val key: String, val part: Int, val question: Int, val column: Int = 0) {
    /** Everything that changes on paper when the choice changes, in mm: the bubbles and the write box above them. */
    var l = Float.MAX_VALUE; private set
    var t = Float.MAX_VALUE; private set
    var r = -Float.MAX_VALUE; private set
    var b = -Float.MAX_VALUE; private set
    internal fun cover(x0: Float, y0: Float, x1: Float, y1: Float) { l = minOf(l, x0); t = minOf(t, y0); r = maxOf(r, x1); b = maxOf(b, y1) }
}

class SheetBox(val x: Float, val y: Float, val w: Float, val h: Float)
/** A square to write in; [group] is the column whose choice it shows. */
class SheetCell(val x: Float, val y: Float, val w: Float, val h: Float, val group: Int)
/** [align] -1 left, 0 centre, 1 right of [x]; [y] = baseline. */
class SheetText(val x: Float, val y: Float, val text: String, val size: Float, val align: Int = -1, val bold: Boolean = false, val soft: Boolean = false)
/** "Phần I" with its [questions]; the count of answered ones is printed right-aligned at [right],[y]. */
class SheetPart(val part: Int, val questions: Int, val right: Float, val y: Float)

/**
 * An answer sheet as one list of bubbles, in mm of an A4 page. The printed paper, the filled marks and the tapping all
 * read this list, so what you see is what you can tap. Built once per style by [AnswerLayouts].
 */
class AnswerLayout(
    val spec: AnswerSpec, val bubbles: List<Bubble>, val groups: List<AnswerGroup>, val parts: List<SheetPart>,
    val boxes: List<SheetBox>, val cells: List<SheetCell>, val texts: List<SheetText>,
    /** Room for the name fields and the "cách tô" box: right edge and lower edge. */
    val headRight: Float, val headBottom: Float,
) {
    private val byKey = groups.indices.associateBy { groups[it].key }
    fun groupOf(key: String): Int = byKey[key] ?: -1

    /** The bubble a touch at ([x],[y]) mm means: always the nearest one, within [reach] times its radius. */
    fun at(x: Float, y: Float, reach: Float): Bubble? {
        var best: Bubble? = null; var bestD = Float.MAX_VALUE
        for (i in bubbles.indices) {
            val b = bubbles[i]; val d = hypot(b.x - x, b.y - y)
            if (d < bestD) { bestD = d; best = b }
        }
        return best?.takeIf { bestD <= it.r * reach }
    }

    /** The marks after choosing [b]: the answer moves there, or goes away when it was there ([keep] = leave it filled). */
    fun choose(marks: Map<String, Int>, b: Bubble, keep: Boolean = false): Map<String, Int> {
        val g = groups[b.group]
        if (marks[g.key] == b.value) return if (keep) marks else marks - g.key
        val next = LinkedHashMap(marks)
        // A number has one comma.
        if (g.part == 3 && b.value == COMMA) for (o in groups) if (o.part == 3 && o.question == g.question && next[o.key] == COMMA) next.remove(o.key)
        next[g.key] = b.value
        return next
    }

    /** Questions of [part] that are answered: all four rows in part 2, at least one column in part 3. */
    fun answered(part: Int, values: IntArray): Int {
        var n = 0; var q = -1; var all = true; var any = false
        fun close() { if (q >= 0 && (if (part == 3) any else all)) n++ }
        for (i in groups.indices) {
            val g = groups[i]
            if (g.part != part) continue
            if (g.question != q) { close(); q = g.question; all = true; any = false }
            if (values[i] >= 0) any = true else all = false
        }
        close()
        return n
    }

    companion object {
        const val MINUS = 10
        const val COMMA = 11
        fun symbol(value: Int): String = when (value) { MINUS -> "−"; COMMA -> ","; else -> DIGITS.getOrElse(value) { "" } }
        internal val DIGITS = List(10) { "$it" }
    }
}

/** What a sheet asks: questions per part, length of the candidate number and of the test code. */
class AnswerSpec(val one: Int, val two: Int, val three: Int, val candidate: Int, val code: Int = 4, val note: String, val columns: Int, val side: Boolean = false)

object AnswerLayouts {
    private val specs = mapOf(
        PaperStyle.ANSWERS_THPT to AnswerSpec(40, 8, 6, 8, note = "Bộ GDĐT, 40 / 8 / 6 câu", columns = 4),
        PaperStyle.ANSWERS_18 to AnswerSpec(18, 4, 6, 6, note = "Tốt nghiệp THPT, 18 / 4 / 6 câu", columns = 3),
        PaperStyle.ANSWERS_12 to AnswerSpec(12, 4, 6, 6, note = "Tốt nghiệp THPT môn Toán, 12 / 4 / 6 câu", columns = 3),
        PaperStyle.ANSWERS_HSG to AnswerSpec(40, 16, 12, 8, note = "Học sinh giỏi, 40 / 16 / 12 câu", columns = 1, side = true),
        PaperStyle.ANSWERS_50 to AnswerSpec(50, 0, 0, 6, note = "50 câu, chọn A B C D", columns = 2),
    )
    private val built = java.util.concurrent.ConcurrentHashMap<PaperStyle, AnswerLayout>()

    val styles: Set<PaperStyle> get() = specs.keys

    /** The layout of an answer sheet; null for every other paper. */
    fun of(style: PaperStyle): AnswerLayout? {
        built[style]?.let { return it }
        val spec = specs[style] ?: return null
        return AnswerSheetBuilder(spec).build().also { built[style] = it }
    }
}
