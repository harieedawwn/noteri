package vn.noteri.nav.home

import vn.noteri.core.sound.UiSound
import vn.noteri.core.sound.soundClick
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.material

class TabSpec(val label: String, val icon: ImageVector)

/**
 * Floating capsule with the tabs. [position] is the pager position as a float; the selected capsule follows it
 * continuously (read inside graphicsLayer, so swiping does not recompose the bar's layout).
 */
@Composable
fun FloatingTabBar(
    tabs: List<TabSpec>,
    position: () -> Float,
    onTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = NoteriTheme.colors
    val itemWidth = Sizes.tabItemWidth
    val inset = Sizes.tabHighlightInset
    val density = LocalDensity.current
    val itemPx = with(density) { itemWidth.toPx() }
    Box(
        modifier.height(Sizes.tabBarHeight).width(itemWidth * tabs.size + inset * 2).material(Shapes.capsule),
    ) {
        Box(
            Modifier
                .padding(inset)
                .width(itemWidth)
                .fillMaxHeight()
                .graphicsLayer { translationX = position() * itemPx }
                .clip(Shapes.capsule)
                .background(c.accent.copy(alpha = HIGHLIGHT_ALPHA), Shapes.capsule),
        )
        Row(Modifier.padding(horizontal = inset), horizontalArrangement = Arrangement.Start) {
            tabs.forEachIndexed { i, tab ->
                val near = tabProximity(position(), i)
                val tint = lerp(c.ink2, c.accent, near)
                Column(
                    Modifier
                        .width(itemWidth)
                        .height(Sizes.tabBarHeight)
                        .clip(Shapes.capsule)
                        .soundClick(UiSound.Page).clickable { onTab(i) }
                        .semantics { role = Role.Tab; selected = near > 0.5f },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(Sizes.icon))
                    Text(tab.label, style = NoteriTheme.type.tab, color = tint, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Sizes.tabIconGap))
                }
            }
        }
    }
}

private const val HIGHLIGHT_ALPHA = 0.14f
