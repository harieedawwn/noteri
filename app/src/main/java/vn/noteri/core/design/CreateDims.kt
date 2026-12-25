package vn.noteri.core.design

import androidx.compose.ui.unit.dp

/**
 * "Tạo mới" sheet (P26): each kind wears one tint (from [CreateTones], derived from the theme). Tiles are the tint at low alpha over the sheet surface with a
 * tinted hairline and one soft disc in the corner (flat colour, no gradient). Art is drawn in fractions of [art].
 */
object CreateDims {
    val heroMinHeight = 92.dp
    val tileMinHeight = 148.dp
    val heroArt = 60.dp
    val art = 56.dp
    /** Landscape (compact height): two rows of small tiles. */
    val compactMinHeight = 112.dp
    val compactArt = 40.dp
    val plus = 28.dp
    val plusIcon = 16.dp
    val disc = 120.dp
    /** Entrance: tiles rise by this much while fading in. */
    val rise = 24.dp
    const val FILL_ALPHA_LIGHT = 0.12f
    const val FILL_ALPHA_DARK = 0.18f
    const val BORDER_ALPHA = 0.32f
    const val DISC_ALPHA = 0.10f
    const val PLUS_ALPHA = 0.18f
    const val ENTER_SCALE = 0.94f

}
