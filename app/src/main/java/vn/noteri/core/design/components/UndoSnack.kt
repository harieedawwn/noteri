package vn.noteri.core.design.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.material

/** Floating snackbar on the material surface; auto-dismisses after [Duration] ms (6s per architecture.md). */
@Composable
fun UndoSnack(message: String, action: String?, onAction: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    LaunchedEffect(message) { delay(Duration); onDismiss() }
    Row(
        modifier.material(Shapes.capsule).heightIn(min = Sizes.touch).padding(start = Space.l, end = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, style = NoteriTheme.type.label, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false))
        if (action != null) {
            Text(action, style = NoteriTheme.type.label, color = c.accent,
                modifier = Modifier.heightIn(min = Sizes.touchMin).clickable(onClick = onAction)
                    .padding(horizontal = Space.m, vertical = 12.dp))
        }
    }
}

private const val Duration = 6000L
