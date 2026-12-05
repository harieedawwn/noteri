package vn.noteri.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.SizeMode
import vn.noteri.core.design.FolderColors

/** Size of a box of [cols]×[rows] launcher cells, using the same rule launchers use (n cells = 70n − 30 dp). */
internal fun cellSize(cols: Int, rows: Int) = DpSize((CELL * cols - GAP).dp, (CELL * rows - GAP).dp)

/**
 * Breakpoints of a widget, in launcher cells. Glance renders one layout per breakpoint and the launcher picks the
 * largest one that fits the box the user dragged, so [androidx.glance.LocalSize] is always one of these.
 */
internal fun responsive(vararg colsRows: Pair<Int, Int>) = SizeMode.Responsive(colsRows.map { cellSize(it.first, it.second) }.toSet())

internal val DpSize.cols: Int get() = ((width.value + GAP) / CELL).toInt().coerceAtLeast(1)
internal val DpSize.rows: Int get() = ((height.value + GAP) / CELL).toInt().coerceAtLeast(1)

/** Text factor that grows with the box (1 at [baseW]×[baseH] dp, at most [max]); multiply it into the widget's own text scale. */
internal fun DpSize.grow(baseW: Float, baseH: Float, max: Float = GROW_MAX): Float =
    minOf(width.value / baseW, height.value / baseH).coerceIn(1f, max)

/** Fill of an important day: the day colour (or [accent]) at the strength of its [Heat]; null when it has none. */
internal fun heatFill(cell: DayCell, base: Color?, accent: Color): Color? =
    if (cell.heat != Heat.NONE) (base ?: accent).copy(alpha = cell.heat.alpha) else base

/** How close a date is: the colour and fill (0..1) of the countdown card. */
internal enum class Urgency(val color: Color?, val bar: Float) {
    NEAR(FolderColors.all[0].front, 1f), SOON(FolderColors.all[5].front, 0.6f), FAR(null, 0.25f), PAST(null, 0f);

    companion object {
        const val NEAR_DAYS = 3
        const val SOON_DAYS = 14
        /** Window the progress bar covers: a date this far away or more shows the smallest fill. */
        const val WINDOW_DAYS = 30
        fun of(days: Int) = when {
            days < 0 -> PAST
            days <= NEAR_DAYS -> NEAR
            days <= SOON_DAYS -> SOON
            else -> FAR
        }
        fun fill(days: Int): Float = if (days < 0) 0f else (1f - days.toFloat() / WINDOW_DAYS).coerceIn(FAR.bar / 2, 1f)
    }
}

private const val CELL = 70
private const val GAP = 30
private const val GROW_MAX = 1.6f
