package vn.noteri.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** "Tạo mới" sheet: neutral tiles, the colour comes from the real covers standing on them. */
object CreateDims {
    /** Width a cover is laid out at before it is shrunk ([vn.noteri.core.design.components.mini]), as in the two-column library. */
    val natural = 150.dp
    val heroBook = 104.dp
    val heroBookCompact = 84.dp
    /** Height all miniatures of a row stand in, bottoms on one line. */
    val stage = 66.dp
    val stageCompact = 52.dp
    val note = 62.dp
    val sheet = 46.dp
    val photo = 66.dp
    val audio = 80.dp
    val folder = 70.dp
    /** Entrance: tiles rise by this much while fading in. */
    val rise = 24.dp
    const val ENTER_SCALE = 0.94f
    val sky = Color(0xFFCFE0EA)
    val sun = Color(0xFFF2B84B)
    val hillBack = Color(0xFF7FA08A)
    val hillFront = Color(0xFF3F6B57)
    /** Printed words on a document. */
    val print = Color(0xFF5E6472)
    val markPen = Color(0xFFFFD640)
}
