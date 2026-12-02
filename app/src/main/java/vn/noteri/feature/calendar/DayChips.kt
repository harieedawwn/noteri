package vn.noteri.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.NoteriTheme

private fun Int.opaque() = Color(this or OPAQUE)
private const val OPAQUE = 0xFF000000.toInt()

/** Height a chip line takes at the current font scale (so 1.3× text still fits its cell). */
@Composable
fun chipLineHeight(): Dp {
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
    return CalendarDims.chipHeight * scale
}

/** One-line chip in a month cell: event = tinted with a colour bar, task = outlined bar, struck through when done, note = italic. */
@Composable
fun ChipLine(chip: DayChip, modifier: Modifier = Modifier, onFill: Color? = null) {
    val c = NoteriTheme.colors
    val base = NoteriTheme.type.caption.copy(fontSize = CalendarDims.chipText, lineHeight = CalendarDims.chipLine)
    val tint = chip.argb?.opaque() ?: c.ink2
    val shape = RoundedCornerShape(CalendarDims.chipRadius)
    when (chip.kind) {
        ChipKind.NOTE -> Text(chip.text, style = base.copy(fontStyle = FontStyle.Italic), color = onFill ?: c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = modifier.fillMaxWidth().padding(horizontal = CalendarDims.cellPad))
        else -> Row(modifier.fillMaxWidth().height(chipLineHeight()).background(tint.copy(alpha = if (chip.kind == ChipKind.EVENT) CHIP_ALPHA else 0f), shape),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(CalendarDims.chipBar).fillMaxHeight().background(tint, shape))
            Text(chip.text, style = base.copy(textDecoration = if (chip.done) TextDecoration.LineThrough else TextDecoration.None),
                color = onFill ?: if (chip.done) c.ink2 else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = CalendarDims.cellPad + CalendarDims.cellGap))
        }
    }
}

private const val CHIP_ALPHA = 0.18f

/** How many chips fit: all when ≤ min(3, lines); otherwise the largest count that leaves one line for "+N". */
fun visibleChipCount(total: Int, lines: Int): Int {
    val cap = minOf(MAX_CHIPS, lines)
    return if (total <= cap) total else (minOf(MAX_CHIPS, lines - 1)).coerceAtLeast(0)
}

const val MAX_CHIPS = 3
