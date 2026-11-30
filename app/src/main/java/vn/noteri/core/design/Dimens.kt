package vn.noteri.core.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Spacing, radius and size tokens (docs/DESIGN.md). */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val screen = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp
    val gridH = 14.dp
    val gridV = 20.dp
}

object Shapes {
    /** Notebook cover: tight on the spine side, rounder on the open side. */
    val cover = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 12.dp, bottomEnd = 12.dp)
    val card = RoundedCornerShape(20.dp)
    val smallCard = RoundedCornerShape(16.dp)
    val button = RoundedCornerShape(16.dp)
    val tool = RoundedCornerShape(16.dp)
    val dock = RoundedCornerShape(22.dp)
    val chip = RoundedCornerShape(12.dp)
    val fab = RoundedCornerShape(22.dp)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val sticky = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 4.dp, bottomEnd = 16.dp)
}

object Sizes {
    val touch = 48.dp
    val touchMin = 44.dp
    val icon = 24.dp
    val iconSmall = 20.dp
    val fab = 64.dp
    val toolTile = 46.dp
    val iconStroke = 1.8.dp
}
