package vn.noteri.feature.editor.select

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.design.material
import vn.noteri.core.design.NoteriIcons

enum class SelAction { DELETE, DUPLICATE, COLOR, COPY_IMAGE, LOCK, FLIP, CROP, EDIT_TEXT, TIDY, STRAIGHTEN, NEATEN, MORE }

/** Floating action bar above the dock while something is selected. Scrolls sideways on narrow phones. */
@Composable
fun SelectionBar(info: SelectionInfo, onAction: (SelAction) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(EditorTokens.dockRadius)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.widthIn(max = BAR_MAX).material(shape).horizontalScroll(rememberScrollState()).padding(EditorTokens.dockPad),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            Text(stringResource(R.string.sel_count, info.count), style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2,
                maxLines = 1, modifier = Modifier.padding(horizontal = Space.s))
            if (info.canEditText) Item(NoteriIcons.Edit, R.string.sel_edit) { onAction(SelAction.EDIT_TEXT) }
            if (info.mindNodes > 0) Item(NoteriIcons.Tidy, R.string.sel_tidy) { onAction(SelAction.TIDY) }
            if (info.strokes > 1) Item(NoteriIcons.Straight, R.string.sel_straighten) { onAction(SelAction.STRAIGHTEN) }
            if (info.strokes > 0) Item(NoteriIcons.Pen, R.string.sel_neaten) { onAction(SelAction.NEATEN) }
            if (info.isImage) { Item(NoteriIcons.Flip, R.string.sel_flip) { onAction(SelAction.FLIP) }; Item(NoteriIcons.Crop, R.string.sel_crop) { onAction(SelAction.CROP) } }
            if (info.hasColor) Item(NoteriIcons.Palette, R.string.sel_color) { onAction(SelAction.COLOR) }
            Item(NoteriIcons.Copy, R.string.sel_duplicate) { onAction(SelAction.DUPLICATE) }
            Item(NoteriIcons.Image, R.string.sel_copy_image) { onAction(SelAction.COPY_IMAGE) }
            if (info.objects > 0) Item(if (info.allLocked) NoteriIcons.Unlock else NoteriIcons.Lock,
                if (info.allLocked) R.string.sel_unlock else R.string.sel_lock) { onAction(SelAction.LOCK) }
            if (info.objects > 0) Item(NoteriIcons.More, R.string.sel_options) { onAction(SelAction.MORE) }
            Item(NoteriIcons.Trash, R.string.sel_delete, danger = true) { onAction(SelAction.DELETE) }
        }
    }
}

@Composable
private fun Item(icon: ImageVector, label: Int, danger: Boolean = false, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val text = stringResource(label)
    Box(
        Modifier.size(Sizes.touch).pressScale(onClick, role = Role.Button).semantics { contentDescription = text },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (danger) c.danger else c.ink, modifier = Modifier.size(Sizes.icon)) }
}

private val BAR_MAX = Sizes.updateCardMax
