package vn.noteri.feature.text

/** What a whole line is. Everything here is per line, so an edit only ever restyles the lines it touches. */
enum class MdKind { BLANK, PARA, HEADING, BULLET, NUMBER, CHECK, QUOTE, FENCE, CODE }

enum class MdMark { BOLD, ITALIC, CODE, CLOZE, LINK }

/** `**bold**`: [start]..[end] includes the markers, which are [width] characters on each side. */
class MdSpan(val mark: MdMark, val start: Int, val end: Int, val width: Int) {
    val innerStart get() = start + width
    val innerEnd get() = end - width
}

/**
 * One parsed line. [level] = heading 1–6 or list depth from 0; [content] = where the text after the marker starts;
 * [escapes] = positions of backslashes that only protect the next character.
 */
class MdLine(
    val kind: MdKind, val level: Int = 0, val number: Int = 0, val checked: Boolean = false, val content: Int = 0,
    val spans: List<MdSpan> = emptyList(), val escapes: List<Int> = emptyList(),
)

/** A stretch of display text (markers gone) with one look. */
class MdRun(val text: String, val marks: Set<MdMark>)

/** The small Markdown this app reads and writes. Pure: the editor, the study modes and every export use this parser. */
object Markdown {
    const val FENCE = "```"

    fun isFence(s: CharSequence, from: Int = 0, to: Int = s.length): Boolean {
        var i = from
        while (i < to && i - from < 4 && s[i] == ' ') i++
        return i + 3 <= to && s[i] == '`' && s[i + 1] == '`' && s[i + 2] == '`'
    }

    /** [fenced] = the line lies between two ``` lines. */
    fun line(s: String, fenced: Boolean = false): MdLine {
        if (isFence(s)) return MdLine(MdKind.FENCE)
        if (fenced) return MdLine(MdKind.CODE)
        if (s.isBlank()) return MdLine(MdKind.BLANK)
        var i = 0; var indent = 0
        while (i < s.length && (s[i] == ' ' || s[i] == '\t')) { indent += if (s[i] == '\t') TAB else 1; i++ }
        val depth = (indent / 2).coerceAtMost(MAX_DEPTH)
        val c = s[i]
        if (c == '#' && indent < 4) {
            var j = i
            while (j < s.length && s[j] == '#') j++
            if (j - i <= 6 && j < s.length && s[j] == ' ') return body(s, MdKind.HEADING, j - i, j + 1)
        }
        if (c == '>' && indent < 4) return body(s, MdKind.QUOTE, 0, if (s.getOrNull(i + 1) == ' ') i + 2 else i + 1)
        if ((c == '-' || c == '*' || c == '+') && s.getOrNull(i + 1) == ' ') {
            val box = s.getOrNull(i + 3)
            if (s.getOrNull(i + 2) == '[' && box != null && box in " xX" && s.getOrNull(i + 4) == ']' && (s.length == i + 5 || s[i + 5] == ' ')) {
                return body(s, MdKind.CHECK, depth, minOf(i + 6, s.length), checked = box != ' ')
            }
            return body(s, MdKind.BULLET, depth, i + 2)
        }
        if (c in '0'..'9') {
            var j = i
            while (j < s.length && s[j] in '0'..'9' && j - i < MAX_DIGITS) j++
            if ((s.getOrNull(j) == '.' || s.getOrNull(j) == ')') && s.getOrNull(j + 1) == ' ') {
                return body(s, MdKind.NUMBER, depth, j + 2, number = s.substring(i, j).toInt())
            }
        }
        return body(s, MdKind.PARA, 0, 0)
    }

    private fun body(s: String, kind: MdKind, level: Int, content: Int, number: Int = 0, checked: Boolean = false): MdLine {
        val spans = ArrayList<MdSpan>(); val esc = ArrayList<Int>()
        inline(s, content, s.length, spans, esc)
        return MdLine(kind, level, number, checked, content, spans, esc)
    }

    private fun inline(s: String, from: Int, to: Int, out: MutableList<MdSpan>, esc: MutableList<Int>) {
        var i = from
        while (i < to) {
            val c = s[i]
            if (c == '\\' && i + 1 < to && s[i + 1] in ESCAPABLE) { esc += i; i += 2; continue }
            if (c == '[' && i + 1 < to && s[i + 1] == '[') {
                // [[name of a note]]: nothing inside is read as Markdown.
                val end = s.indexOf("]]", i + 2)
                if (end > i + 2 && end + 2 <= to && s.indexOf('[', i + 2).let { it < 0 || it > end }) { out += MdSpan(MdMark.LINK, i, end + 2, 2); i = end + 2 } else i++
                continue
            }
            val twice = i + 1 < to && s[i + 1] == c
            val (mark, w) = when {
                c == '`' -> MdMark.CODE to 1
                c == '=' && twice -> MdMark.CLOZE to 2
                c == '*' -> if (twice) MdMark.BOLD to 2 else MdMark.ITALIC to 1
                c == '_' && !(i > from && s[i - 1].isLetterOrDigit()) -> if (twice) MdMark.BOLD to 2 else MdMark.ITALIC to 1
                else -> { i++; continue }
            }
            val close = close(s, i + w, to, c, w)
            if (close < 0) { i += w; continue }
            out += MdSpan(mark, i, close + w, w)
            if (mark != MdMark.CODE) inline(s, i + w, close, out, esc)
            i = close + w
        }
    }

    /** Index of the closing marker ([w] times [c]) for text starting at [open], or -1. */
    private fun close(s: String, open: Int, to: Int, c: Char, w: Int): Int {
        if (open >= to || s[open] == ' ' && c != '`') return -1
        if (c == '=' && s[open] == '=') return -1
        var j = open
        while (j + w <= to) {
            if (s[j] == '\\' && c != '`' && j + 1 < to && s[j + 1] in ESCAPABLE) { j += 2; continue }
            if (s[j] != c) { j++; continue }
            var n = j
            while (n < to && s[n] == c) n++
            val run = n - j
            val at = when {
                // `*a **b** c*`: a pair inside an italic is not its end.
                w == 1 && c != '`' && run == 2 -> -1
                run < w -> -1
                else -> n - w
            }
            if (at > open && (c == '`' || s[at - 1] != ' ') && !(c == '_' && n < to && s[n].isLetterOrDigit())) return at
            j = n
        }
        return -1
    }

    /** Text to show or export for [l]: markers and escapes removed, split wherever the look changes. */
    fun runs(s: String, l: MdLine): List<MdRun> {
        if (l.kind == MdKind.CODE || l.kind == MdKind.FENCE) return if (s.isEmpty()) emptyList() else listOf(MdRun(s, setOf(MdMark.CODE)))
        if (l.kind == MdKind.BLANK) return emptyList()
        val hidden = BooleanArray(s.length); val look = IntArray(s.length)
        for (i in l.escapes) hidden[i] = true
        for (m in l.spans) {
            for (i in m.start until m.innerStart) hidden[i] = true
            for (i in m.innerEnd until m.end) hidden[i] = true
            for (i in m.innerStart until m.innerEnd) look[i] = look[i] or (1 shl m.mark.ordinal)
        }
        val out = ArrayList<MdRun>(); val sb = StringBuilder(); var cur = -1
        fun flush() { if (sb.isNotEmpty()) out += MdRun(sb.toString(), MdMark.entries.filterTo(LinkedHashSet()) { cur and (1 shl it.ordinal) != 0 }); sb.clear() }
        for (i in l.content until s.length) {
            if (hidden[i]) continue
            if (look[i] != cur) { flush(); cur = look[i] }
            sb.append(s[i])
        }
        flush()
        return out
    }

    fun plain(s: String, l: MdLine): String = runs(s, l).joinToString("") { it.text }

    /** Every line of [text] with its parse; fences are followed. */
    fun parse(text: String): List<Pair<String, MdLine>> {
        var fenced = false
        return text.split('\n').map { s ->
            val l = line(s, fenced)
            if (l.kind == MdKind.FENCE) fenced = !fenced
            s to l
        }
    }

    private const val ESCAPABLE = "\\`*_=#"
    private const val TAB = 4
    private const val MAX_DEPTH = 5
    private const val MAX_DIGITS = 6
}
