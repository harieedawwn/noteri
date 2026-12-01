package vn.noteri.widget

import vn.noteri.core.design.WidgetDims
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space

/** A row of round colour dots; [selected] = the ringed one. [null] entry = "none" (drawn as an empty ring). */
@Composable
fun <T> ColorDots(options: List<Pair<T, Color?>>, selected: T?, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        items(options) { (value, color) ->
            val on = value == selected
            Box(
                Modifier.size(Sizes.touchMin).clickable { onSelect(value) }.semantics { role = Role.RadioButton; this.selected = on },
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                Box(
                    Modifier.size(WidgetDims.d28).background(color ?: Color.Transparent, CircleShape)
                        .border(if (on) Sizes.swatchRing else Sizes.hairline, if (on) c.ink else c.line, CircleShape),
                )
            }
        }
    }
}
