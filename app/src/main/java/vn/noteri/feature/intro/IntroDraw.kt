package vn.noteri.feature.intro

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import vn.noteri.core.design.Dimens

/** Geometry of the splash icon: the adaptive foreground (108 units) fills the 240dp splash icon, so the mark sits exactly where the system drew it. */
internal object IntroGeometry {
    /** Adaptive icon visible zone (72 of 108) = the final tile; corner as a fraction of its side. */
    const val TILE_FRACTION = 72f / 108f
    const val TILE_CORNER = 0.24f
    /** Wordmark top, below the centre, as a fraction of the icon size. */
    const val WORD_GAP = 0.36f
}

/** One intro frame at [t] ms into a reused [clip] path. [tile] = the splash colour. */
internal fun DrawScope.drawIntro(t: Float, mark: Painter, word: TextLayoutResult, tile: Color, clip: Path) {
    val g = IntroGeometry
    val cx = size.width / 2f
    val cy = size.height / 2f
    val icon = Dimens.introLogo.toPx()

    // Blue background contracting into the icon tile.
    val k = IntroTimeline.contract(t)
    val side = icon * g.TILE_FRACTION
    val l = (cx - side / 2f) * k
    val top = (cy - side / 2f) * k
    val r = size.width - (size.width - (cx + side / 2f)) * k
    val b = size.height - (size.height - (cy + side / 2f)) * k
    clip.reset()
    clip.addRoundRect(RoundRect(l, top, r, b, CornerRadius(side * g.TILE_CORNER * k)))
    clipPath(clip) {
        drawRect(tile)
        translate(cx - icon / 2f, cy - icon / 2f) { with(mark) { draw(Size(icon, icon)) } }
        val wa = IntroTimeline.wordAlpha(t)
        val wordTop = cy + icon * g.WORD_GAP + IntroTimeline.wordLift(t) * Dimens.introWordLift.toPx()
        if (wa > 0f) drawText(word, topLeft = Offset(cx - word.size.width / 2f, wordTop), alpha = wa)
    }
}
