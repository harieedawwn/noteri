package vn.noteri.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.Motion
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import vn.noteri.R
import vn.noteri.core.design.FolderColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.contentDescription

/** Single-line name dialog (rename, new folder). Empty input keeps the dialog open. */
@Composable
fun NameDialog(title: String, initial: String, confirm: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NoteriTheme.colors.surface,
        shape = Shapes.dialog,
        title = { Text(title, style = NoteriTheme.type.title, color = NoteriTheme.colors.ink) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                label = { Text(stringResource(R.string.name_label)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onDone(text.trim()) }),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) onDone(text.trim()) }) { Text(confirm, color = NoteriTheme.colors.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = NoteriTheme.colors.ink2) } },
    )
}

@Composable
fun FolderColorPicker(selected: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val custom = FolderColors.isCustom(selected)
    var more by remember { mutableStateOf(custom) }
    Column(modifier) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            FolderColors.all.forEachIndexed { i, fc ->
                val on = i == selected
                PickChip(on, onPick = { onPick(i) }, fill = fc.front, ring = fc.front, gap = c.bg) {
                    if (on) Icon(NoteriIcons.Check, null, tint = Color.White, modifier = Modifier.size(Sizes.iconSmall))
                }
            }
            // "Màu khác": shows the picked custom colour, or a palette glyph; toggles the swatch panel below.
            val label = stringResource(R.string.folder_color_more)
            val fill = if (custom) FolderColors.of(selected).front else c.surface2
            PickChip(custom || more, onPick = { more = !more }, fill = fill, ring = if (custom) fill else c.ink2, gap = c.bg, label = label) {
                Icon(if (custom) NoteriIcons.Check else NoteriIcons.Palette, null, tint = if (custom) Color.White else c.ink2, modifier = Modifier.size(Sizes.iconSmall))
            }
        }
        val reduced = NoteriTheme.reducedMotion
        AnimatedVisibility(
            more,
            enter = if (reduced) fadeIn(Motion.standard(0)) else fadeIn(Motion.standard()) + expandVertically(Motion.emphasized(Motion.MEDIUM_MS)),
            exit = if (reduced) fadeOut(Motion.exit(0)) else fadeOut(Motion.exit()) + shrinkVertically(Motion.exit()),
        ) {
            FlowRow(
                Modifier.padding(top = Space.m).clip(Shapes.card).background(c.surface).padding(Space.m),
                horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s),
                maxItemsInEachRow = CUSTOM_PER_ROW,
            ) {
                FolderColors.customs.forEach { col ->
                    val code = col.toArgb()
                    val on = code == selected
                    PickChip(on, onPick = { onPick(code) }, fill = col, ring = col, gap = c.surface) {
                        if (on) Icon(NoteriIcons.Check, null, tint = Color.White, modifier = Modifier.size(Sizes.iconSmall))
                    }
                }
            }
        }
    }
}

private const val CUSTOM_PER_ROW = 5

/** Round radio chip: picked = a coloured ring with a gap, plus a short spring pop (scale only, off with reduced motion). */
@Composable
internal fun PickChip(on: Boolean, onPick: () -> Unit, fill: Color, ring: Color, gap: Color, label: String? = null, content: @Composable () -> Unit) {
    val reduced = NoteriTheme.reducedMotion
    val scale = remember { Animatable(1f) }
    LaunchedEffect(on) { if (on && !reduced) { scale.snapTo(Motion.PRESS_SCALE); scale.animateTo(1f, Motion.settle()) } }
    Box(
        Modifier.size(Sizes.touch).graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .border(Sizes.ring, if (on) ring else Color.Transparent, CircleShape)
            .padding(Sizes.ringBold).border(Sizes.ring, if (on) gap else Color.Transparent, CircleShape)
            .clip(CircleShape).background(fill).clickable(onClick = onPick)
            .semantics { role = Role.RadioButton; selected = on; if (label != null) contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}
