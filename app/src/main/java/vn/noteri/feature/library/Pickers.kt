package vn.noteri.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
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
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.PaperPreview
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperDensity
import vn.noteri.core.model.PaperSize
import vn.noteri.core.design.FolderIcons
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.contentDescription
import vn.noteri.core.model.PaperStyle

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

/** Paper colour + pattern + size pickers. [showSize] is false when changing an existing doc (size is fixed). */
@Composable
fun PaperPicker(paper: Paper, onChange: (Paper) -> Unit, showSize: Boolean, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.m)) {
        SectionLabel(stringResource(R.string.paper_color))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            PaperColors.all.forEachIndexed { i, color ->
                val on = i == paper.colorIndex
                Box(
                    Modifier.size(Sizes.touch).background(color, CircleShape)
                        .border(if (on) Sizes.ring else Sizes.hairline, if (on) c.accent else c.line, CircleShape)
                        .clickable { onChange(paper.copy(colorIndex = i)) }
                        .semantics { role = Role.RadioButton; selected = on },
                )
            }
        }
        SectionLabel(stringResource(R.string.paper_pattern))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            PaperStyle.entries.forEach { style ->
                val on = style == paper.style
                Column(
                    Modifier.weight(1f).clickable { onChange(paper.copy(style = style)) }.semantics { role = Role.RadioButton; selected = on },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PaperPreview(
                        paper.copy(style = style, size = PaperSize.SQUARE),
                        Modifier.fillMaxWidth().border(if (on) Sizes.ring else Sizes.hairline, if (on) c.accent else c.line, Shapes.pageThumb),
                    )
                    Text(stringResource(styleLabel(style)), style = NoteriTheme.type.caption, color = c.ink,
                        modifier = Modifier.padding(top = Space.xs))
                }
            }
        }
        if (paper.style != PaperStyle.BLANK) {
            SectionLabel(stringResource(R.string.paper_density))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                PaperDensity.entries.forEach { d ->
                    val on = d == paper.density
                    Box(
                        Modifier.heightIn(min = Sizes.touchMin).background(if (on) c.ink else c.surface2, Shapes.chip)
                            .clickable { onChange(paper.copy(density = d)) }.padding(horizontal = Space.gridH)
                            .semantics { role = Role.RadioButton; selected = on },
                        contentAlignment = Alignment.Center,
                    ) { Text(stringResource(densityLabel(d)), style = NoteriTheme.type.label, color = if (on) c.bg else c.ink) }
                }
            }
        }
        if (showSize) {
            SectionLabel(stringResource(R.string.paper_size))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                PaperSize.entries.forEach { size ->
                    val on = size == paper.size
                    Box(
                        Modifier.heightIn(min = Sizes.touchMin).background(if (on) c.ink else c.surface2, Shapes.chip)
                            .clickable { onChange(paper.copy(size = size)) }.padding(horizontal = Space.gridH)
                            .semantics { role = Role.RadioButton; selected = on },
                        contentAlignment = Alignment.Center,
                    ) { Text(stringResource(sizeLabel(size)), style = NoteriTheme.type.label, color = if (on) c.bg else c.ink) }
                }
            }
        }
    }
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

/**
 * Icon chooser for a folder (legacy "Chọn biểu tượng"): none + the [FolderIcons] glyphs. Unpicked glyphs sit on a
 * quiet surface; the picked one takes the folder's colour, so the row reads like the folder it will become.
 */
@Composable
fun FolderIconPicker(selected: Int, colorIndex: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val fill = FolderColors.of(colorIndex).front
    val none = stringResource(R.string.icon_none)
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Space.m), verticalArrangement = Arrangement.spacedBy(Space.m)) {
        FolderIcons.all.forEachIndexed { i, glyph ->
            val on = i == selected
            val tint = if (on) Color.White else c.ink2
            PickChip(on, onPick = { onPick(i) }, fill = if (on) fill else c.surface2, ring = fill, gap = c.bg, label = if (glyph == null) none else null) {
                if (glyph != null) Icon(glyph, null, tint = tint, modifier = Modifier.size(Sizes.iconSmall))
                else Box(Modifier.size(Sizes.iconSmall).drawBehind {
                    // "None": a single diagonal stroke, the usual no-icon mark.
                    drawLine(tint, Offset(size.width * 0.2f, size.height * 0.8f), Offset(size.width * 0.8f, size.height * 0.2f), Sizes.ring.toPx(), StrokeCap.Round)
                })
            }
        }
    }
}

/** Round radio chip: picked = a coloured ring with a gap, plus a short spring pop (scale only, off with reduced motion). */
@Composable
private fun PickChip(on: Boolean, onPick: () -> Unit, fill: Color, ring: Color, gap: Color, label: String? = null, content: @Composable () -> Unit) {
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

@Composable
private fun SectionLabel(text: String) =
    Text(text, style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2)

private fun densityLabel(d: PaperDensity) = when (d) {
    PaperDensity.LOOSE -> R.string.density_loose
    PaperDensity.NORMAL -> R.string.density_normal
    PaperDensity.TIGHT -> R.string.density_tight
}

private fun styleLabel(s: PaperStyle) = when (s) {
    PaperStyle.BLANK -> R.string.pattern_blank
    PaperStyle.LINED -> R.string.pattern_lined
    PaperStyle.GRID -> R.string.pattern_grid
    PaperStyle.DOTS -> R.string.pattern_dots
}

private fun sizeLabel(s: PaperSize) = when (s) {
    PaperSize.A4 -> R.string.size_a4
    PaperSize.A5 -> R.string.size_a5
    PaperSize.LETTER -> R.string.size_letter
    PaperSize.SQUARE -> R.string.size_square
    PaperSize.INFINITE -> R.string.size_infinite
}
