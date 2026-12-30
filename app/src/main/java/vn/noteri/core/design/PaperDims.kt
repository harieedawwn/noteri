package vn.noteri.core.design

import androidx.compose.ui.unit.dp

/** Paper setup: the book in the middle, the strip of papers, colour, spacing and pages under it. */
object PaperDims {
    /** From this width the book stands left and the controls right. */
    val twoPane = 560.dp
    val sheetWide = 860.dp
    /** Height of everything but the book on a phone held upright, bars included. */
    val rest = 470.dp
    val bookMin = 190.dp
    val bookMax = 440.dp
    /** Two panes: what the sheet needs around the book. */
    val restWide = 72.dp
    val bookInline = 210.dp
    val bookGap = 18.dp
    /** Room for the shadow above and below the book. */
    val bookPad = 10.dp
    /** The strip, tabs and colours; the page choice takes the same place so nothing below moves. */
    val deck = 196.dp
    val tab = 40.dp
    val thumbWidth = 50.dp
    val thumbHeight = 64.dp
    val thumbCell = 66.dp
    val stripHair = 0.5.dp
    val dot = 28.dp
    val control = 44.dp
    val spacingCell = 40.dp
    val glyphWidth = 18.dp
    val glyphHeight = 16.dp
    val modeIcon = 18.dp
    val modePicture = 70.dp
    val button = 52.dp
    /** The controls beside the book, and the button beside the name on a phone held sideways. */
    val controls = 360.dp
    val shortButton = 104.dp
    /** Ruling is shown this much larger in the strip, so 8 mm lines are still lines. */
    const val STRIP_ZOOM = 2.1f
    const val SIDE_SCALE = 0.86f
    const val SIDE_ALPHA = 0.45f
    const val SAMPLE_ALPHA = 0.62f
    /** A long page runs this far past the bottom of the picture. */
    const val LONG_RUN = 1.25f
}
