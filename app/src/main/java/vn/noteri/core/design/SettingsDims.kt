package vn.noteri.core.design

import androidx.compose.ui.unit.dp

/** Sizes of the settings drawings (stroke preview, miniature theme previews). */
object SettingsDims {
    val strokePreviewHeight = 70.dp
    val strokePreviewLine = 10.dp
    val strokePreviewPad = 14.dp
    val strokePreviewWidth = 3.dp
    val miniCardRadius = 6.dp
    val miniBarHeight = 8.dp
    val miniBarRadius = 4.dp
    val miniPillHeight = 10.dp
    val miniPillRadius = 5.dp
}

/** Sizes of the v3 settings (bento tiles, page headers, palette grid, gestures). */
object SettingsBento {
    val tileMinHeight = 124.dp
    val tilePreviewHeight = 62.dp
    val tallPreviewHeight = 150.dp
    val headerHeight = 156.dp
    val swatchHeight = 92.dp
    val deskHeight = 132.dp
    val pureHeight = 44.dp
    val sliderHeight = 36.dp
    val trackHeight = 14.dp
    val thumb = 26.dp
    val weekDot = 24.dp
    val waveBar = 3.dp
    val waveGap = 3.dp
    val waveHeight = 40.dp
    val ringSize = 44.dp
    val ringStroke = 5.dp
    val miniSegHeight = 32.dp
    val padHeight = 132.dp
    val fingerDot = 16.dp
    val fingerGap = 8.dp
    val glyphWidth = 68.dp
    val chipMax = 128.dp
    val glyphHeight = 28.dp
    val appIcon = 40.dp
    val widgetMini = 44.dp
    val widgetMiniOffset = 14.dp
    val highlightRadius = 20.dp
}

/** Motion of the settings (circular reveal, finger glyphs): durations are multiples of the shared tokens. */
object SettingsMotion {
    const val REVEAL_MS = 460
    /** How long the reveal waits for the new colours before giving up (the chosen mode looked the same). */
    const val REVEAL_WAIT_MS = 600
    const val HIGHLIGHT_MS = 1400
    const val GLYPH_CYCLE_MS = 700
}
