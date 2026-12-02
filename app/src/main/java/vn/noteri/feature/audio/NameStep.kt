package vn.noteri.feature.audio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space

/** Last step before a recording is kept: a short preview, a name (pre-filled, may be left as is), Lưu / Xóa. */
@Composable
fun NameStep(initial: String, durMs: Long, playing: Boolean, onPlay: () -> Unit, onSave: (String) -> Unit, onDiscard: () -> Unit) {
    val c = NoteriTheme.colors
    var text by remember { mutableStateOf(initial) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(bottom = Space.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            OutlinedButton(onClick = onPlay, shape = Shapes.button) {
                GlyphIcon(if (playing) Glyph.Pause else Glyph.Play, c.accent)
                Text(stringResource(if (playing) R.string.audio_pause_play else R.string.audio_preview), color = c.accent, modifier = Modifier.padding(start = Space.s))
            }
            Text(Waveform.clock(durMs), style = NoteriTheme.type.number, color = c.ink2, maxLines = 1)
        }
        OutlinedTextField(
            value = text, onValueChange = { text = it.take(80) }, singleLine = true,
            label = { Text(stringResource(R.string.name_label)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave(text.trim().ifBlank { initial }) }),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth().padding(top = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            OutlinedButton(onClick = onDiscard, shape = Shapes.button, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.audio_delete), color = c.danger)
            }
            Button(onClick = { onSave(text.trim().ifBlank { initial }) }, shape = Shapes.button, modifier = Modifier.weight(2f)) {
                Text(stringResource(R.string.save))
            }
        }
    }
}
