package vn.noteri.core.design.paper

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import vn.noteri.core.design.PaperColors

/** Prints an empty answer sheet from its [AnswerLayout]. */
internal object AnswerArt {
    private const val L = AnswerSheetBuilder.LEFT
    private const val CORNER = 5f

    fun print(s: Sheet, a: AnswerLayout) {
        for (x in floatArrayOf(8f, Sheet.WIDTH - 8f - CORNER)) for (y in floatArrayOf(8f, s.height - 8f - CORNER)) s.panel(x, y, CORNER, CORNER, Print.HEAD, 0f)
        head(s, a)
        for (b in a.boxes) if (s.shows(b.x, b.y, b.x + b.w, b.y + b.h)) s.panel(b.x, b.y, b.w, b.h)
        for (c in a.cells) if (s.shows(c.x, c.y, c.x + c.w, c.y + c.h)) s.box(c.x, c.y, c.w, c.h, Print.BUBBLE, 0.22f)
        for (t in a.texts) if (s.shows(0f, t.y - t.size * 1.2f, Sheet.WIDTH, t.y + t.size)) s.text(t.x, t.y, t.text, t.size, t.align, t.bold, if (t.soft) Print.SOFT else Print.HEAD)
        for (b in a.bubbles) if (s.shows(b.x - b.r, b.y - b.r, b.x + b.r, b.y + b.r)) s.bubble(b.x, b.y, b.label, b.r)
    }

    private fun head(s: Sheet, a: AnswerLayout) {
        val r = a.headRight
        s.text(L, 14f, "Phiếu trả lời trắc nghiệm", 5.4f, bold = true, p = Print.HEAD)
        s.text(L, 19.2f, a.spec.note, 3.1f, p = Print.SOFT)
        val y = a.headBottom - 14f
        // The three lines to write on share the room above the "cách tô" box.
        val step = (y - 19.2f - 4f) / 3
        s.field(L, 19.2f + step, "Họ và tên", r); s.field(L, 19.2f + step * 2, "Lớp", L + (r - L) * 0.42f); s.field(L + (r - L) * 0.46f, 19.2f + step * 2, "Ngày", r); s.field(L, 19.2f + step * 3, "Môn", r)
        s.panel(L, y, r - L, 14f)
        s.text(L + 2.4f, y + 5.4f, "Cách tô", 3.2f, bold = true, p = Print.HEAD)
        s.disc(L + 19f, y + 4.3f, 1.9f); s.text(L + 22.2f, y + 5.4f, "Đúng", 3f)
        var x = L + 37f; val cy = y + 4.3f
        s.ring(x, cy); s.line(x - 1.3f, cy - 1.3f, x + 1.3f, cy + 1.3f); s.line(x - 1.3f, cy + 1.3f, x + 1.3f, cy - 1.3f)
        x += 5.4f; s.ring(x, cy); s.line(x - 1f, cy, x - 0.2f, cy + 1f); s.line(x - 0.2f, cy + 1f, x + 1.2f, cy - 1f)
        x += 5.4f; s.ring(x, cy); s.disc(x, cy, 0.9f)
        s.text(x + 3.2f, y + 5.4f, "Sai", 3f)
        s.text(L + 2.4f, y + 11.2f, "Chạm một ô để tô, chạm lại để bỏ.", 3f, p = Print.SOFT)
    }

    private fun Sheet.ring(x: Float, y: Float) = ring(x, y, 1.9f, Print.TEXT)
}

/**
 * Draws what was filled in on top of a printed sheet: solid bubbles, the chosen digits in the write boxes and how many
 * questions of each part are answered. One instance per thread (reuses its paint).
 */
class MarkPainter {
    private val solid = Paint(Paint.ANTI_ALIAS_FLAG)
    private val type = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)

    /** [values] = chosen value per group of [a], -1 = none; [tally] = "12/18" per part. [w] = page width in points. */
    fun draw(canvas: Canvas, a: AnswerLayout, values: IntArray, tally: List<String>, colorIndex: Int, w: Float, clip: RectF?) {
        val mm = w / Sheet.WIDTH; val color = argb(colorIndex)
        solid.color = color; type.color = color; type.typeface = BOLD
        for (i in a.bubbles.indices) {
            val b = a.bubbles[i]
            if (values[b.group] != b.value || clip != null && !clip.intersects((b.x - b.r) * mm, (b.y - b.r) * mm, (b.x + b.r) * mm, (b.y + b.r) * mm)) continue
            canvas.drawCircle(b.x * mm, b.y * mm, (b.r + EDGE) * mm, solid)
        }
        type.textAlign = Paint.Align.CENTER
        for (i in a.cells.indices) {
            val c = a.cells[i]; val v = values[c.group]
            if (v < 0) continue
            type.textSize = c.h * 0.74f * mm
            canvas.drawText(AnswerLayout.symbol(v), (c.x + c.w / 2) * mm, (c.y + c.h * 0.76f) * mm, type)
        }
        type.textAlign = Paint.Align.RIGHT; type.textSize = TALLY * mm
        for (i in a.parts.indices) { val p = a.parts[i]; canvas.drawText(tally[i], p.right * mm, p.y * mm, type) }
    }

    companion object {
        /** Covers the printed outline too. */
        private const val EDGE = 0.13f
        private const val TALLY = 3.4f
        private val PENCIL = Color(0xFF1F2A44).toArgb()
        private val CHALK = Color(0xFFF4F1EA).toArgb()
        private val BOLD: Typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        fun argb(colorIndex: Int): Int = if (PaperColors.isDark(colorIndex)) CHALK else PENCIL
    }
}
