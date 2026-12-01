package vn.noteri.feature.library

import androidx.compose.runtime.LaunchedEffect
import vn.noteri.core.sound.UiSound
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.model.Folder
import vn.noteri.feature.audio.tapOrHold

/** Bottom sheet with the app's surface and a width cap for tablets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteriSheet(onDismiss: () -> Unit, title: String? = null, content: @Composable () -> Unit) {
    val c = NoteriTheme.colors
    LaunchedEffect(Unit) { UiSound.Sheet.play() }
    ModalBottomSheet(
        onDismissRequest = onDismiss, containerColor = c.surface, shape = Shapes.sheet, sheetMaxWidth = Sizes.sheetMaxWidth,
    ) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = Space.screen).padding(bottom = Space.l)) {
            if (title != null) {
                Text(title, style = NoteriTheme.type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = Space.m))
            }
            content()
        }
    }
}

@Composable
fun ActionRow(icon: ImageVector, label: String, onClick: () -> Unit, danger: Boolean = false) {
    val c = NoteriTheme.colors
    val tint = if (danger) c.danger else c.ink
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clickable(onClick = onClick).semantics { role = Role.Button },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(Sizes.icon))
        Text(label, style = NoteriTheme.type.body, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = Space.l))
    }
}

/** Equal-size create tiles, two per row (features.md "Create sheet"). */
@Composable
fun CreateTiles(
    onPage: () -> Unit, onNote: () -> Unit, onPdf: () -> Unit, onImage: () -> Unit, onAudio: () -> Unit, onFolder: () -> Unit,
    onAudioHold: (Boolean) -> Unit = {}, audioRecording: Boolean = false,
) {
    val tiles = listOf(
        Triple(NoteriIcons.File, R.string.create_page, onPage),
        Triple(NoteriIcons.Note, R.string.create_note, onNote),
        Triple(NoteriIcons.Archive, R.string.create_pdf, onPdf),
        Triple(NoteriIcons.Image, R.string.create_image, onImage),
        Triple(NoteriIcons.Mic, R.string.create_audio, onAudio),
        Triple(NoteriIcons.Folder, R.string.create_folder, onFolder),
    )
    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                row.forEach { (icon, label, action) ->
                    val isAudio = label == R.string.create_audio
                    val press = if (isAudio) Modifier.tapOrHold(action, onAudioHold) else Modifier.clickable(onClick = action)
                    Column(
                        Modifier.weight(1f).heightIn(min = Sizes.touch * 2).background(NoteriTheme.colors.surface2, Shapes.card)
                            .then(press).padding(Space.l).semantics { role = Role.Button },
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Icon(icon, null, tint = NoteriTheme.colors.accent, modifier = Modifier.size(Sizes.icon))
                        Text(stringResource(if (isAudio && audioRecording) R.string.audio_hold_recording else label),
                            style = NoteriTheme.type.headline, color = if (isAudio && audioRecording) NoteriTheme.colors.danger else NoteriTheme.colors.ink,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.m))
                    }
                }
            }
        }
    }
}

/** Destinations for "Chuyển tới…": the library root plus every folder (path shown), minus [exclude] and its subtree. */
@Composable
fun MoveList(data: LibraryData, exclude: Set<String>, onPick: (String?) -> Unit) {
    val targets: List<Folder> = data.folders.filter { it.id !in exclude }.sortedBy { data.pathOf(it.id) }
    LazyColumn(Modifier.heightIn(max = Sizes.sheetMaxWidth)) {
        item(key = "root") { ActionRow(NoteriIcons.Library, stringResource(R.string.move_root), { onPick(null) }) }
        items(targets, key = { it.id }) { f -> ActionRow(NoteriIcons.Folder, data.pathOf(f.id), { onPick(f.id) }) }
    }
}
