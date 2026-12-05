package vn.noteri.core.design

import androidx.compose.ui.unit.dp

/** Sizes for the editor canvas, tool dock and calibration screen (docs/DESIGN.md "Editor"). */
object EditorTokens {
    /** Desk margin left/right of the page at fit-width. */
    val pageMargin = 12.dp
    /** Space under the top bar before the first page. */
    val pageTop = 4.dp
    /** Bottom room so the last page can scroll above the floating dock. */
    val pageBottom = 108.dp
    val pageRadius = 10.dp
    val dockTile = 44.dp
    val dockTileHeight = 46.dp
    /** Dock tiles in a short window (phone landscape). */
    val dockTileCompact = 40.dp
    val dockRadius = 24.dp
    val dockTileRadius = 18.dp
    val dockPad = 5.dp
    val dockLift = 3.dp
    val dockBottom = 20.dp
    val dockBottomCompact = 6.dp
    val dockDivider = 26.dp
    val dockDot = 5.dp
    val dockSideMargin = 10.dp
    val swatch = 26.dp
    val swatchBig = 36.dp
    val swatchRing = 3.dp
    val sizeDotMax = 22.dp
    val hoverRing = 7.dp
    val hoverStroke = 1.5.dp
    val pillHeight = 38.dp
    val stripThumb = 84.dp
    val stripHeight = 150.dp
    val calTarget = 44.dp
    val calCross = 36.dp
    val calRing = 24.dp
    val calHit = 8.dp
    val calBoardHeight = 320.dp
    val padSize = 132.dp
    val padCenter = 24.dp
    val tryPadHeight = 250.dp
    val actionHeight = 48.dp
    val debugText = 11.dp
}
