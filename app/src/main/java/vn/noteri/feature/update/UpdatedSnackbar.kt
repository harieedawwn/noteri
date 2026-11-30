package vn.noteri.feature.update

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space
import vn.noteri.core.design.material

private const val SNACK_MS = 6000L

/** Floating capsule shown on the first launch after an update. */
@Composable
fun UpdatedSnackbar(versionName: String, hasNotes: Boolean, onShow: () -> Unit, onDismiss: () -> Unit) {
    val c = NoteriTheme.colors
    LaunchedEffect(versionName) { delay(SNACK_MS); onDismiss() }
    Row(
        Modifier.padding(horizontal = Space.screen).material(Shapes.capsule).padding(horizontal = Space.l, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.update_done, versionName), style = NoteriTheme.type.label, color = c.ink, modifier = Modifier.weight(1f, fill = false))
        if (hasNotes) {
            Text(stringResource(R.string.update_see_notes), style = NoteriTheme.type.label.copy(fontWeight = FontWeight.Bold), color = c.accent,
                modifier = Modifier.padding(start = Space.l).clickable(onClick = onShow))
        }
    }
}
