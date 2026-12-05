package vn.noteri.core.design.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.noteri.core.design.FolderColors
import vn.noteri.core.design.NoteriTheme

/**
 * Folder pocket v3 (docs/DESIGN.md, artboard "Folders"): back panel with a tab; up to two subfolders drawn as small
 * folders (their own colours) standing at the back-left; up to two page thumbnails ([peek] draws page i) peeking in
 * front of them; a front flap with a light lip strip, [name] and [meta]. Sizes are fractions of the width so the
 * 148dp shelf cell and the grid cell look the same.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderPocket(
    name: String,
    meta: String,
    colorIndex: Int,
    subColors: List<Int>,
    peekCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    icon: ImageVector? = null,
    peek: @Composable (index: Int, modifier: Modifier) -> Unit,
) {
    val colors = FolderColors.of(colorIndex)
    val type = NoteriTheme.type
    val isDark = NoteriTheme.colors.isDark
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(POCKET_ASPECT).pressScale(onClick, onLongClick, Role.Button)) {
        val w = maxWidth
        val h = maxHeight
        val subs = subColors.take(2)
        val pages = minOf(peekCount, 2)
        // Back panel with tab.
        Box(Modifier.width(w * 0.44f).height(w * 0.155f).background(colors.back, TAB_SHAPE))
        Box(Modifier.padding(top = w * 0.07f).fillMaxWidth().fillMaxHeight().background(colors.back, BODY_SHAPE))
        // Subfolders: small folders at the back-left.
        subs.forEachIndexed { i, idx ->
            MiniFolder(FolderColors.of(idx).front, w,
                Modifier.offset(x = w * (if (i == 0) 0.07f else 0.18f), y = w * (if (i == 0) 0.155f else 0.19f)), if (i == 0) -4f else 3f)
        }
        // Newest pages, in front of the subfolders, behind the flap.
        val xs = pageXs(pages, subs.isNotEmpty())
        for (i in 0 until pages) {
            Box(
                Modifier.offset(x = w * xs[i], y = w * (if (i == 0) 0.13f else 0.09f)).size(w * PAGE_W, w * PAGE_H)
                    .graphicsLayer { rotationZ = if (i == 0) -5f else 6f }
                    .then(if (isDark) Modifier else Modifier.shadow(1.dp, PAGE_SHAPE)).clip(PAGE_SHAPE),
                contentAlignment = Alignment.TopCenter,
            ) { peek(i, Modifier.fillMaxWidth()) }
        }
        // Front flap; the light lip strip is drawn inside the flap so it follows its rounded corners exactly.
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(h * FRONT_FRACTION)
                .then(if (isDark) Modifier else Modifier.shadow(3.dp, FRONT_SHAPE, ambientColor = Color.Black, spotColor = Color.Black))
                .clip(FRONT_SHAPE).background(colors.front),
        ) {
            Box(Modifier.align(Alignment.TopStart).fillMaxWidth().height(6.dp).background(Color.White.copy(alpha = 0.16f)))
            // Text size must not follow a large system font scale: a long name would push the meta out of the flap.
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = minOf(d.fontScale, MAX_FONT_SCALE))) {
                Column(
                    Modifier.fillMaxSize().padding(start = 14.dp, end = if (icon != null) 38.dp else 14.dp, top = 8.dp),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(name, style = type.label.copy(fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Text(meta, style = type.caption, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp, bottom = 9.dp))
                }
            }
        }
        if (icon != null) Icon(icon, null, tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 10.dp, end = 10.dp).size(20.dp))
    }
}

@Composable
private fun MiniFolder(color: Color, w: Dp, modifier: Modifier, rotation: Float) {
    Box(modifier.size(w * 0.35f, w * 0.27f).graphicsLayer { rotationZ = rotation }) {
        Box(Modifier.size(w * 0.14f, w * 0.07f).background(color, RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)))
        Box(Modifier.padding(top = w * 0.04f).fillMaxWidth().fillMaxHeight().shadow(1.dp, MINI_SHAPE).background(color, MINI_SHAPE))
    }
}

/** Left edge (as a fraction of the width) of page thumbnail 0/1: further right when subfolders occupy the left. */
internal fun pageXs(count: Int, hasSubs: Boolean): List<Float> = when {
    hasSubs && count >= 2 -> listOf(0.42f, 0.57f)
    hasSubs -> listOf(0.50f)
    count >= 2 -> listOf(0.14f, 0.44f)
    else -> listOf(0.30f)
}

private const val POCKET_ASPECT = 168f / 150f
private const val FRONT_FRACTION = 0.58f
private const val MAX_FONT_SCALE = 1.1f
private const val PAGE_W = 0.32f
private const val PAGE_H = 0.40f
private val TAB_SHAPE = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
// Square top-left: the tab sits there, a rounded corner would leave a notch under it.
private val BODY_SHAPE = RoundedCornerShape(topStart = 0.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
private val FRONT_SHAPE = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
private val PAGE_SHAPE = RoundedCornerShape(5.dp)
private val MINI_SHAPE = RoundedCornerShape(7.dp)
