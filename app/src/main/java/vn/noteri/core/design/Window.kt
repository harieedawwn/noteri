package vn.noteri.core.design

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/** Window-size rules (P32): phone landscape is "compact height"; grids pick columns from the width. */
object WindowDims {
    /** Window height at or below this is compact (phone in landscape). */
    val compactHeightMax = 480.dp
    /** Target card width for adaptive library grids (≈160–200dp per card). */
    val gridCard = 172.dp
    val narrowMax = 600.dp
    val gridCardSmall = 120.dp
    /** Sheets may be wider when the window is short, so rows can sit side by side. */
    val sheetMaxWide = 760.dp
}

/** A phone held upright: no room for more than the basic bar buttons. */
@Composable @ReadOnlyComposable
fun isNarrow(): Boolean = LocalConfiguration.current.screenWidthDp.dp < WindowDims.narrowMax

@Composable @ReadOnlyComposable
fun isCompactHeight(): Boolean = LocalConfiguration.current.screenHeightDp.dp <= WindowDims.compactHeightMax

/**
 * Staggered-grid columns from the width (QA §I.5.6): the user's pinch choice ([preferred] 2 or 3) is the minimum,
 * wider windows add columns so cards stay about [WindowDims.gridCard] (or [WindowDims.gridCardSmall] for 3) wide.
 */
class AdaptiveCells(private val preferred: Int) : StaggeredGridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): IntArray {
        val n = columnsFor(availableSize, spacing, (if (preferred >= 3) WindowDims.gridCardSmall else WindowDims.gridCard).roundToPx(), preferred)
        val grid = availableSize - spacing * (n - 1)
        val slot = grid / n
        val rest = grid % n
        return IntArray(n) { slot + if (it < rest) 1 else 0 }
    }

    override fun equals(other: Any?) = other is AdaptiveCells && other.preferred == preferred
    override fun hashCode() = preferred

    companion object {
        /** Pure rule (tested): as many [card]-wide columns as fit, never fewer than [min]. */
        fun columnsFor(available: Int, spacing: Int, card: Int, min: Int): Int =
            maxOf(min, (available + spacing) / (card + spacing)).coerceAtLeast(1)
    }
}

/** Display cutout + navigation bar on the left and right (landscape punch-hole, 3-button bar on the side). */
@Composable
fun Modifier.horizontalSafeArea(): Modifier = windowInsetsPadding(
    WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal),
)
