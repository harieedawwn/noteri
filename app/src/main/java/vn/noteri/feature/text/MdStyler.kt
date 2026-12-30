package vn.noteri.feature.text

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.Spannable
import android.text.Spanned
import android.text.TextPaint
import android.text.style.LeadingMarginSpan
import android.text.style.MetricAffectingSpan

/** Colours and fonts of styled Markdown. The editor fills it from the theme, the PDF export from paper colours. */
data class MdLook(
    val ink: Int, val dim: Int, val accent: Int, val cloze: Int, val code: Int,
    val regular: Typeface, val bold: Typeface, val mono: Typeface,
    /** Pixels (or points) per step of indent. */
    val indent: Int,
)

/** Marks the spans this file owns, so restyling removes them and nothing else (the keyboard's composing span stays). */
interface MdStyle

/** One look for a stretch of text. A single span class keeps the span count (and the work per keystroke) low. */
class MdTextSpan(
    private val size: Float = 1f, private val face: Typeface? = null, private val color: Int = 0, private val back: Int = 0,
    private val skew: Float = 0f, private val strike: Boolean = false,
) : MetricAffectingSpan(), MdStyle {
    override fun updateMeasureState(p: TextPaint) {
        if (size != 1f) p.textSize *= size
        if (face != null) p.typeface = face
        if (skew != 0f) p.textSkewX = skew
    }
    override fun updateDrawState(p: TextPaint) {
        updateMeasureState(p)
        if (color != 0) p.color = color
        if (back != 0) p.bgColor = back
        if (strike) p.isStrikeThruText = true
    }
}

/** Indent of lists and quotes: [first] for the first row, [rest] for the wrapped rows; quotes get a bar. */
class MdMarginSpan(private val first: Int, private val rest: Int, private val bar: Int = 0) : LeadingMarginSpan, MdStyle {
    override fun getLeadingMargin(firstLine: Boolean) = if (firstLine) first else rest
    override fun drawLeadingMargin(
        c: Canvas, p: Paint, x: Int, dir: Int, top: Int, baseline: Int, bottom: Int, text: CharSequence, start: Int, end: Int, first: Boolean, layout: Layout?,
    ) {
        if (bar == 0) return
        val old = p.color; val style = p.style
        p.color = bar; p.style = Paint.Style.FILL
        c.drawRect(x.toFloat(), top.toFloat(), x + dir * rest * BAR, bottom.toFloat(), p)
        p.color = old; p.style = style
    }
    private companion object { const val BAR = 0.18f }
}

/** Live styling of the Markdown source: marks stay visible but dim. Works on any [Spannable], line by line. */
class MdStyler(val look: MdLook) {
    /** Styles all of [t]; safe off the main thread while no view shows [t]. */
    fun all(t: Spannable) { lines(t, 0, t.length) }

    /**
     * Restyles the lines that [from]..[to] touches and returns that range. [toEnd] when a ``` line came or went:
     * everything after it changes meaning.
     */
    fun lines(t: Spannable, from: Int, to: Int, toEnd: Boolean = false): IntRange {
        val a = TextPatches.lineStart(t, from.coerceIn(0, t.length))
        val b = if (toEnd) t.length else TextPatches.lineEnd(t, to.coerceIn(0, t.length))
        for (s in t.getSpans(a, b, MdStyle::class.java)) {
            // A span that only touches the edge belongs to the neighbouring line.
            val s0 = t.getSpanStart(s); val s1 = t.getSpanEnd(s)
            if (s1 > a && s0 < b || s0 == s1 || s0 >= a && s1 <= b) t.removeSpan(s)
        }
        var fenced = fencedAt(t, a)
        var i = a
        while (i <= b) {
            val e = TextPatches.lineEnd(t, i)
            val s = t.subSequence(i, e).toString()
            val l = Markdown.line(s, fenced)
            if (l.kind == MdKind.FENCE) fenced = !fenced
            if (e > i) style(t, i, e, l)
            i = e + 1
        }
        return a..b
    }

    private fun style(t: Spannable, a: Int, e: Int, l: MdLine) {
        fun set(from: Int, to: Int, s: MdStyle) { if (to > from) t.setSpan(s, from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        val body = (a + l.content).coerceAtMost(e)
        when (l.kind) {
            MdKind.HEADING -> { set(a, e, heading(l.level)); set(a, body, MdTextSpan(color = look.dim)) }
            MdKind.BULLET, MdKind.NUMBER, MdKind.CHECK -> {
                set(a, e, MdMarginSpan(0, (look.indent * MARKER_CHAR * l.content).toInt()))
                set(a, body, MdTextSpan(color = if (l.kind == MdKind.CHECK && l.checked) look.dim else look.accent))
                if (l.checked) set(body, e, MdTextSpan(color = look.dim, strike = true))
            }
            MdKind.QUOTE -> { set(a, e, MdMarginSpan(look.indent, look.indent, look.accent)); set(a, e, MdTextSpan(color = look.dim, skew = SKEW)) }
            MdKind.CODE -> set(a, e, MdTextSpan(size = CODE_SIZE, face = look.mono, back = look.code))
            MdKind.FENCE -> set(a, e, MdTextSpan(size = CODE_SIZE, face = look.mono, color = look.dim))
            else -> Unit
        }
        for (m in l.spans) {
            set(a + m.start, a + m.end, mark(m.mark))
            set(a + m.start, a + m.innerStart, MdTextSpan(color = look.dim)); set(a + m.innerEnd, a + m.end, MdTextSpan(color = look.dim))
        }
        for (x in l.escapes) set(a + x, a + x + 1, MdTextSpan(color = look.dim))
    }

    fun heading(level: Int) = MdTextSpan(size = HEADING[(level - 1).coerceIn(0, HEADING.lastIndex)], face = look.bold)

    fun mark(m: MdMark) = when (m) {
        MdMark.BOLD -> MdTextSpan(face = look.bold)
        MdMark.ITALIC -> MdTextSpan(skew = SKEW)
        MdMark.CODE -> MdTextSpan(size = CODE_SIZE, face = look.mono, back = look.code)
        MdMark.CLOZE -> MdTextSpan(back = look.cloze)
        MdMark.LINK -> MdTextSpan(face = look.bold, color = look.accent)
    }

    companion object {
        const val SKEW = -0.2f
        const val CODE_SIZE = 0.92f
        /** Average width of a marker character in indent steps, so wrapped rows start under the text. */
        private const val MARKER_CHAR = 0.22f
        val HEADING = floatArrayOf(1.6f, 1.35f, 1.18f, 1.08f, 1f, 1f)

        /** Whether the line starting at [at] lies inside a ``` block. One pass over the line starts, no allocation. */
        fun fencedAt(t: CharSequence, at: Int): Boolean {
            var inside = false; var i = 0
            while (i < at) {
                if (Markdown.isFence(t, i, t.length)) inside = !inside
                while (i < at && t[i] != '\n') i++
                i++
            }
            return inside
        }

        /** Whether one of the lines touching [from]..[to] is a ``` line. */
        fun hasFence(t: CharSequence, from: Int, to: Int): Boolean {
            var i = TextPatches.lineStart(t, from)
            while (i <= to) { if (Markdown.isFence(t, i, TextPatches.lineEnd(t, i))) return true; i = TextPatches.lineEnd(t, i) + 1 }
            return false
        }
    }
}
