package vn.noteri.feature.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet

/** Plays one AUDIO doc: scrubbable waveform, play/pause, time. [title] is the doc title (rename lives in the library menu). */
@Composable
fun PlayerSheet(docId: String, title: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val container = remember { (ctx.applicationContext as App).container }
    val scope = rememberCoroutineScope()
    val player = remember { AudioPlayer(scope) }
    var info by remember(docId) { mutableStateOf<AudioInfo?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(docId) {
        // Metadata and MediaPlayer.prepare() both touch disk: keep them off the main thread.
        val dir = container.docFiles.dir(docId)
        val i = withContext(Dispatchers.IO) { AudioFiles.readInfo(dir) }
        info = i
        failed = i == null || !player.loadAsync(AudioFiles.clip(dir, i), i.durMs)
        if (!failed) player.play()
    }
    DisposableEffect(Unit) { onDispose { player.release() } }
    val playing by player.playing.collectAsState()
    val pos by player.positionMs.collectAsState()
    val dur = info?.durMs ?: 0L
    val c = NoteriTheme.colors

    NoteriSheet(onDismiss, title) {
        val info = info
        if (info == null && !failed) return@NoteriSheet
        if (failed || info == null) {
            Text(stringResource(R.string.audio_unplayable), style = NoteriTheme.type.body, color = c.danger, modifier = Modifier.padding(vertical = Space.xl))
            return@NoteriSheet
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            WaveBars(info.wave, if (dur > 0) pos / dur.toFloat() else 0f, Modifier.padding(vertical = Space.m),
                onSeek = { player.seekTo((it * dur).toLong()) }, description = stringResource(R.string.audio_seek))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(Waveform.clock(pos), style = NoteriTheme.type.number, color = c.ink2, maxLines = 1)
                Text(Waveform.clock(dur), style = NoteriTheme.type.number, color = c.ink2, maxLines = 1, overflow = TextOverflow.Clip)
            }
            val label = stringResource(if (playing) R.string.audio_pause_play else R.string.audio_play)
            val speed by player.speed.collectAsState()
            Row(Modifier.padding(top = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                for (v in SPEEDS) {
                    val on = speed == v
                    val txt = if (v == 1f) "1×" else "1.5×".takeIf { v == 1.5f } ?: "2×"
                    val desc = stringResource(R.string.audio_speed, txt)
                    Box(
                        Modifier.heightIn(min = Sizes.touchMin).clip(Shapes.capsule).background(if (on) c.accent else c.surface2)
                            .clickable { player.setSpeed(v) }.padding(horizontal = Space.l).semantics { role = Role.RadioButton; contentDescription = desc },
                        contentAlignment = Alignment.Center,
                    ) { Text(txt, style = NoteriTheme.type.label, color = if (on) c.onAccent else c.ink, maxLines = 1) }
                }
            }
            Box(
                Modifier.padding(top = Space.l).size(Sizes.addButton + Space.s).clip(Shapes.capsule).background(c.accent)
                    .clickable { player.toggle() }.semantics { role = Role.Button; contentDescription = label },
                contentAlignment = Alignment.Center,
            ) { GlyphIcon(if (playing) Glyph.Pause else Glyph.Play, c.onAccent, size = Sizes.icon + Space.s) }
        }
    }
}

private val SPEEDS = listOf(1f, 1.5f, 2f)
