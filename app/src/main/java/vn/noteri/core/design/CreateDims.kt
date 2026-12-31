package vn.noteri.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** "Tạo mới" sheet (docs/ref/v6-create-menu.jpg): coloured tiles with a rendered 3D object on each. */
object CreateDims {
    val flush = 0.dp
    val gap = 12.dp
    val pad = 16.dp
    val radius = 24.dp

    val wideHeight = 122.dp
    val wideIcon = 122.dp
    /** The icon stands this far above the tile's top. */
    val wideIconRise = 3.dp
    val micIcon = 104.dp
    val micOver = 4.dp
    val micDrop = 9.dp
    val nameStart = 16.dp
    /** The name of a wide tile keeps at least this much clear of the drawn object. */
    val nameClear = 10.dp
    /** Empty share at the left of the 3D renders, so the clearance is measured to what is seen. */
    const val ICON_INSET = 0.19f
    val wideName = 20.sp

    val smallHeight = 150.dp
    val smallIcon = 118.dp
    val smallName = 18.sp
    val smallNameBottom = 12.dp
    /** Phone on its side: every tile is a low standing one, four then three, nothing to scroll. */
    val lowHeight = 116.dp
    val lowIcon = 88.dp
    val lowNameBottom = 6.dp
    const val NAME_WEIGHT = 650

    /** Where the light of a tile comes from, as a share of its size. */
    const val LIGHT_X = 0.82f
    const val LIGHT_Y = 0.62f
    val hairline = 1.dp
    val hairlineInk = Color(0x33FFFFFF)

    val shadowBlur = 9.dp
    val shadowDrop = 8.dp
    const val SHADOW_DARK = 0.6f
    const val SHADOW_LIGHT = 0.26f

    /** The icon under a finger, and how far the icons rise when the sheet opens. */
    const val PRESS_SCALE = 0.94f
    val rise = 8.dp

    /** Centre and edge of a tile's light: dark looks, then the light look. The light look writes the name in [darkEdge]. */
    class Fill(val darkCentre: Color, val darkEdge: Color, val lightCentre: Color, val lightEdge: Color)

    val page = Fill(Color(0xFFC9583A), Color(0xFF7A2A1E), Color(0xFFFFC3A2), Color(0xFFFFE6D8))
    val note = Fill(Color(0xFFC98A2B), Color(0xFF7A4A12), Color(0xFFFFDD8C), Color(0xFFFFF1CC))
    val audio = Fill(Color(0xFF3A7FD0), Color(0xFF173B78), Color(0xFFA9D8FF), Color(0xFFDDF1FF))
    val pdf = Fill(Color(0xFFBE3A3C), Color(0xFF6E1722), Color(0xFFFFB6AC), Color(0xFFFFE1DC))
    val image = Fill(Color(0xFF1F938F), Color(0xFF0C4A55), Color(0xFF9BE6D8), Color(0xFFD8F7F0))
    val text = Fill(Color(0xFF6B56CC), Color(0xFF33256F), Color(0xFFC5B6FF), Color(0xFFE9E3FF))
    val folder = Fill(Color(0xFF4C9447), Color(0xFF1B4F33), Color(0xFFBFE598), Color(0xFFE6F6D2))
}
