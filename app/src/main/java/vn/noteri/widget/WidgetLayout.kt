package vn.noteri.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.SizeMode
import vn.noteri.core.design.FolderColors

/** Size of a box of [cols]×[rows] launcher cells, using the same rule launchers use (n cells = 70n − 30 dp). */
internal fun cellSize(cols: Int, rows: Int) = DpSize((CELL * cols - GAP).dp, (CELL * rows - GAP).dp)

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
