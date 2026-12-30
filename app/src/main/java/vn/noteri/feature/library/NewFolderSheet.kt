package vn.noteri.feature.library

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import vn.noteri.R
import vn.noteri.core.design.FolderIcons
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.FolderPocket

/**
 * "Thư mục mới" sheet (P26): a live pocket preview, the name, then colour and icon. The preview gives a small
 * press-like pop when the colour or icon changes (scale only; off with reduced motion). Empty name = "Thư mục mới".
 */
@Composable
fun NewFolderSheet(initialColor: Int, onCreate: (name: String, color: Int, icon: Int) -> Unit, onDismiss: () -> Unit) {
    NoteriSheet(onDismiss, stringResource(R.string.create_folder)) { NewFolderBody(initialColor, onCreate) }
}

/** Sheet content, separate so screenshot tests can render it without a window-level bottom sheet. */
@Composable
fun NewFolderBody(initialColor: Int, onCreate: (name: String, color: Int, icon: Int) -> Unit, initialName: String = "") {
    var name by remember { mutableStateOf(initialName) }
    var color by remember { mutableIntStateOf(initialColor) }
    var icon by remember { mutableIntStateOf(0) }
    // "Hoá 12" gets the flask by itself, until the user chooses an icon.
    var picked by remember { mutableStateOf(false) }
    LaunchedEffect(name) { if (!picked) icon = FolderIcons.suggest(name, 1).firstOrNull()?.index ?: 0 }
    val fallback = stringResource(R.string.folder_untitled)
    val reduced = NoteriTheme.reducedMotion
    val pop = remember { Animatable(1f) }
    LaunchedEffect(color, icon) {
        if (!reduced) { pop.snapTo(Motion.PRESS_SCALE); pop.animateTo(1f, Motion.settle()) }
    }
    val done = { onCreate(name.trim().ifBlank { fallback }, color, icon) }
    Column {
        Box(Modifier.fillMaxWidth().padding(bottom = Space.l), contentAlignment = Alignment.Center) {
            FolderPocket(
                name = name.trim().ifBlank { fallback },
                colorIndex = color, subColors = emptyList(), peekCount = 0, onClick = {},
                modifier = Modifier.width(Sizes.folderPreview).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                icon = FolderIcons.of(icon), peek = { _, _ -> },
            )
        }
        OutlinedTextField(
            value = name, onValueChange = { name = it }, singleLine = true,
            label = { Text(stringResource(R.string.name_label)) }, placeholder = { Text(fallback) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { done() }),
            shape = Shapes.field, modifier = Modifier.fillMaxWidth(),
        )
        Text(stringResource(R.string.folder_color_label), style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2,
            modifier = Modifier.padding(top = Space.l, bottom = Space.s))
        FolderColorPicker(color, { color = it })
        Text(stringResource(R.string.folder_icon_label), style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2,
            modifier = Modifier.padding(top = Space.l, bottom = Space.s))
        FolderIconPicker(icon, color, { icon = it; picked = true }, name = name)
        Button(onClick = done, shape = Shapes.button, modifier = Modifier.fillMaxWidth().padding(top = Space.xl)) {
            Text(stringResource(R.string.create_confirm), style = NoteriTheme.type.headline)
        }
    }
}
