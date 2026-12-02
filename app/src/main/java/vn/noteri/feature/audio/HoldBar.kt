package vn.noteri.feature.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space

/** Floating bar while the audio tile is held: bin target, timer, live waveform, hint, lock target. */
@Composable
fun HoldBar(zone: RecGesture.Zone, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val rec = remember { (ctx.applicationContext as App).container.recorder }
    val elapsed by rec.elapsedMs.collectAsState()
    val live by rec.live.collectAsState()
    HoldBarContent(zone, elapsed, live, modifier)
}

@Composable
fun HoldBarContent(zone: RecGesture.Zone, elapsed: Long, live: FloatArray, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Row(
        modifier.fillMaxWidth().background(c.surface2, Shapes.card).padding(Space.m),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Target(NoteriIcons.Trash, zone == RecGesture.Zone.Cancel, c.danger)
        Box(Modifier.weight(1f)) {
            androidx.compose.foundation.layout.Column {
                Text(Waveform.clock(elapsed), style = NoteriTheme.type.number, color = c.ink, maxLines = 1)
                LiveBars(live, Modifier.padding(vertical = Space.xs))
                Text("‹ " + stringResource(R.string.audio_slide_cancel), style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Target(NoteriIcons.Lock, zone == RecGesture.Zone.Lock, c.accent)
    }
}

@Composable
private fun Target(icon: androidx.compose.ui.graphics.vector.ImageVector, active: Boolean, tint: androidx.compose.ui.graphics.Color) {
    val c = NoteriTheme.colors
    Box(Modifier.size(Sizes.touch).clip(Shapes.capsule).background(if (active) tint else c.surface), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (active) c.onAccent else c.ink2, modifier = Modifier.size(Sizes.icon))
    }
}
