package vn.noteri.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * "Tạo mới" sheet (P26): each kind wears one tint. Tiles are the tint at low alpha over the sheet surface with a
 * tinted hairline and one soft disc in the corner (flat colour, no gradient). Art is drawn in fractions of [art].
 */
object CreateDims {
    val heroMinHeight = 92.dp
    val tileMinHeight = 148.dp
    val heroArt = 60.dp
    val art = 56.dp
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

    val page = Color(0xFFD9667F)
    val audio = Color(0xFF8A6FD8)
    val note = Color(0xFFE0B13E)
    val noteSheet = Color(0xFFF6E08A)
    val pdf = Color(0xFFD3524E)
    val image = Color(0xFF5B82D6)
    val folder = Color(0xFF3E9E96)
    /** The dark slate the page/audio art sits on (same in both themes, like a real tablet). */
    val slate = Color(0xFF2E2A33)
    /** Lighter slate on dark tiles so the art keeps its shape. */
    val slateDark = Color(0xFF4A4452)
    val paperLine = Color(0xFFB9B4BF)
}
