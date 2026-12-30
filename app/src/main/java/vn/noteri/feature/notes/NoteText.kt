package vn.noteri.feature.notes

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** One line of a note; [done] is null for plain text, else the state of its box. */
data class NoteLine(val text: String, val done: Boolean? = null)

/**
 * The text of a quick note. On disk it is Markdown (`- [ ] mua giấy`), so search, export and "Mở thành văn bản" read it like
 * any text document; in the field the box is one character that can be tapped.
 */
object NoteText {
    const val OPEN = '☐'
    const val DONE = '☑'
    private val MD_BOX = Regex("^\\s*[-*+] \\[([ xX])] ?")

    fun lines(md: String): List<NoteLine> = md.split('\n').map { s ->
        val m = MD_BOX.find(s)
        if (m == null) NoteLine(s) else NoteLine(s.substring(m.range.last + 1), m.groupValues[1] != " ")
    }

    private fun md(l: NoteLine) = when (l.done) { null -> l.text; true -> "- [x] ${l.text}"; false -> "- [ ] ${l.text}" }

    fun toField(md: String): String = lines(md).joinToString("\n") { if (it.done == null) it.text else "${if (it.done) DONE else OPEN} ${it.text}" }

    fun fromField(s: String): String = s.split('\n').joinToString("\n") { l ->
        if (l.isNotEmpty() && (l[0] == OPEN || l[0] == DONE)) md(NoteLine(l.drop(1).removePrefix(" "), l[0] == DONE)) else l
    }

    /** Ticks or clears line [i] of [md]. */
    fun toggle(md: String, i: Int): String = lines(md).mapIndexed { n, l -> if (n == i && l.done != null) l.copy(done = !l.done) else l }.joinToString("\n", transform = ::md)

    /** Tap on the box at [at] of the field text. */
    fun toggleField(v: TextFieldValue, at: Int): TextFieldValue {
        val c = v.text.getOrNull(at) ?: return v
        if (c != OPEN && c != DONE) return v
        return v.copy(text = v.text.replaceRange(at, at + 1, if (c == OPEN) "$DONE" else "$OPEN"))
    }

    /** Enter was typed: a list goes on; Enter on an empty item ends it. */
    fun typed(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
        val at = new.selection.start
        if (new.text.length != old.text.length + 1 || !new.selection.collapsed || at < 1 || new.text[at - 1] != '\n') return new
        val start = new.text.lastIndexOf('\n', at - 2) + 1
        val prev = new.text.substring(start, at - 1)
        if (prev.isEmpty() || prev[0] != OPEN && prev[0] != DONE) return new
        if (prev.drop(1).isBlank()) return TextFieldValue(new.text.removeRange(start, at), TextRange(start))
        return TextFieldValue(new.text.replaceRange(at, at, "$OPEN "), TextRange(at + 2))
    }

    /** The checklist button: every selected line gets a box, or loses it when all of them have one. */
    fun boxes(v: TextFieldValue): TextFieldValue {
        val t = v.text
        val a = t.lastIndexOf('\n', v.selection.min - 1) + 1
        val b = t.indexOf('\n', v.selection.max).let { if (it < 0) t.length else it }
        val part = t.substring(a, b).split('\n')
        fun boxed(l: String) = l.isNotEmpty() && (l[0] == OPEN || l[0] == DONE)
        val all = part.all(::boxed)
        val out = part.joinToString("\n") { if (all) it.drop(1).removePrefix(" ") else if (boxed(it)) it else "$OPEN $it" }
        val end = (v.selection.max + out.length - (b - a)).coerceIn(a, a + out.length)
        return TextFieldValue(t.replaceRange(a, b, out), TextRange(end))
    }

    /** The line the cursor is on, without its box. */
    fun current(v: TextFieldValue): String {
        val at = v.selection.min.coerceIn(0, v.text.length)
        val a = v.text.lastIndexOf('\n', at - 1) + 1
        val b = v.text.indexOf('\n', at).let { if (it < 0) v.text.length else it }
        return v.text.substring(a, b).trimStart(OPEN, DONE, ' ')
    }
}
