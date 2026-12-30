package vn.noteri.core.design.paper

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import vn.noteri.core.design.PaperColors
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle

/** How strong a printed line or word is: ruling stays far behind the ink, forms read like a real form. */
enum class Print { FAINT, RULE, STRONG, FORM, TEXT, RED, SOFT, HEAD, BUBBLE, TINT, DOT }

/**
 * One sheet being printed. Everything is measured in millimetres of an A4 page (210 wide); the canvas is in page points.
 * [clip] in points: ruling outside it is skipped. [hair] = thinnest line in points (previews need at least one pixel).
 */
class Sheet(private val canvas: Canvas, private val w: Float, h: Float, private val paper: Paper, private val clip: RectF?, private val hair: Float) {
    private val mm = w / WIDTH
    val height = h / mm
    val density = paper.density.factor
    private val dark = PaperColors.isDark(paper.colorIndex)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val type = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)

    private fun argb(p: Print): Int = when (p) {
        Print.FAINT -> (if (dark) Color.White else BLUE).copy(alpha = if (dark) 0.07f else 0.1f)
        Print.RULE -> PaperColors.line(paper.colorIndex)
        Print.STRONG -> (if (dark) Color.White else BLUE).copy(alpha = if (dark) 0.26f else 0.3f)
        Print.FORM -> (if (dark) Color.White else INK).copy(alpha = 0.42f)
        Print.TEXT -> (if (dark) Color.White else INK).copy(alpha = 0.62f)
        Print.RED -> RED.copy(alpha = if (dark) 0.7f else 0.45f)
        Print.SOFT -> (if (dark) Color.White else INK).copy(alpha = 0.6f)
        Print.HEAD -> (if (dark) Color.White else INK).copy(alpha = 0.9f)
        // Answer sheets are printed in rose, so that filled bubbles and ink stand out.
        Print.BUBBLE -> (if (dark) ROSE_DARK else ROSE).copy(alpha = 0.8f)
        Print.DOT -> (if (dark) ROSE_DARK else ROSE).copy(alpha = 0.32f)
        Print.TINT -> (if (dark) ROSE_DARK else ROSE).copy(alpha = if (dark) 0.1f else 0.07f)
    }.toArgb()

    private fun pen(p: Print, width: Float) { stroke.color = argb(p); stroke.strokeWidth = maxOf(width * mm, hair); stroke.pathEffect = null }

    fun hLine(y: Float, x0: Float = 0f, x1: Float = WIDTH, p: Print = Print.RULE, width: Float = 0.2f) {
        val yy = y * mm
        if (clip != null && (yy < clip.top - PAD || yy > clip.bottom + PAD)) return
        pen(p, width); canvas.drawLine(x0 * mm, yy, x1 * mm, yy, stroke)
    }
    fun vLine(x: Float, y0: Float = 0f, y1: Float = height, p: Print = Print.RULE, width: Float = 0.2f) {
        val xx = x * mm
        if (clip != null && (xx < clip.left - PAD || xx > clip.right + PAD)) return
        pen(p, width); canvas.drawLine(xx, y0 * mm, xx, y1 * mm, stroke)
    }
    /** Ruling on whole multiples of [step], so written rows keep one rhythm on every page of a set. */
    fun rules(step: Float, from: Float, to: Float = height, x0: Float = 0f, x1: Float = WIDTH, p: Print = Print.RULE) {
        var n = kotlin.math.ceil(from / step - 0.001f).toInt()
        while (n * step < to) { hLine(n * step, x0, x1, p); n++ }
    }
    fun columns(step: Float, from: Float = step, to: Float = WIDTH, p: Print = Print.RULE) { var x = from; while (x < to) { vLine(x, p = p); x += step } }
    fun dots(step: Float) {
        fill.color = PaperColors.grid(paper.colorIndex).toArgb()
        val r = maxOf(0.28f * mm, hair)
        var y = step
        while (y < height) {
            val yy = y * mm
            if (clip == null || yy in clip.top - PAD..clip.bottom + PAD) {
                var x = step
                while (x < WIDTH) { val xx = x * mm; if (clip == null || xx in clip.left - PAD..clip.right + PAD) canvas.drawCircle(xx, yy, r, fill); x += step }
            }
            y += step
        }
    }
    fun box(x: Float, y: Float, bw: Float, bh: Float, p: Print = Print.FORM, width: Float = 0.3f, r: Float = 0f) {
        pen(p, width); canvas.drawRoundRect(x * mm, y * mm, (x + bw) * mm, (y + bh) * mm, r * mm, r * mm, stroke)
    }
    /** [n] joined squares, for a candidate number. */
    fun cells(x: Float, y: Float, n: Int, size: Float = 6.5f) { box(x, y, n * size, size); for (i in 1 until n) vLine(x + i * size, y, y + size, Print.FORM) }
    fun dashed(y: Float) { pen(Print.FORM, 0.3f); stroke.pathEffect = DashPathEffect(floatArrayOf(2.4f * mm, 1.6f * mm), 0f); canvas.drawLine(0f, y * mm, w, y * mm, stroke); stroke.pathEffect = null }
    /** [size] = letter height class in mm; [align] -1 left, 0 centre, 1 right of [x]; [y] = baseline. */
    fun text(x: Float, y: Float, s: String, size: Float = 3.6f, align: Int = -1, bold: Boolean = false, p: Print = Print.TEXT) {
        type.color = argb(p); type.textSize = size * mm; type.typeface = if (bold) BOLD else REGULAR
        type.textAlign = when (align) { 0 -> Paint.Align.CENTER; 1 -> Paint.Align.RIGHT; else -> Paint.Align.LEFT }
        canvas.drawText(s, x * mm, y * mm, type)
    }
    /** "Họ và tên:" followed by a line to write on, up to [x1]. */
    fun field(x: Float, y: Float, label: String, x1: Float, size: Float = 3.6f) {
        text(x, y, label, size)
        hLine(y + 0.9f, x + type.measureText(label) / mm + 1.5f, x1, Print.FORM, 0.18f)
    }
    fun panel(x: Float, y: Float, bw: Float, bh: Float, p: Print = Print.TINT, r: Float = 1.6f) {
        fill.color = argb(p); canvas.drawRoundRect(x * mm, y * mm, (x + bw) * mm, (y + bh) * mm, r * mm, r * mm, fill)
    }
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, p: Print = Print.TEXT, width: Float = 0.35f) { pen(p, width); canvas.drawLine(x0 * mm, y0 * mm, x1 * mm, y1 * mm, stroke) }
    fun ring(x: Float, y: Float, r: Float, p: Print) { pen(p, 0.26f); canvas.drawCircle(x * mm, y * mm, r * mm, stroke) }
    fun disc(x: Float, y: Float, r: Float, p: Print = Print.HEAD) { fill.color = argb(p); canvas.drawCircle(x * mm, y * mm, r * mm, fill) }
    /** Whether this part of the page (mm) has to be drawn at all. */
    fun shows(x0: Float, y0: Float, x1: Float, y1: Float) = clip == null || y1 * mm >= clip.top - PAD && y0 * mm <= clip.bottom + PAD && x1 * mm >= clip.left - PAD && x0 * mm <= clip.right + PAD
    /** A circle to fill in, with its letter; tiny previews show a soft dot. */
    fun bubble(x: Float, y: Float, s: String, r: Float) {
        if (r * mm < MIN_LETTER) { disc(x, y, r * 0.85f, Print.DOT); return }
        pen(Print.BUBBLE, 0.26f); canvas.drawCircle(x * mm, y * mm, r * mm, stroke)
        // A comma sits low and small in its line: larger and higher, it reads as one.
        if (s == ",") text(x, y + r * 0.3f, s, r * 2.2f, align = 0) else text(x, y + r * 0.44f, s, r * 1.24f, align = 0)
    }

    companion object {
        const val WIDTH = 210f
        private const val PAD = 2f
        /** Bubbles smaller than this (canvas units) have no readable letter. */
        private const val MIN_LETTER = 5f
        private val BLUE = Color(0xFF2F4FD0)
        private val INK = Color(0xFF1B2440)
        private val RED = Color(0xFFC63D2F)
        private val ROSE = Color(0xFFC2486A)
        private val ROSE_DARK = Color(0xFFF0A3B8)
        private val REGULAR: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        private val BOLD: Typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
}

/** Every paper pattern, once, for the page, its cover, the pickers and the exports. New style = one branch here (or in [Forms]). */
object PaperArt {
    const val LINE_MM = 8f
    const val GRID_MM = 5f
    const val OLY_ROW_MM = 10f
    const val MARGIN_MM = 26f
    const val CUE_MM = 62f

    /** Paints the pattern of [paper] over an already coloured page of [w] × [h] points. [page] 0 carries a form's header. */
    fun draw(canvas: Canvas, paper: Paper, w: Float, h: Float, page: Int = 0, clip: RectF? = null, hair: Float = 0f) {
        if (paper.style == PaperStyle.BLANK) return
        val s = Sheet(canvas, w, h, paper, clip, hair)
        val row = LINE_MM * s.density
        when (paper.style) {
            PaperStyle.BLANK -> Unit
            PaperStyle.LINED -> s.rules(row, row * 2)
            PaperStyle.GRID -> { val g = GRID_MM * s.density; s.rules(g, g); s.columns(g) }
            PaperStyle.DOTS -> s.dots(GRID_MM * s.density)
            PaperStyle.MARGIN -> { s.rules(row, row * 2); s.margin(MARGIN_MM) }
            PaperStyle.OLY -> {
                val big = OLY_ROW_MM * s.density; val small = big / 4
                s.rules(small, small, p = Print.FAINT); s.columns(small, p = Print.FAINT)
                s.rules(big, big, p = Print.STRONG); s.columns(big, p = Print.RULE); s.vLine(big * 2, p = Print.RED, width = 0.35f)
            }
            PaperStyle.MILLI -> {
                s.rules(1f, 1f, p = Print.FAINT); s.columns(1f, p = Print.FAINT)
                s.rules(5f, 5f); s.columns(5f); s.rules(10f, 10f, p = Print.STRONG); s.columns(10f, p = Print.STRONG)
            }
            PaperStyle.CORNELL -> {
                val top = row * 3; val foot = s.height - row * 6
                s.rules(row, top + row, foot, CUE_MM); s.hLine(top, p = Print.STRONG, width = 0.4f)
                s.vLine(CUE_MM, top, foot, Print.RED, 0.4f); s.hLine(foot, p = Print.STRONG, width = 0.4f)
                s.text(8f, 7f, "Bài học", 3.4f); s.text(WIDTH - 8f, 7f, "Ngày", 3.4f, align = 1)
                s.text(8f, top + 6f, "Câu hỏi, từ khoá", 3.4f); s.text(8f, foot + 6f, "Tóm tắt bằng lời của mình", 3.4f)
            }
            PaperStyle.MUSIC -> {
                var y = 20f
                while (y + 8f < s.height - 10f) { for (i in 0..4) s.hLine(y + i * 2f, 14f, WIDTH - 14f, Print.STRONG); s.vLine(14f, y, y + 8f, Print.STRONG); s.vLine(WIDTH - 14f, y, y + 8f, Print.STRONG); y += 23f }
            }
            PaperStyle.EXAM_THPT -> Forms.essayExam(s, page)
            PaperStyle.EXAM_CLASS -> Forms.classTest(s, page)
            PaperStyle.ANSWERS_THPT, PaperStyle.ANSWERS_18, PaperStyle.ANSWERS_12, PaperStyle.ANSWERS_HSG, PaperStyle.ANSWERS_50 -> AnswerArt.print(s, AnswerLayouts.of(paper.style)!!)
            PaperStyle.IELTS_TASK1 -> Forms.ieltsWriting(s, 1, page)
            PaperStyle.IELTS_TASK2 -> Forms.ieltsWriting(s, 2, page)
            PaperStyle.IELTS_ANSWERS -> Forms.ieltsAnswers(s)
        }
    }

    /** Height of a written row in mm, 0 where there are none (blank, staves, forms with their own boxes). */
    fun rowMm(paper: Paper): Float = when (paper.style) {
        PaperStyle.BLANK, PaperStyle.MUSIC, PaperStyle.MILLI, PaperStyle.IELTS_ANSWERS,
        PaperStyle.ANSWERS_THPT, PaperStyle.ANSWERS_18, PaperStyle.ANSWERS_12, PaperStyle.ANSWERS_HSG, PaperStyle.ANSWERS_50 -> 0f
        PaperStyle.GRID, PaperStyle.DOTS -> GRID_MM * paper.density.factor
        PaperStyle.OLY -> OLY_ROW_MM * paper.density.factor
        else -> LINE_MM * paper.density.factor
    }
    private const val WIDTH = Sheet.WIDTH
}

/** The red margin of Vietnamese school paper. */
internal fun Sheet.margin(x: Float, from: Float = 0f) { vLine(x, from, height, Print.RED, 0.35f) }
