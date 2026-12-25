package vn.noteri.feature.text

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import java.io.OutputStream

/** Markdown → A4 pages with the app font and page numbers. Layout and drawing are separate from the PDF file so they can be tested. */
class TextPdf(private val look: MdLook) {
    /** Rows [from]..[to] (exclusive) of one laid-out block, drawn with their top at [y]. */
    private class Piece(val block: StaticLayout, val from: Int, val to: Int, val y: Float)

    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = SIZE; typeface = look.regular; color = look.ink }
    private val foot = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = FOOT; typeface = look.regular; color = look.dim; textAlign = Paint.Align.CENTER }
    private val styler = MdStyler(look)
    private val pages = ArrayList<MutableList<Piece>>()

    val pageCount get() = pages.size

    /** Lays [source] out; call before [draw] or [write]. */
    fun layout(source: String): TextPdf {
        pages.clear(); pages += ArrayList<Piece>()
        var y = TOP
        for ((s, l) in Markdown.parse(source)) {
            if (l.kind == MdKind.FENCE) continue
            if (l.kind == MdKind.BLANK) { y += BLANK; continue }
            val t = styled(s, l)
            val block = StaticLayout.Builder.obtain(t, 0, t.length, text, (W - 2 * SIDE).toInt()).setLineSpacing(0f, LEADING).build()
            if (l.kind == MdKind.HEADING && pages.last().isNotEmpty()) {
                y += BLANK
                // A heading never stands alone at the foot of a page.
                if (y + block.height + 2 * SIZE * LEADING > BOTTOM) { pages += ArrayList<Piece>(); y = TOP }
            }
            var row = 0
            while (row < block.lineCount) {
                val top = block.getLineTop(row)
                var end = row
                while (end < block.lineCount && y + block.getLineBottom(end) - top <= BOTTOM) end++
                if (end == row) {
                    if (y > TOP) { pages += ArrayList<Piece>(); y = TOP; continue }
                    end = row + 1
                }
                pages.last() += Piece(block, row, end, y)
                y += block.getLineBottom(end - 1) - top
                row = end
            }
            y += GAP
        }
        return this
    }

    fun draw(c: Canvas, page: Int) {
        for (p in pages[page]) {
            c.save()
            val top = p.block.getLineTop(p.from).toFloat()
            c.clipRect(0f, p.y, W, p.y + p.block.getLineBottom(p.to - 1) - top)
            c.translate(SIDE, p.y - top)
            p.block.draw(c)
            c.restore()
        }
        c.drawText("${page + 1}", W / 2, H - BOTTOM_FOOT, foot)
    }

    fun write(out: OutputStream) {
        val pdf = PdfDocument()
        try {
            for (i in pages.indices) {
                val p = pdf.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), i + 1).create())
                draw(p.canvas, i)
                pdf.finishPage(p)
            }
            pdf.writeTo(out)
        } finally { pdf.close() }
    }

    private fun styled(s: String, l: MdLine): SpannableStringBuilder {
        val b = SpannableStringBuilder()
        fun span(from: Int, x: Any) { if (b.length > from) b.setSpan(x, from, b.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        val head = when (l.kind) {
            MdKind.BULLET -> if (l.level % 2 == 0) "•" else "–"
            MdKind.NUMBER -> "${l.number}."
            MdKind.CHECK -> if (l.checked) "☑" else "☐"
            else -> null
        }
        if (head != null) b.append(head).append("  ")
        for (r in Markdown.runs(s, l)) {
            val from = b.length
            b.append(r.text)
            for (m in r.marks) span(from, styler.mark(m))
        }
        when (l.kind) {
            MdKind.HEADING -> span(0, styler.heading(l.level))
            MdKind.QUOTE -> { span(0, MdMarginSpan(look.indent, look.indent, look.accent)); span(0, MdTextSpan(color = look.dim, skew = MdStyler.SKEW)) }
            else -> if (head != null) { val x = look.indent * l.level; span(0, MdMarginSpan(x, x + text.measureText("$head  ").toInt())) }
        }
        return b
    }

    companion object {
        const val W = 595f
        const val H = 842f
        const val SIZE = 11.5f
        private const val FOOT = 9f
        private const val SIDE = 56f
        private const val TOP = 56f
        private const val BOTTOM = H - 64f
        private const val BOTTOM_FOOT = 32f
        private const val LEADING = 1.25f
        private const val GAP = 4f
        private const val BLANK = 7f
    }
}
