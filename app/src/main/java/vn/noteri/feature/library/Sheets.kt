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
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import vn.noteri.core.design.WindowDims
import vn.noteri.core.design.horizontalSafeArea
import vn.noteri.core.design.isCompactHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.PaperDims
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.model.Folder

/** Bottom sheet with the app's surface and a width cap for tablets. [roomy] = a setup with a picture in it: wider, a slim handle, and in light
 * looks the desk behind it, so white paper stands out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteriSheet(onDismiss: () -> Unit, title: String? = null, roomy: Boolean = false, pad: Dp = Space.screen, content: @Composable () -> Unit) {
    val c = NoteriTheme.colors
    LaunchedEffect(Unit) { UiSound.Sheet.play() }
    // Open fully (no half stop) and scroll when the window is short (P32, QA §I.1/§I.5.3); short windows get a wider
    // sheet so content can sit in columns.
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = state, containerColor = if (roomy && !c.isDark) c.bg else c.surface, shape = Shapes.sheet,
        dragHandle = { if (roomy) SlimHandle() else BottomSheetDefaults.DragHandle() },
        sheetMaxWidth = if (roomy) PaperDims.sheetWide else if (isCompactHeight()) WindowDims.sheetMaxWide else Sizes.sheetMaxWidth,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().horizontalSafeArea()
                .padding(horizontal = pad).padding(bottom = Space.l),
        ) {
            if (title != null) {
                Text(title, style = NoteriTheme.type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = Space.m))
            }
            content()
        }
    }
}

private const val HANDLE = 0.4f

@Composable
private fun SlimHandle() = Box(Modifier.padding(vertical = Space.s).size(Space.xxl, Space.xs).background(NoteriTheme.colors.ink2.copy(alpha = HANDLE), Shapes.capsule))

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

/** Destinations for "Chuyển tới…": the library root plus every folder (path shown), minus [exclude] and its subtree. */
@Composable
fun MoveList(data: LibraryData, exclude: Set<String>, onPick: (String?) -> Unit) {
    val targets: List<Folder> = data.folders.filter { it.id !in exclude }.sortedBy { data.pathOf(it.id) }
    LazyColumn(Modifier.heightIn(max = Sizes.sheetMaxWidth)) {
        item(key = "root") { ActionRow(NoteriIcons.Library, stringResource(R.string.move_root), { onPick(null) }) }
        items(targets, key = { it.id }) { f -> ActionRow(NoteriIcons.Folder, data.pathOf(f.id), { onPick(f.id) }) }
    }
}
