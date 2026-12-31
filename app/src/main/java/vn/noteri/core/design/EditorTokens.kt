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
    /** Folded into the cursor: as round as it gets. */
    val dockRadiusFolded = 28.dp
    val dockTileRadius = 13.dp
    val dockIcon = 25.dp
    /** The tinted circle of the cursor, which is also the dock's handle. */
    val dockHandle = 38.dp
    /** Gap between a tile and the selection square inside it. */
    val selectInset = 1.5.dp
    /** The ink bar under a pen: its height follows the pen size. */
    val inkBarWidth = 20.dp
    val inkBarMin = 2.dp
    val inkBarMax = 6.dp
    val inkBarGap = 1.dp
    val dockPad = 5.dp
    /** The line being typed stays this far from the keyboard bar and the sides of the screen. */
    val typingRoom = 16.dp
    val dockBottom = 20.dp
    val dockBottomCompact = 6.dp
    val dockDivider = 26.dp
    val dockDot = 5.dp
    val dockSideMargin = 10.dp
    /** Fade at an end that can still scroll. */
    val edgeFade = 18.dp
    /** Finger within this distance of an edge = the dock lands there; the edge it leaves keeps it a bit longer. */
    val dockEdgeZone = 88.dp
    val dockEdgeStick = 44.dp
    /** Per second: faster than this is a fling to the edge it points at. */
    val dockFling = 1100.dp
    /** A pick-up that moves less than this changes nothing. */
    val dockStill = 12.dp
    val dockCapsule = 64.dp
    val dockCapsuleHeight = 40.dp
    val dockPanelWidth = 316.dp
    val hideZone = 52.dp
    /** Pen tile: body width and the thinnest / thickest tip. */
    val nibBody = 15.dp
    val nibMin = 2.dp
    val nibMax = 10.dp
    /** Dragging this far on the active pen makes it e times thicker. */
    val sizeDrag = 90.dp
    val sizeBubble = 72.dp
    val sizeBubbleGap = 46.dp
    val strokePreview = 44.dp
    val strokePreviewCompact = 26.dp
    val calSide = 320.dp
    /** Pen tiles look the same in both themes, so dark ink stays visible on a dark dock. */
    val nibBarrel = androidx.compose.ui.graphics.Color(0xFFEDEAE4)
    val nibCone = androidx.compose.ui.graphics.Color(0xFFC9C4BA)
    val nibEdge = 1.5.dp
    val gripChip = 38.dp
    val leanGauge = 132.dp
    val leanDot = 12.dp
    val swatch = 26.dp
    val swatchBig = 36.dp
    val swatchRing = 3.dp
    val sizeDotMax = 22.dp
    val hoverRing = 7.dp
    /** How far beside a strip of tape a finger tap still means it. */
    val tapeReach = 8.dp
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
