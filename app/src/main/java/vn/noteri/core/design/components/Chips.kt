package vn.noteri.core.design.components

import vn.noteri.core.sound.soundClick
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space

/** Single-select filter chips in a horizontal row. Selected = ink fill, others = [field] (surface2, or `deskField()` on a desk). */
@Composable
fun <T> FilterChips(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, field: Color = NoteriTheme.colors.surface2) {
    val c = NoteriTheme.colors
    LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(Space.s), contentPadding = PaddingValues(horizontal = Space.screen)) {
        items(options, key = { it.second }) { (value, label) ->
            val on = value == selected
            Box(
                Modifier.heightIn(min = Sizes.touchMin).background(if (on) c.ink else field, Shapes.chip)
                    .soundClick().clickable { onSelect(value) }.padding(horizontal = 14.dp)
                    .semantics { role = Role.Tab; this.selected = on },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = NoteriTheme.type.label, color = if (on) c.bg else c.ink) }
        }
    }
}
