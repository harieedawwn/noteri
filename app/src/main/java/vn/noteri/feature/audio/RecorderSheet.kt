package vn.noteri.feature.audio

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.style.TextAlign
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet
import androidx.compose.material3.Icon

/**
 * Recorder: big timer, live waveform, pause/resume, stop-and-save, discard. Closing the sheet while recording saves
 * what was captured (never lose a recording); only the explicit "Bỏ" discards.
 */
@Composable
fun RecorderSheet(folderId: String?, next: RecordNext?, onSaved: (String) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val container = remember { (ctx.applicationContext as App).container }
    val rec = container.recorder
    val scope = rememberCoroutineScope()
    val state by rec.state.collectAsState()
    val elapsed by rec.elapsedMs.collectAsState()
    val live by rec.live.collectAsState()
    var denied by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val c = NoteriTheme.colors

    fun begin() { failed = !rec.start(container.audio.tempFile()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) begin() else denied = true }
    LaunchedEffect(Unit) {
        if (rec.state.value != AudioRecorder.State.Idle) return@LaunchedEffect // quick-record in progress: just show it
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin()
        else ask.launch(Manifest.permission.RECORD_AUDIO)
    }

    val failedMsg = stringResource(R.string.audio_import_failed)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) container.appScope.launch {
            val id = container.audio.import(uri, folderId)
            if (id != null) onSaved(id) else android.widget.Toast.makeText(ctx, failedMsg, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    // Stopping does not save yet: the clip waits for "Nghe thử" / "Lưu bản ghi" / "Bỏ". Closing the sheet keeps it.
    var pending by remember { mutableStateOf<Recording?>(null) }
    val player = remember { AudioPlayer(scope) }
    val playing by player.playing.collectAsState()
    fun stopForReview() {
        val r = rec.stop()
        if (r == null) onDismiss() else { pending = r; scope.launch { player.loadAsync(r.file, r.durMs) } }
    }
    var naming by remember { mutableStateOf(false) }
    fun savePending(name: String) { val r = pending ?: return; pending = null; player.release(); container.appScope.launch { onSaved(container.audio.saveRecording(r, folderId, name)) } }
    fun discardPending() { pending?.file?.delete(); pending = null; player.release(); onDismiss() }
    DisposableEffect(Unit) {
        onDispose {
            player.release()
            val r = pending ?: if (rec.state.value != AudioRecorder.State.Idle) rec.stop() else null
            if (r != null) container.appScope.launch { container.audio.saveRecording(r, folderId) }
        }
    }

    LaunchedEffect(Unit) { // released after a hold: stop and go straight to naming
        if (next == RecordNext.Finish && rec.state.value != AudioRecorder.State.Idle) { stopForReview(); naming = pending != null }
    }

    NoteriSheet(onDismiss = { onDismiss() }, title = stringResource(if (naming) R.string.audio_name_title else R.string.audio_record_title)) {
        val toName = pending
        if (naming && toName != null) {
            NameStep(RecGesture.defaultName(java.util.Calendar.getInstance()), toName.durMs, playing, { player.toggle() }, ::savePending) { discardPending() }
            return@NoteriSheet
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val review = pending
            Text(Waveform.clock(review?.durMs ?: elapsed), style = NoteriTheme.type.display, color = c.ink, maxLines = 1,
                modifier = Modifier.padding(vertical = Space.m))
            LiveBars(if (review != null) FloatArray(AudioRecorder.LIVE_BARS) else live)
            val msg = when {
                review != null -> R.string.audio_review_hint
                denied -> R.string.audio_denied
                failed -> R.string.audio_busy
                state == AudioRecorder.State.Paused -> R.string.audio_paused
                state == AudioRecorder.State.Recording -> R.string.audio_recording
                else -> null
            }
            Text(msg?.let { stringResource(it) }.orEmpty(), style = NoteriTheme.type.caption, color = if (denied || failed) c.danger else c.ink2,
                textAlign = TextAlign.Center, minLines = 2, maxLines = 2, modifier = Modifier.padding(vertical = Space.m))
            if (review != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                RoundButton(NoteriIcons.Close, stringResource(R.string.audio_discard), c.surface2, c.ink, enabled = true) { discardPending() }
                BigButton(if (playing) Glyph.Pause else Glyph.Play, stringResource(if (playing) R.string.audio_pause_play else R.string.audio_preview)) { player.toggle() }
                RoundButton(NoteriIcons.Check, stringResource(R.string.audio_save), c.accent, c.onAccent, enabled = true) { naming = true }
            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                RoundButton(NoteriIcons.Close, stringResource(R.string.audio_discard), c.surface2, c.ink, enabled = state != AudioRecorder.State.Idle) {
                    rec.cancel(); onDismiss()
                }
                BigButton(if (state == AudioRecorder.State.Recording) Glyph.Pause else Glyph.Record,
                    stringResource(if (state == AudioRecorder.State.Recording) R.string.audio_pause else R.string.audio_resume)) {
                    when (state) {
                        AudioRecorder.State.Recording -> rec.pause()
                        AudioRecorder.State.Paused -> rec.resume()
                        AudioRecorder.State.Idle -> if (denied) ask.launch(Manifest.permission.RECORD_AUDIO) else begin()
                    }
                }
                RoundButton(NoteriIcons.Check, stringResource(R.string.audio_save), c.accent, c.onAccent, enabled = state != AudioRecorder.State.Idle) { stopForReview() }
            }
            if (state == AudioRecorder.State.Idle && review == null) {
                androidx.compose.material3.TextButton(onClick = { pick.launch(arrayOf("audio/*")) }, modifier = Modifier.padding(top = Space.m)) {
                    Text(stringResource(R.string.audio_import), style = NoteriTheme.type.label, color = c.accent)
                }
            }
        }
    }
}

@Composable
private fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, bg: androidx.compose.ui.graphics.Color,
                        fg: androidx.compose.ui.graphics.Color, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(Sizes.touch + Space.s).clip(Shapes.capsule).background(bg.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, onClick = onClick).semantics { role = Role.Button; contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = fg, modifier = Modifier.size(Sizes.icon)) }
}

@Composable
private fun BigButton(glyph: Glyph, label: String, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Box(
        Modifier.size(Sizes.addButton + Space.s).clip(Shapes.capsule).background(c.surface2).clickable(onClick = onClick)
            .semantics { role = Role.Button; contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, if (glyph == Glyph.Record) c.danger else c.ink, size = Sizes.icon + Space.s) }
}
