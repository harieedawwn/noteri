package vn.noteri.feature.text

/** Replace [start]..[end] with [text], then select [selStart]..[selEnd]. */
data class Patch(val start: Int, val end: Int, val text: String, val selStart: Int, val selEnd: Int = selStart)

/** What Enter and the format row do to the Markdown source. Pure functions on the text and the selection. */
object TextPatches {
    /** Enter was just typed and the cursor is at [at], right after the new line break. Continues or ends a list; null = nothing to do. */
    fun afterEnter(text: CharSequence, at: Int, fenced: Boolean = false): Patch? {
        if (fenced || at < 1 || text[at - 1] != '\n') return null
        val start = lineStart(text, at - 1)
        val prev = text.subSequence(start, at - 1).toString()
        val l = Markdown.line(prev)
        if (l.kind != MdKind.BULLET && l.kind != MdKind.NUMBER && l.kind != MdKind.CHECK && l.kind != MdKind.QUOTE) return null
        // Enter on an empty item ends the list instead of adding another empty one.
        if (prev.substring(l.content.coerceAtMost(prev.length)).isBlank()) {
            val rest = lineEnd(text, at)
            return if (rest == at) Patch(start, at, "", start) else null
        }
        val indent = prev.takeWhile { it == ' ' || it == '\t' }
        val head = when (l.kind) {
            MdKind.CHECK -> indent + prev[indent.length] + " [ ] "
            MdKind.NUMBER -> { val d = prev.substring(indent.length).takeWhile { it.isDigit() }; indent + (l.number + 1) + prev[indent.length + d.length] + " " }
            else -> prev.substring(0, l.content)
        }
        return Patch(at, at, head, at + head.length)
    }

    /** Plain → # → ## → ### → plain. */
    fun heading(text: CharSequence, sel: Int): Patch = head(text, sel) { l, _ ->
        if (l.kind != MdKind.HEADING) "# " else if (l.level < 3) "#".repeat(l.level + 1) + " " else ""
    }

    /** Every selected line becomes a list item, or loses its bullet when all of them have one. */
    fun bullets(text: CharSequence, from: Int, to: Int): Patch {
        val a = lineStart(text, from); val b = lineEnd(text, to)
        val lines = text.subSequence(a, b).toString().split('\n')
        val off = lines.all { it.isBlank() || Markdown.line(it).kind == MdKind.BULLET } && lines.any { it.isNotBlank() }
        val out = lines.joinToString("\n") { s -> if (s.isBlank() && lines.size > 1) s else swap(s) { _, _ -> if (off) "" else "- " } }
        val end = a + out.length
        return if (from == to) Patch(a, b, out, (to + end - b).coerceIn(a, end)) else Patch(a, b, out, a, end)
    }

    /** Plain → unticked → ticked → plain. */
    fun check(text: CharSequence, sel: Int): Patch = head(text, sel) { l, _ ->
        if (l.kind != MdKind.CHECK) "- [ ] " else if (!l.checked) "- [x] " else ""
    }

    /** Puts [link] at the selection, apart from the words around it. */
    fun link(text: CharSequence, from: Int, to: Int, link: String): Patch {
        val head = if (from > 0 && !text[from - 1].isWhitespace() && text[from - 1] !in "([\"“") " " else ""
        val tail = if (to < text.length && text[to].isLetterOrDigit()) " " else ""
        val out = head + link + tail
        return Patch(from, to, out, from + out.length)
    }

    /**
     * Wraps the selection in [mark] (`**` or `==`), line by line because marks never cross lines; unwraps when it is
     * already wrapped. Without a selection the word at the cursor is used, or an empty pair to type into.
     */
    fun wrap(text: CharSequence, from: Int, to: Int, mark: String): Patch {
        val w = mark.length
        var a = from; var b = to
        if (a == b) {
            while (a > 0 && !text[a - 1].isWhitespace() && text[a - 1] != '=' && text[a - 1] != '*') a--
            while (b < text.length && !text[b].isWhitespace() && text[b] != '=' && text[b] != '*') b++
            if (a == b) return if (marked(text, a, b, mark)) Patch(a - w, b + w, "", a - w) else Patch(a, a, mark + mark, a + w)
        }
        while (a < b && text[a].isWhitespace()) a++
        while (b > a && text[b - 1].isWhitespace()) b--
        if (a == b) return Patch(from, to, text.subSequence(from, to).toString(), from, to)
        if (marked(text, a, b, mark)) return Patch(a - w, b + w, text.subSequence(a, b).toString(), a - w, b - w)
        val inner = text.subSequence(a, b).toString()
        if ('\n' !in inner && inner.length > 2 * w && inner.startsWith(mark) && inner.endsWith(mark) && inner.indexOf(mark, w) == inner.length - w) {
            return inner.substring(w, inner.length - w).let { Patch(a, b, it, a, a + it.length) }
        }
        val first = lineStart(text, a)
        val out = StringBuilder()
        for ((i, s) in inner.split('\n').withIndex()) {
            if (i > 0) out.append('\n')
            // Only the text of a list item or heading is wrapped, never its marker.
            val lead = if (i == 0) text.subSequence(first, a).toString() else ""
            val skip = (Markdown.line(lead + s).content - lead.length).coerceIn(0, s.length)
            val body = s.substring(skip); val t = body.trim()
            if (t.isEmpty()) out.append(s) else {
                val at = body.indexOf(t)
                out.append(s, 0, skip + at).append(mark).append(t.replace(mark, "")).append(mark).append(body, at + t.length, body.length)
            }
        }
        val single = '\n' !in inner
        return if (single) Patch(a, b, out.toString(), a + w, a + out.length - w) else Patch(a, b, out.toString(), a, a + out.length)
    }

    private fun marked(text: CharSequence, a: Int, b: Int, mark: String) = a >= mark.length && b + mark.length <= text.length &&
        text.subSequence(a - mark.length, a).toString() == mark && text.subSequence(b, b + mark.length).toString() == mark

    private fun head(text: CharSequence, sel: Int, next: (MdLine, String) -> String): Patch {
        val a = lineStart(text, sel); val b = lineEnd(text, sel)
        val s = text.subSequence(a, b).toString()
        val out = swap(s, next)
        return Patch(a, b, out, (sel + out.length - s.length).coerceIn(a, a + out.length))
    }

    /** Replaces the marker of a line; the indent of list items stays. */
    private fun swap(s: String, next: (MdLine, String) -> String): String {
        val l = Markdown.line(s)
        val m = next(l, s)
        val indent = if (m.startsWith("#")) "" else s.takeWhile { it == ' ' || it == '\t' }
        val from = if (l.kind == MdKind.PARA || l.kind == MdKind.BLANK || l.kind == MdKind.FENCE) indent.length.coerceAtMost(s.length) else l.content
        return indent + m + s.substring(from)
    }

    fun lineStart(text: CharSequence, at: Int): Int { var i = at; while (i > 0 && text[i - 1] != '\n') i--; return i }
    fun lineEnd(text: CharSequence, at: Int): Int { var i = at; while (i < text.length && text[i] != '\n') i++; return i }
}

/** Undo steps of the text editor. Typing joins into words, so one undo takes back a word and not a letter. */
class TextHistory {
    class Step(val start: Int, val before: String, val after: String, val at: Long)

    private val undo = ArrayDeque<Step>(); private val redo = ArrayDeque<Step>()
    private var chars = 0L
    private var sealed = false
    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()

    /** [join] = part of the same action as the last step (the list marker after Enter). */
    fun record(start: Int, before: String, after: String, at: Long, join: Boolean = false) {
        if (before == after) return
        redo.clear()
        val s = Step(start, before, after, at)
        val last = undo.lastOrNull()
        val merged = if (last != null && (join || !sealed && typing(last, s))) merge(last, s) else null
        if (merged != null) { undo.removeLast(); chars -= size(last!!) }
        undo.addLast(merged ?: s); chars += size(undo.last())
        sealed = false
        while (undo.size > 1 && (undo.size > MAX_STEPS || chars > MAX_CHARS)) chars -= size(undo.removeFirst())
    }

    /** The next change starts a new step (after a button, a paste or a cursor jump). */
    fun seal() { sealed = true }

    /** The step to take back: replace its `after` with its `before`. */
    fun undo(): Step? = undo.removeLastOrNull()?.also { chars -= size(it); redo.addLast(it); sealed = true }
    fun redo(): Step? = redo.removeLastOrNull()?.also { undo.addLast(it); chars += size(it); sealed = true }

    private fun size(s: Step) = (s.before.length + s.after.length).toLong()

    private fun typing(a: Step, b: Step): Boolean {
        if (b.at - a.at > PAUSE_MS || '\n' in b.after || '\n' in b.before || '\n' in a.after || b.after.length > WORD || a.after.length > WORD * 4) return false
        // A new word after a space is a new step.
        return !(a.after.lastOrNull()?.isWhitespace() == true && b.after.firstOrNull()?.isWhitespace() == false && b.before.isEmpty())
    }

    /** One step that does [a] then [b]; null when they do not touch. */
    private fun merge(a: Step, b: Step): Step? {
        val aEnd = a.start + a.after.length; val bEnd = b.start + b.before.length
        if (b.start > aEnd || bEnd < a.start) return null
        val pre = if (b.start < a.start) b.before.substring(0, a.start - b.start) else ""
        val post = if (bEnd > aEnd) b.before.substring(aEnd - b.start) else ""
        val head = if (b.start > a.start) a.after.substring(0, b.start - a.start) else ""
        val tail = if (bEnd < aEnd) a.after.substring(bEnd - a.start) else ""
        return Step(minOf(a.start, b.start), pre + a.before + post, head + b.after + tail, b.at)
    }

    private companion object {
        const val PAUSE_MS = 1500L
        const val WORD = 24
        const val MAX_STEPS = 400
        const val MAX_CHARS = 4_000_000L
    }
}
