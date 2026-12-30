package vn.noteri.core.design.paper

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import kotlin.math.sin

/**
 * A few lines of made-up handwriting for the paper preview, in millimetres of an A4 page, sitting on the ruling of [Paper] so its spacing
 * can be judged. Letters are single pen moves: e n u l g, "i" with its dot, "^" and "'" are Vietnamese marks above the letter before.
 */
object SampleInk {
    private val LINES = listOf(
        listOf("den", "l^e'n", "nue"), listOf("une", "gie^n", "lue'n", "en", "nhe"), listOf("li^en", "nu", "elu^e", "gen'"),
        listOf("nen", "ule'", "nien", "ne^u"), listOf("gu^en", "le", "nuel"), listOf("ene", "lu'n", "ge^ne", "uln"), listOf("nie^n", "gle"),
    )
    private const val LETTER_MM = 2.7f

    /** Null where writing would say nothing (printed forms). [dots] receives small filled marks. */
    fun path(paper: Paper, heightMm: Float): Path? {
        val row = PaperArt.rowMm(paper)
        val p = Path()
        when (paper.style) {
            PaperStyle.MILLI -> graph(p)
            PaperStyle.MUSIC -> return null
            PaperStyle.CORNELL -> {
                text(p, row, 5, 6, PaperArt.CUE_MM + 6f, 200f, heightMm)
                line(p, listOf("nie", "en"), 8f, 5 * row, letter(row), PaperArt.CUE_MM - 4f)
                line(p, listOf("lu^en"), 8f, 8 * row, letter(row), PaperArt.CUE_MM - 4f)
            }
            PaperStyle.BLANK -> text(p, 11f, 3, 5, 18f, 182f, heightMm)
            PaperStyle.OLY -> text(p, row, 3, 5, row * 2.25f, 200f, heightMm)
            PaperStyle.MARGIN -> text(p, row, 4, 6, PaperArt.MARGIN_MM + 5f, 198f, heightMm)
            PaperStyle.LINED -> text(p, row, 4, 6, 16f, 194f, heightMm)
            PaperStyle.GRID, PaperStyle.DOTS -> text(p, row * 2, 3, 5, row * 2, 196f, heightMm)
            else -> return null
        }
        return p
    }

    /** Note heads (centre in mm) for the staves. */
    fun notes(paper: Paper): List<Offset> = if (paper.style != PaperStyle.MUSIC) emptyList()
        else listOf(6f, 5f, 4f, 2f, 3f, 5f, 7f, 4f).mapIndexed { i, step -> Offset(32f + i * 19f, 43f + step) }

    private fun letter(row: Float) = minOf(LETTER_MM, row * 0.4f)

    private fun text(p: Path, row: Float, from: Int, count: Int, x0: Float, x1: Float, heightMm: Float) {
        for (i in 0 until count) { val y = (from + i) * row; if (y < heightMm - row) line(p, LINES[i % LINES.size], x0 + if (i == 0) 0f else 0.4f * (i % 3), y, letter(row), x1) }
    }

    private fun line(p: Path, words: List<String>, x0: Float, y: Float, h: Float, x1: Float) {
        var x = x0
        for (w in words) {
            if (x + w.length * h * 0.9f > x1) return
            x = word(p, w, x, y - h * 0.06f, h) + h * 1.5f
        }
    }

    /** One joined word on the baseline [y]; [h] = height of a small letter. Returns where it ends. */
    private fun word(p: Path, s: String, x0: Float, y: Float, h: Float): Float {
        var x = x0; val marks = ArrayList<Pair<Char, Float>>()
        p.moveTo(x, y - h * 0.25f)
        for (ch in s) {
            val w = h * when (ch) { 'l' -> 0.8f; 'e' -> 0.85f; 'i' -> 0.6f; 'h', 'd', 'g' -> 1.05f; else -> 1.15f }
            when (ch) {
                '^', '\'' -> { marks += ch to x - h * 0.55f; continue }
                'e' -> { p.cubicTo(x + w * 0.95f, y - h * 0.35f, x + w * 0.9f, y - h * 1.12f, x + w * 0.48f, y - h * 1.02f); p.cubicTo(x + w * 0.1f, y - h * 0.9f, x + w * 0.2f, y + h * 0.16f, x + w, y - h * 0.22f) }
                'l' -> { p.cubicTo(x + w * 1.05f, y - h * 0.9f, x + w * 1.1f, y - h * 2.3f, x + w * 0.7f, y - h * 2.2f); p.cubicTo(x + w * 0.3f, y - h * 2f, x + w * 0.1f, y + h * 0.2f, x + w, y - h * 0.22f) }
                'g' -> {
                    p.cubicTo(x + w * 0.05f, y - h * 1.1f, x + w * 0.5f, y - h * 1.15f, x + w * 0.72f, y - h * 0.92f); p.cubicTo(x + w * 0.2f, y + h * 0.2f, x + w * 0.1f, y + h * 0.02f, x + w * 0.72f, y - h * 0.8f)
                    p.cubicTo(x + w * 0.62f, y + h * 1.3f, x + w * 0.05f, y + h * 1.2f, x + w * 0.2f, y + h * 0.75f); p.quadraticTo(x + w * 0.5f, y + h * 0.2f, x + w, y - h * 0.22f)
                }
                'i' -> { p.quadraticTo(x + w * 0.4f, y - h * 0.6f, x + w * 0.5f, y - h); p.cubicTo(x + w * 0.35f, y, x + w * 0.4f, y + h * 0.12f, x + w, y - h * 0.22f); marks += '.' to x + w * 0.55f }
                'u' -> {
                    p.quadraticTo(x + w * 0.15f, y - h * 0.7f, x + w * 0.24f, y - h); p.cubicTo(x + w * 0.1f, y + h * 0.1f, x + w * 0.45f, y + h * 0.2f, x + w * 0.72f, y - h)
                    p.cubicTo(x + w * 0.62f, y - h * 0.1f, x + w * 0.7f, y + h * 0.12f, x + w, y - h * 0.22f)
                }
                'd', 'h' -> {
                    p.cubicTo(x + w * 0.6f, y - h * 1f, x + w * 0.5f, y - h * 2.2f, x + w * 0.3f, y - h * 2f); p.lineTo(x + w * 0.18f, y)
                    p.cubicTo(x + w * 0.3f, y - h * 1.1f, x + w * 0.85f, y - h * 1.3f, x + w * 0.7f, y - h * 0.3f); p.quadraticTo(x + w * 0.7f, y + h * 0.08f, x + w, y - h * 0.22f)
                }
                else -> {
                    p.quadraticTo(x + w * 0.1f, y - h * 0.9f, x + w * 0.2f, y - h * 0.95f); p.lineTo(x + w * 0.14f, y)
                    p.cubicTo(x + w * 0.3f, y - h * 1.15f, x + w * 0.85f, y - h * 1.35f, x + w * 0.7f, y - h * 0.3f); p.quadraticTo(x + w * 0.68f, y + h * 0.08f, x + w, y - h * 0.22f)
                }
            }
            x += w
        }
        for ((m, at) in marks) when (m) {
            '^' -> { p.moveTo(at - h * 0.35f, y - h * 1.35f); p.lineTo(at + h * 0.02f, y - h * 1.7f); p.lineTo(at + h * 0.36f, y - h * 1.32f) }
            '\'' -> { p.moveTo(at + h * 0.05f, y - h * 1.45f); p.lineTo(at + h * 0.4f, y - h * 1.95f) }
            else -> { p.moveTo(at, y - h * 1.5f); p.lineTo(at + h * 0.06f, y - h * 1.55f) }
        }
        return x
    }

    /** Axes and a curve for graph paper. */
    private fun graph(p: Path) {
        p.moveTo(30f, 128f); p.lineTo(30f, 40f); p.moveTo(27f, 46f); p.lineTo(30f, 40f); p.lineTo(33f, 46f)
        p.moveTo(24f, 90f); p.lineTo(186f, 90f); p.moveTo(180f, 87f); p.lineTo(186f, 90f); p.lineTo(180f, 93f)
        for (i in 0..70) { val x = 30f + i * 2f; val y = 90f - 30f * sin(i / 70f * 4f * Math.PI.toFloat()); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
    }
}
