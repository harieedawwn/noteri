package vn.noteri.feature.text

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space
import vn.noteri.core.design.TextDims
import androidx.compose.foundation.background

/** One line of "Che từ". Covered stretches keep their exact width, so opening one moves nothing. */
@Composable
internal fun CoverLine(s: String, l: MdLine, firstId: Int, open: MutableSet<Int>) {
    val c = NoteriTheme.colors
    val base = NoteriTheme.type.headline.copy(fontWeight = FontWeight.Normal, color = if (l.kind == MdKind.QUOTE) c.ink2 else c.ink)
    val parts = remember(s, l) { coverParts(s, l) }
    val shown = parts.covers.indices.filter { firstId + it in open }
    val text = remember(parts, shown, c) { styled(parts, shown, c.accent.copy(alpha = TextDims.CLOZE_ALPHA), c.surface2) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val density = LocalDensity.current
    val radius = with(density) { TextDims.blockRadius.toPx() }; val reach = with(density) { TextDims.blockReach.toPx() }
    val hidden = stringResource(R.string.study_hidden); val reveal = stringResource(R.string.study_reveal)
    val spoken = remember(parts, shown) { spoken(parts, shown, hidden) }
    val next = parts.covers.indices.firstOrNull { it !in shown }
    val style = when (l.kind) {
        MdKind.HEADING -> base.copy(fontWeight = FontWeight.Bold, fontSize = base.fontSize * MdStyler.HEADING[l.level - 1], lineHeight = base.lineHeight * MdStyler.HEADING[l.level - 1])
        MdKind.CODE -> base.copy(fontFamily = FontFamily.Monospace)
        else -> base
    }
    Row(Modifier.fillMaxWidth().padding(start = Space.l * l.level.takeIf { l.kind != MdKind.HEADING }.let { it ?: 0 })
        .then(if (l.kind == MdKind.CODE) Modifier.background(c.surface2, Shapes.field).padding(horizontal = Space.s) else Modifier)) {
        val head = when (l.kind) {
            MdKind.BULLET -> "•"
            MdKind.NUMBER -> "${l.number}."
            MdKind.CHECK -> if (l.checked) "☑" else "☐"
            else -> null
        }
        if (head != null) Text(head, style = style, color = c.accent, modifier = Modifier.padding(end = Space.s))
        Text(
            text, style = style, onTextLayout = { layout = it },
            modifier = Modifier.weight(1f)
                // Read aloud without giving the covered words away.
                .then(if (next == null) Modifier else Modifier.clearAndSetSemantics { contentDescription = spoken; onClick(reveal) { open.add(firstId + next) } })
                .drawBehind {
                    val t = layout ?: return@drawBehind
                    if (t.layoutInput.text.length != parts.text.length) return@drawBehind
                    for ((i, r) in parts.covers.withIndex()) if (firstId + i !in open) for (b in t.boxes(r)) drawRoundRect(c.accent, b.topLeft, b.size, CornerRadius(radius))
                }
                .pointerInput(parts, firstId) {
                    detectTapGestures { p ->
                        val t = layout ?: return@detectTapGestures
                        val hit = parts.covers.indices.filter { firstId + it !in open }.minByOrNull { i -> t.boxes(parts.covers[i]).minOf { it.distance(p) } } ?: return@detectTapGestures
                        if (t.boxes(parts.covers[hit]).minOf { it.distance(p) } <= reach) open.add(firstId + hit)
                    }
                },
        )
    }
}

internal class CoverParts(val text: String, val runs: List<MdRun>, val covers: List<IntRange>)

/** Display text of a line and where its covered stretches lie; a cover with bold inside is still one cover. */
internal fun coverParts(s: String, l: MdLine): CoverParts {
    val runs = Markdown.runs(s, l)
    val covers = ArrayList<IntRange>(); var at = 0; var last = false
    for (r in runs) {
        val on = MdMark.CLOZE in r.marks; val end = at + r.text.length - 1
        if (on) { if (last) covers[covers.lastIndex] = covers.last().first..end else covers += at..end }
        last = on; at = end + 1
    }
    return CoverParts(runs.joinToString("") { it.text }, runs, covers)
}

private fun styled(p: CoverParts, shown: List<Int>, opened: Color, code: Color): AnnotatedString = buildAnnotatedString {
    for (r in p.runs) withStyle(SpanStyle(
        fontWeight = if (MdMark.BOLD in r.marks) FontWeight.Bold else null, fontStyle = if (MdMark.ITALIC in r.marks) FontStyle.Italic else null,
        fontFamily = if (MdMark.CODE in r.marks) FontFamily.Monospace else null, background = if (MdMark.CODE in r.marks) code else Color.Unspecified,
    )) { append(r.text) }
    p.covers.forEachIndexed { i, r -> addStyle(if (i in shown) SpanStyle(background = opened) else SpanStyle(color = Color.Transparent, background = Color.Transparent), r.first, r.last + 1) }
}

internal fun spoken(p: CoverParts, shown: List<Int>, hidden: String): String {
    val sb = StringBuilder(); var at = 0
    p.covers.forEachIndexed { i, r -> if (i !in shown) { sb.append(p.text, at, r.first).append(hidden); at = r.last + 1 } }
    return sb.append(p.text, at, p.text.length).toString()
}

/** One rectangle per row that [r] spans. */
private fun TextLayoutResult.boxes(r: IntRange): List<Rect> {
    val a = getLineForOffset(r.first); val b = getLineForOffset(r.last)
    return (a..b).map { row ->
        val from = maxOf(r.first, getLineStart(row)); val to = minOf(r.last, getLineEnd(row, visibleEnd = true) - 1).coerceAtLeast(from)
        val x = getBoundingBox(from); val y = getBoundingBox(to)
        Rect(minOf(x.left, y.left), getLineTop(row), maxOf(x.right, y.right), getLineBottom(row))
    }
}

private fun Rect.distance(p: Offset): Float {
    val dx = maxOf(left - p.x, p.x - right, 0f); val dy = maxOf(top - p.y, p.y - bottom, 0f)
    return maxOf(dx, dy)
}
