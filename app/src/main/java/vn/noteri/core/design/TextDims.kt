package vn.noteri.core.design

import androidx.compose.ui.unit.dp

/** Text documents and their study modes (feature/text). */
object TextDims {
    /** Longest comfortable line on a tablet. */
    val columnMax = 720.dp
    val blockRadius = 5.dp
    /** A finger this far beside a covered word still means it. */
    val blockReach = 14.dp
    val typingMin = 180.dp
    /** One step of list indent, in text sizes. */
    const val INDENT_EM = 1.4f
    const val CLOZE_ALPHA = 0.24f
    const val LINE_SPACING = 1.3f
}
