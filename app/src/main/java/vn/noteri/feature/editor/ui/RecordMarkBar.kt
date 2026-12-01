package vn.noteri.feature.editor.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.design.material
import vn.noteri.feature.audio.AudioRecorder
import vn.noteri.feature.audio.Waveform

/**
 * Floating pill in the editor: a mic starts a recording; while recording "Gắn mốc" drops a time mark ([onMark] gets the
 * position in ms) and the check stops and saves it as a library audio doc, then [onSaved] receives the doc id so the
 * marks can be placed on the page and tied to it.
 */
@Composable
fun RecordMarkBar(marks: Int, onMark: (Long) -> Unit, onSaved: (String) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val container = remember { (ctx.applicationContext as App).container }
    val rec = container.recorder
    val state by rec.state.collectAsState()
    val elapsed by rec.elapsedMs.collectAsState()
    val scope = rememberCoroutineScope()
    val c = NoteriTheme.colors
    fun begin() { rec.start(container.audio.tempFile()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) begin() }
    fun stop() { val r = rec.stop(); if (r != null) scope.launch { onSaved(container.audio.saveRecording(r, null)) } }

    Row(
        modifier.material(Shapes.button).background(c.surface, Shapes.button).padding(horizontal = Space.s, vertical = Space.xs),
        horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state == AudioRecorder.State.Idle) {
            val label = stringResource(R.string.audio_rec_in_note)
            Icon(NoteriIcons.Mic, label, tint = c.ink, modifier = Modifier.size(Sizes.icon * 1.4f).padding(Space.xs).pressScale({
                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) begin()
                else ask.launch(Manifest.permission.RECORD_AUDIO)
            }, role = Role.Button))
        } else {
            Text(Waveform.clock(elapsed), style = NoteriTheme.type.caption, color = c.danger)
            Text(stringResource(R.string.audio_mark_add) + if (marks > 0) " ($marks)" else "", style = NoteriTheme.type.caption, color = c.accent,
                modifier = Modifier.pressScale({ onMark(elapsed) }, role = Role.Button).padding(Space.xs))
            Icon(NoteriIcons.Check, stringResource(R.string.audio_save), tint = c.accent,
                modifier = Modifier.size(Sizes.icon * 1.4f).padding(Space.xs).pressScale({ stop() }, role = Role.Button))
        }
    }
}
