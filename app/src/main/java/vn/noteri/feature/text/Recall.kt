package vn.noteri.feature.text

import java.text.Normalizer
import java.util.PriorityQueue

/** A part of the text the learner can hide and write again: a heading and everything below it. */
class Section(val title: String, val level: Int, val lines: List<String>) {
    /** Survives edits elsewhere in the text: the title, and which of several equal titles. */
    var key = title; internal set
}

/** One line of the original after "So sánh": [missing] = the stretches of [text] that were not written. */
class RecallLine(val text: String, val missing: List<IntRange>)

/**
 * "Gõ lại": what did the learner leave out? Every original line is one idea; words are matched line to line, so a common
 * word written elsewhere does not hide a gap. Case, punctuation and the order of the lines do not count.
 */
object Recall {
    /** Level of the untitled part before the first heading. */
    const val INTRO = -1

    /** Sections by heading, and what stands before the first one; a text without headings is one section with a blank title. */
    fun sections(text: String): List<Section> {
        val all = Markdown.parse(text)
        val ideas = all.map { (s, l) -> if (l.kind == MdKind.FENCE) "" else Markdown.plain(s, l).trim() }
        val out = ArrayList<Section>()
        val first = all.indexOfFirst { it.second.kind == MdKind.HEADING }
        if (first > 0) ideas.subList(0, first).filter { words(it).isNotEmpty() }.takeIf { it.isNotEmpty() }?.let { out += Section("", INTRO, it) }
        for ((i, p) in all.withIndex()) {
            val l = p.second
            if (l.kind != MdKind.HEADING) continue
            var end = i + 1
            while (end < all.size && !(all[end].second.kind == MdKind.HEADING && all[end].second.level <= l.level)) end++
            val body = ideas.subList(i + 1, end).filter { words(it).isNotEmpty() }
            if (body.isNotEmpty()) out += Section(ideas[i], l.level, body)
        }
        if (out.isEmpty()) ideas.filter { words(it).isNotEmpty() }.takeIf { it.isNotEmpty() }?.let { out += Section("", 0, it) }
        val seen = HashMap<String, Int>()
        for (s in out) s.key = "${s.title}#${seen.merge(s.title, 1, Int::plus)}"
        return out
    }

    fun compare(original: List<String>, typed: String): List<RecallLine> {
        val src = original.map { words(it) }
        val got = typed.split('\n').map { words(it) }.filter { it.isNotEmpty() }
        val left = got.map { t -> HashMap<String, Int>().also { m -> t.forEach { w -> m.merge(w.key, 1, Int::plus) } } }
        val where = HashMap<String, MutableSet<Int>>()
        left.forEachIndexed { i, m -> m.keys.forEach { where.getOrPut(it) { LinkedHashSet() } += i } }
        val found = src.map { BooleanArray(it.size) }

        // Best pair of lines first; a line may be made of several typed lines and the other way round.
        fun overlap(s: Int, t: Int): Int {
            val need = HashMap<String, Int>()
            src[s].forEachIndexed { i, w -> if (!found[s][i]) need.merge(w.key, 1, Int::plus) }
            return need.entries.sumOf { minOf(it.value, left[t][it.key] ?: 0) }
        }
        val queue = PriorityQueue<IntArray>(compareByDescending<IntArray> { it[0] }.thenBy { it[1] }.thenBy { it[2] })
        for (s in src.indices) {
            val hits = HashSet<Int>()
            src[s].forEach { w -> where[w.key]?.let(hits::addAll) }
            for (t in hits) queue += intArrayOf(overlap(s, t), s, t)
        }
        while (queue.isNotEmpty()) {
            val (n, s, t) = queue.poll()!!
            val now = overlap(s, t)
            if (now == 0) continue
            if (now < n) { queue += intArrayOf(now, s, t); continue }
            // One shared word between two long lines is chance, not recall.
            if (now == 1 && src[s].size > 2 && found[s].none { it } && got[t].size > 1) continue
            src[s].forEachIndexed { i, w -> if (!found[s][i] && (left[t][w.key] ?: 0) > 0) { found[s][i] = true; left[t].merge(w.key, -1, Int::plus) } }
        }
        return original.mapIndexed { s, text ->
            val gaps = ArrayList<IntRange>()
            src[s].forEachIndexed { i, w ->
                if (found[s][i]) return@forEachIndexed
                // Neighbouring gaps read as one.
                if (i > 0 && !found[s][i - 1]) gaps[gaps.lastIndex] = gaps.last().first..w.range.last else gaps += w.range
            }
            RecallLine(text, gaps)
        }
    }

    internal class Word(val key: String, val range: IntRange)

    /** Words, numbers and maths signs of a line; "mc²" is `mc` and `2`. */
    internal fun words(s: String): List<Word> {
        val out = ArrayList<Word>()
        var i = 0
        while (i < s.length) {
            val k = kind(s[i])
            if (k == 0) { i++; continue }
            var j = i + 1
            if (k != SIGN) while (j < s.length && kind(s[j]).let { it == k || it == MARK }) j++
            out += Word(key(s.substring(i, j)), i until j)
            i = j
        }
        return out
    }

    /** Lower case, and the tone mark moved behind the word: keyboards write both "hoà" and "hòa". */
    private fun key(w: String): String {
        val d = Normalizer.normalize(w, Normalizer.Form.NFKD).lowercase()
        if (d.none { it in TONES }) return d
        return d.filter { it !in TONES } + d.filter { it in TONES }
    }

    private const val TONES = "\u0300\u0301\u0303\u0309\u0323"

    private fun kind(c: Char): Int = when {
        c.isSurrogate() || c.isLetter() -> LETTER
        Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> MARK
        c.isDigit() || Character.getType(c) == Character.OTHER_NUMBER.toInt() -> DIGIT
        Character.getType(c) == Character.MATH_SYMBOL.toInt() -> SIGN
        else -> 0
    }

    private const val LETTER = 1
    private const val DIGIT = 2
    private const val SIGN = 3
    private const val MARK = 4
}
