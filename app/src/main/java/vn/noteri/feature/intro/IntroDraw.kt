package vn.noteri.feature.intro

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import vn.noteri.core.design.Dimens
import vn.noteri.feature.intro.LogoPaths.drawBag
import vn.noteri.feature.intro.LogoPaths.drawPaper

/**
 * Geometry of the splash icon: the adaptive foreground (108-unit viewport, scaled to the 240dp splash icon) maps the
 * 512-unit logo with translate(4.32, 4.7) · scale 0.19406 (res/drawable/ic_launcher_foreground.xml). The logo point
 * under the icon centre (54, 54) is therefore (256, 254).
 */
internal object IntroGeometry {
    const val VIEWPORT = 108f
    const val FG_SCALE = 0.19406f
    const val CENTER_X = 256f
    const val CENTER_Y = 254f
    /** Bottom of the bag in logo units: the squash pivot. */
    const val BAG_BOTTOM = 409f
    /** Adaptive icon safe zone (72 of 108) = the final tile; corner as a fraction of its side. */
    const val TILE_FRACTION = 72f / 108f
    const val TILE_CORNER = 0.24f
    /** Wordmark top, below the centre, as a fraction of the icon size. */
    const val WORD_GAP = 0.36f
}

/** One intro frame at [t] ms into a reused [clip] path. Allocation-free apart from the text draw. */
internal fun DrawScope.drawIntro(t: Float, word: TextLayoutResult, clip: Path) {
    val g = IntroGeometry
    val cx = size.width / 2f
    val cy = size.height / 2f
    val icon = Dimens.introLogo.toPx()
    val u = icon / g.VIEWPORT * g.FG_SCALE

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
        drawRect(LogoPaths.tile)

        // Bag + paper: hop, squash on the bag's bottom edge.
        val lift = IntroTimeline.bagLift(t) * density
        translate(cx, cy - lift) {
            scale(u, u, Offset.Zero) {
                translate(-g.CENTER_X, -g.CENTER_Y) {
                    scale(IntroTimeline.bagSx(t), IntroTimeline.bagSy(t), Offset(g.CENTER_X, g.BAG_BOTTOM)) {
                        drawPaper(IntroTimeline.paperSink(t))
                        drawBag()
                    }
                }
            }
        }

        // Wordmark (white) fading up, yellow underline growing from its centre.
        val wa = IntroTimeline.wordAlpha(t)
        val wordTop = cy + icon * g.WORD_GAP + IntroTimeline.wordLift(t) * Dimens.introWordLift.toPx()
        if (wa > 0f) drawText(word, topLeft = Offset(cx - word.size.width / 2f, wordTop), alpha = wa)
        val grow = IntroTimeline.lineGrow(t)
        if (grow > 0f) {
            val h = Dimens.introUnderlineH.toPx()
            val y = wordTop + word.size.height + h / 2f + h / 2f
            val half = Dimens.introUnderline.toPx() / 2f * grow
            drawLine(LogoPaths.gold, Offset(cx - half, y), Offset(cx + half, y), h, StrokeCap.Round)
        }
    }
}
