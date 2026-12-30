package vn.noteri.core.design.paper

import kotlin.math.ceil

/**
 * Lays an [AnswerSpec] out on A4 (mm). Rows get whatever height the page has left after titles and boxes, so every
 * format prints its bubbles as large as the page allows.
 */
internal class AnswerSheetBuilder(private val spec: AnswerSpec) {
    private val bubbles = ArrayList<Bubble>(); private val groups = ArrayList<AnswerGroup>(); private val parts = ArrayList<SheetPart>()
    private val boxes = ArrayList<SheetBox>(); private val cells = ArrayList<SheetCell>(); private val texts = ArrayList<SheetText>()

    fun build(): AnswerLayout {
        val rows = if (spec.side) 4.6f else 5.2f
        val cp = if (spec.candidate > 6) 6f else 6.4f
        val codeW = spec.code * cp + PAD * 2; val candW = spec.candidate * cp + PAD * 2
        digits("Số báo danh", "s", RIGHT - codeW - GAP * 2 - candW, candW, spec.candidate, cp, rows)
        digits("Mã đề", "m", RIGHT - codeW, codeW, spec.code, cp, rows)
        val headBottom = TOP + DIGITS_HEAD + rows * 10 + PAD
        if (spec.side) side(headBottom + GAP * 2) else stacked(headBottom + GAP * 2)
        return AnswerLayout(spec, bubbles, groups, parts, boxes, cells, texts, RIGHT - codeW - GAP * 5.5f - candW, headBottom)
    }

    /** One part under the other over the whole width. */
    private fun stacked(top: Float) {
        val perCol = ceil(spec.one / spec.columns.toFloat()).toInt()
        val n = perCol + (if (spec.two > 0) 4 else 0) + (if (spec.three > 0) 12 else 0)
        var fixed = TITLE + PAD * 2 + fives(perCol)
        if (spec.two > 0) fixed += GAP * 1.5f + TITLE + PAD * 2 + HEAD_TWO
        if (spec.three > 0) fixed += GAP * 1.5f + TITLE + PAD * 2 + HEAD_THREE
        val pitch = minOf((BOTTOM - top - fixed) / n, MAX_PITCH)
        val r = minOf(pitch, if (spec.three > 0) threeCp(RIGHT - LEFT, spec.three) else pitch) * FILL
        var y = title(1, LEFT, RIGHT, top)
        y = one(LEFT, RIGHT, y, spec.columns, perCol, pitch, r)
        if (spec.two > 0) { y = title(2, LEFT, RIGHT, y + GAP * 1.5f); y = two(LEFT, RIGHT, y, 0, spec.two, pitch, r) }
        if (spec.three > 0) { y = title(3, LEFT, RIGHT, y + GAP * 1.5f); three(LEFT, RIGHT, y, 0, spec.three, pitch, r) }
    }

    /** Part 1 down the left side, parts 2 and 3 in two bands each beside it. */
    private fun side(top: Float) {
        val blocks = 4; val per = spec.one / blocks; val split = LEFT + 37f; val x = split + 4f
        val left = (BOTTOM - top - TITLE - blocks * PAD * 2 - (blocks - 1) * GAP - blocks * fives(per)) / spec.one
        val right = (BOTTOM - top - TITLE * 2 - GAP * 1.5f - 2 * (PAD * 2 + HEAD_TWO) - 2 * (PAD * 2 + HEAD_THREE) - 2 * GAP) / 32
        val r = minOf(left, right, threeCp(RIGHT - x, spec.three / 2)) * FILL
        var y = title(1, LEFT, split, top, note = false)
        for (i in 0 until blocks) y = one(LEFT, split, y, 1, per, left, r, from = i * per) + GAP
        y = title(2, x, RIGHT, top)
        for (i in 0..1) y = two(x, RIGHT, y, i * spec.two / 2, spec.two / 2, right, r) + GAP
        y = title(3, x, RIGHT, y + GAP * 0.5f)
        for (i in 0..1) y = three(x, RIGHT, y, i * spec.three / 2, spec.three / 2, right, r) + GAP
    }

    private fun title(part: Int, x0: Float, x1: Float, y: Float, note: Boolean = true): Float {
        texts += SheetText(x0, y + 4f, NAMES[part - 1], 4f, bold = true)
        if (note) texts += SheetText(x0 + 17.5f, y + 4f, NOTES[part - 1], 3.2f, soft = true)
        parts += SheetPart(part, listOf(spec.one, spec.two, spec.three)[part - 1], x1, y + 4f)
        return y + TITLE
    }

    private fun digits(label: String, key: String, x: Float, w: Float, n: Int, cp: Float, rows: Float) {
        boxes += SheetBox(x, TOP, w, DIGITS_HEAD + rows * 10 + PAD)
        texts += SheetText(x + w / 2, TOP + 4.2f, label, 3.2f, align = 0, bold = true)
        val r = minOf(cp, rows) * FILL
        for (c in 0 until n) {
            val g = group("$key$c", 0, if (key == "s") 0 else 1, c); val cx = x + PAD + cp * (c + 0.5f)
            cell(cx - cp / 2, TOP + 5.6f, cp, 6.2f, g)
            for (d in 0..9) bubble(cx, TOP + DIGITS_HEAD + rows * (d + 0.5f), r, g, d, AnswerLayout.DIGITS[d])
        }
    }

    private fun one(x0: Float, x1: Float, y: Float, cols: Int, per: Int, pitch: Float, r: Float, from: Int = 0): Float {
        val w = (x1 - x0 - (cols - 1) * GAP) / cols; val h = PAD * 2 + per * pitch + fives(per)
        val room = w - NUMBER - PAD; val cp = minOf(room / 4, 12f); val lead = (room - cp * 4) / 2
        for (c in 0 until cols) {
            val x = x0 + c * (w + GAP)
            boxes += SheetBox(x, y, w, h)
            for (i in 0 until per) {
                val q = from + c * per + i
                if (q >= spec.one) break
                val g = group("1.${q + 1}", 1, q); val cy = y + PAD + pitch * (i + 0.5f) + (i / 5) * FIVE
                texts += SheetText(x + lead + NUMBER - 1.4f, cy + 1.2f, "${q + 1}", 3.4f, align = 1, bold = true)
                for (k in 0..3) bubble(x + lead + NUMBER + cp * (k + 0.5f), cy, r, g, k, ABCD[k])
            }
        }
        return y + h
    }

    private fun two(x0: Float, x1: Float, y: Float, from: Int, n: Int, pitch: Float, r: Float): Float {
        val w = (x1 - x0 - (n - 1) * SLIM) / n; val h = PAD * 2 + HEAD_TWO + pitch * 4
        val cp = minOf((w - LETTER - PAD) / 2, 12f); val lead = (w - LETTER - PAD - cp * 2) / 2
        for (i in 0 until n) {
            val x = x0 + i * (w + SLIM); val q = from + i; val bx = x + lead + LETTER
            boxes += SheetBox(x, y, w, h)
            texts += SheetText(bx + cp, y + PAD + 3f, "Câu ${q + 1}", 3.1f, align = 0, bold = true)
            texts += SheetText(bx + cp / 2, y + PAD + 6.8f, "Đúng", 2.4f, align = 0, soft = true)
            texts += SheetText(bx + cp * 1.5f, y + PAD + 6.8f, "Sai", 2.4f, align = 0, soft = true)
            for (k in 0..3) {
                val g = group("2.${q + 1}${ROWS[k]}", 2, q, k); val cy = y + PAD + HEAD_TWO + pitch * (k + 0.5f)
                texts += SheetText(bx - 1f, cy + 1.1f, ROWS[k], 3.2f, align = 1, bold = true)
                bubble(bx + cp / 2, cy, r, g, 1, "Đ"); bubble(bx + cp * 1.5f, cy, r, g, 0, "S")
            }
        }
        return y + h
    }

    private fun three(x0: Float, x1: Float, y: Float, from: Int, n: Int, pitch: Float, r: Float): Float {
        val w = (x1 - x0 - (n - 1) * SLIM) / n; val h = PAD * 2 + HEAD_THREE + pitch * 12; val cp = threeCp(x1 - x0, n)
        for (i in 0 until n) {
            val x = x0 + i * (w + SLIM); val q = from + i; val top = y + PAD + HEAD_THREE
            boxes += SheetBox(x, y, w, h)
            texts += SheetText(x + w / 2, y + PAD + 3f, "Câu ${q + 1}", 3.1f, align = 0, bold = true)
            for (c in 0..3) {
                val g = group("3.${q + 1}.${c + 1}", 3, q, c); val cx = x + PAD + cp * (c + 0.5f)
                cell(cx - cp / 2, y + PAD + 4.2f, cp, 5.6f, g)
                // A minus only fits in front, a comma only in the middle.
                if (c == 0) bubble(cx, top + pitch * 0.5f, r, g, AnswerLayout.MINUS, AnswerLayout.symbol(AnswerLayout.MINUS))
                if (c == 1 || c == 2) bubble(cx, top + pitch * 1.5f, r, g, AnswerLayout.COMMA, AnswerLayout.symbol(AnswerLayout.COMMA))
                for (d in 0..9) bubble(cx, top + pitch * (d + 2.5f), r, g, d, AnswerLayout.DIGITS[d])
            }
        }
        return y + h
    }

    private fun threeCp(width: Float, n: Int) = ((width - (n - 1) * SLIM) / n - PAD * 2) / 4

    private fun group(key: String, part: Int, question: Int, column: Int = 0): Int { groups += AnswerGroup(key, part, question, column); return groups.lastIndex }
    private fun bubble(x: Float, y: Float, r: Float, g: Int, value: Int, label: String) {
        bubbles += Bubble(x, y, r, g, value, label); groups[g].cover(x - r, y - r, x + r, y + r)
    }
    private fun cell(x: Float, y: Float, w: Float, h: Float, g: Int) { cells += SheetCell(x, y, w, h, g); groups[g].cover(x, y, x + w, y + h) }

    /** Air after every fifth row, so a line is easy to find. */
    private fun fives(rows: Int) = ((rows - 1) / 5) * FIVE

    companion object {
        const val LEFT = 15f
        const val RIGHT = 195f
        const val TOP = 9f
        private const val BOTTOM = 288f
        private const val PAD = 1.2f
        private const val GAP = 2f
        private const val SLIM = 1.6f
        private const val FIVE = 1.2f
        private const val TITLE = 5.8f
        private const val NUMBER = 9f
        private const val LETTER = 5f
        private const val DIGITS_HEAD = 12.8f
        private const val HEAD_TWO = 7.8f
        private const val HEAD_THREE = 10.8f
        private const val MAX_PITCH = 7.8f
        /** Radius as a share of the row height. */
        private const val FILL = 0.41f
        private val ABCD = listOf("A", "B", "C", "D")
        private val ROWS = listOf("a", "b", "c", "d")
        private val NAMES = listOf("Phần I", "Phần II", "Phần III")
        private val NOTES = listOf("Trắc nghiệm nhiều lựa chọn", "Trắc nghiệm đúng sai", "Trắc nghiệm trả lời ngắn")
    }
}
