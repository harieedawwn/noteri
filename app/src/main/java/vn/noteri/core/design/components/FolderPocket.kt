package vn.noteri.core.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.noteri.core.design.FolderColors
import vn.noteri.core.design.NoteriTheme

/**
 * A folder (docs/spec/v6/design.md "Folder"): one back sheet whose tab flows into the body in a single curve, up to two
 * subfolders and two page covers ([peek] draws page i) standing in it, and a front flap with the icon above the [name].
 * Nothing else is written on it. Sizes are fractions of the width, so the shelf cell and the grid cell look the same.
 */
@Composable
fun FolderPocket(
    name: String,
    colorIndex: Int,
    subColors: List<Int>,
    peekCount: Int,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    icon: ImageVector? = null,
    peek: @Composable (index: Int, modifier: Modifier) -> Unit,
) {
    val colors = FolderColors.of(colorIndex)
    val isDark = NoteriTheme.colors.isDark
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(POCKET_ASPECT).then(if (onClick != null) Modifier.pressScale(onClick, onLongClick, Role.Button) else Modifier)) {
        val w = maxWidth
        val subs = subColors.take(2)
        val pages = minOf(peekCount, 2)
        Box(Modifier.fillMaxSize().background(colors.back, BACK_SHAPE))
        subs.forEachIndexed { i, idx ->
            MiniFolder(FolderColors.of(idx).front, w,
                Modifier.offset(x = w * (if (i == 0) 0.07f else 0.18f), y = w * (if (i == 0) 0.165f else 0.2f)), if (i == 0) -4f else 3f)
        }
        val xs = pageXs(pages, subs.isNotEmpty())
        for (i in 0 until pages) {
            Box(
                Modifier.offset(x = w * xs[i], y = w * (if (i == 0) 0.155f else 0.115f)).size(w * PAGE_W, w * PAGE_H)
                    .graphicsLayer { rotationZ = if (i == 0) -4f else 5f }
                    .then(if (isDark) Modifier else Modifier.shadow(1.dp, PAGE_SHAPE)).clip(PAGE_SHAPE),
                contentAlignment = Alignment.TopCenter,
            ) { peek(i, Modifier.fillMaxWidth()) }
        }
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().fillMaxHeight(FRONT_FRACTION)
                .then(if (isDark) Modifier else Modifier.shadow(2.dp, FRONT_SHAPE, ambientColor = Color.Black, spotColor = Color.Black))
                .background(colors.front, FRONT_SHAPE).border(EDGE, Color.White.copy(alpha = EDGE_ALPHA), FRONT_SHAPE),
        ) {
            // Text size must not follow a large system font scale: a long name would leave the flap.
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = minOf(d.fontScale, MAX_FONT_SCALE))) {
                Column(Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    if (icon != null) Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp)) else Box(Modifier.height(1.dp))
                    Text(name, style = NoteriTheme.type.label.copy(fontSize = 14.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun MiniFolder(color: Color, w: Dp, modifier: Modifier, rotation: Float) {
    Box(modifier.size(w * 0.35f, w * 0.3f).graphicsLayer { rotationZ = rotation }.background(color, BACK_SHAPE).border(EDGE, Color.White.copy(alpha = EDGE_ALPHA), BACK_SHAPE))
}

/** Left edge (as a fraction of the width) of page thumbnail 0/1: further right when subfolders occupy the left. */
internal fun pageXs(count: Int, hasSubs: Boolean): List<Float> = when {
    hasSubs && count >= 2 -> listOf(0.42f, 0.57f)
    hasSubs -> listOf(0.50f)
    count >= 2 -> listOf(0.14f, 0.44f)
    else -> listOf(0.30f)
}

private const val POCKET_ASPECT = 168f / 150f
private const val FRONT_FRACTION = 0.6f
private const val MAX_FONT_SCALE = 1.1f
private const val PAGE_W = 0.32f
private const val PAGE_H = 0.40f
private const val EDGE_ALPHA = 0.14f
private val EDGE = 1.dp

/** Tab and body as one outline: the tab's right side falls into the body's top edge in an S-curve. */
private val BACK_SHAPE = GenericShape { size, _ ->
    val w = size.width; val h = size.height
    val r = w * 0.1f; val top = w * 0.075f
    val tab = w * 0.36f; val fall = w * 0.13f
    moveTo(0f, r)
    quadraticTo(0f, 0f, r, 0f)
    lineTo(tab, 0f)
    cubicTo(tab + fall * 0.55f, 0f, tab + fall * 0.45f, top, tab + fall, top)
    lineTo(w - r, top)
    quadraticTo(w, top, w, top + r)
    lineTo(w, h - r)
    quadraticTo(w, h, w - r, h)
    lineTo(r, h)
    quadraticTo(0f, h, 0f, h - r)
    close()
}
private val FRONT_SHAPE = RoundedCornerShape(16.dp)
private val PAGE_SHAPE = RoundedCornerShape(5.dp)
