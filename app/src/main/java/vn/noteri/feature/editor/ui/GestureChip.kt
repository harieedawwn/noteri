package vn.noteri.feature.editor.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space
import vn.noteri.core.design.material

/** Small capsule naming the gesture that just ran ("Hoàn tác"); the ViewModel clears it after 700ms. */
@Composable
fun GestureChip(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = NoteriTheme.type.label, color = NoteriTheme.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.material(Shapes.capsule).padding(horizontal = Space.l, vertical = Space.s)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}
