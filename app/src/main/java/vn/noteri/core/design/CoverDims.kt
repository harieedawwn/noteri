package vn.noteri.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Covers in the library: each kind of document has its own silhouette (docs/spec/v6/design.md "Covers"). */
object CoverDims {
    /** Cloth spine of a notebook. */
    val spine = 9.dp
    val spineLine = 1.dp
    val bookRound = 12.dp
    val bookSpineRound = 4.dp
    /** Cut corner of a PDF sheet. */
    val fold = 20.dp
    val photoEdge = 6.dp
    val photoFoot = 16.dp
    val photoRound = 4.dp
    val sheetRound = 6.dp
    val badge = 26.dp
    val badgeIcon = 15.dp
    val kindIcon = 14.dp
    val moreWidth = 28.dp
    val waveBar = 3.dp
    const val AUDIO_ASPECT = 1.45f
    val pdf = Color(0xFFC8402F)
    val spineInk = Color(0xFF2A2D36)
    val foldShade = Color(0xFFD9DAE0)
    const val WAVE_BARS = 26
}
