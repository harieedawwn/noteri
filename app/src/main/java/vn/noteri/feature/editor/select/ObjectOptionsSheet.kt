package vn.noteri.feature.editor.select

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.pressScale
import vn.noteri.feature.editor.objects.ArrowStyle
import vn.noteri.feature.editor.objects.HeadStyle
import vn.noteri.feature.library.NoteriSheet
import kotlin.math.roundToInt

/** Everything the "Tùy chọn" sheet of the selection bar can do. */
class ObjectOptionOps(
    val onAlpha: (Float) -> Unit = {},
    val onOrder: (Boolean) -> Unit = {},
    val onTextStep: (Boolean) -> Unit = {},
    val onGroup: (String, Int) -> Unit = { _, _ -> },
    val onUngroup: () -> Unit = {},
    val onGroupStyle: (String, Int) -> Unit = { _, _ -> },
    val onLine: (ArrowStyle?, HeadStyle?, Float?, Int?) -> Unit = { _, _, _, _ -> },
) {
    companion object { val None = ObjectOptionOps() }
}

/**
 * Selection "⋯": opacity, stacking order, text size steps, grouping (name + colour) and the line look of arrows
 * and mind-map branches. Only the sections that apply to the selection are shown.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObjectOptionsSheet(info: SelectionInfo, ops: ObjectOptionOps, onDismiss: () -> Unit) {
    NoteriSheet(onDismiss, stringResource(R.string.sel_options)) { ObjectOptionsContent(info, ops) }
}

/** The body of the options sheet (separate so screenshot tests can draw it without a bottom-sheet window). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObjectOptionsContent(info: SelectionInfo, ops: ObjectOptionOps) {
    val c = NoteriTheme.colors
    run {
        Column(Modifier.heightIn(max = Sizes.sheetMaxWidth).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            if (info.objects > 0) {
                var alpha by remember(info.opacity) { mutableFloatStateOf(info.opacity) }
                Label(stringResource(R.string.sel_opacity) + " · " + stringResource(R.string.percent, (alpha * 100).roundToInt()))
                Slider(
                    value = alpha, onValueChange = { alpha = it }, onValueChangeFinished = { ops.onAlpha(alpha) },
                    valueRange = SelectionActions.MIN_ALPHA..1f,
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
                )
                Label(stringResource(R.string.sel_layer))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    Chip(stringResource(R.string.sel_to_front), false, NoteriIcons.ArrowUp) { ops.onOrder(true) }
                    Chip(stringResource(R.string.sel_to_back), false, NoteriIcons.ArrowDown) { ops.onOrder(false) }
                }
            }
            if (info.texts > 0) {
                Label(stringResource(R.string.text_size))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    Chip(stringResource(R.string.sel_text_bigger), false, NoteriIcons.TextBigger) { ops.onTextStep(true) }
                    Chip(stringResource(R.string.sel_text_smaller), false, NoteriIcons.TextSmaller) { ops.onTextStep(false) }
                }
            }
            if (info.objects >= 2 || info.grouped) GroupSection(info, ops)
            info.line?.let { LineSection(it, ops) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupSection(info: SelectionInfo, ops: ObjectOptionOps) {
    var name by remember(info.groupName) { mutableStateOf(info.groupName) }
    var argb by remember(info.groupArgb) { mutableStateOf(info.groupArgb) }
    Label(stringResource(R.string.sel_group))
    OutlinedTextField(
        value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.sel_group_name)) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    )
    Text(stringResource(R.string.sel_group_color), style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2)
    ColorChoices(GroupColors, argb.takeIf { it != 0 }) { argb = it }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Chip(stringResource(if (info.grouped) R.string.save else R.string.sel_group_do), true, NoteriIcons.Group) {
            if (info.grouped) ops.onGroupStyle(name.trim(), argb) else ops.onGroup(name.trim(), argb)
        }
        if (argb != 0) Chip(stringResource(R.string.sel_group_no_color), false, null) { argb = 0 }
        if (info.grouped) Chip(stringResource(R.string.sel_ungroup), false, null) { ops.onUngroup() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LineSection(line: LineInfo, ops: ObjectOptionOps) {
    var style by remember(line.style) { mutableStateOf(line.style) }
    var head by remember(line.head) { mutableStateOf(line.head) }
    var width by remember(line.width) { mutableFloatStateOf(line.width) }
    var argb by remember(line.argb) { mutableStateOf(line.argb) }
    val c = NoteriTheme.colors
    Label(stringResource(R.string.line_style))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Chip(stringResource(R.string.line_straight), style == ArrowStyle.STRAIGHT, NoteriIcons.Straight) { style = ArrowStyle.STRAIGHT; ops.onLine(style, null, null, null) }
        Chip(stringResource(R.string.line_curve), style == ArrowStyle.CURVE, NoteriIcons.Curved) { style = ArrowStyle.CURVE; ops.onLine(style, null, null, null) }
        Chip(stringResource(R.string.line_elbow), style == ArrowStyle.POLYLINE, NoteriIcons.Elbow) { style = ArrowStyle.POLYLINE; ops.onLine(style, null, null, null) }
    }
    Label(stringResource(R.string.line_head))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Chip(stringResource(R.string.head_none), head == HeadStyle.NONE, null) { head = HeadStyle.NONE; ops.onLine(null, head, null, null) }
        Chip(stringResource(R.string.head_open), head == HeadStyle.OPEN, null) { head = HeadStyle.OPEN; ops.onLine(null, head, null, null) }
        Chip(stringResource(R.string.head_filled), head == HeadStyle.FILLED, null) { head = HeadStyle.FILLED; ops.onLine(null, head, null, null) }
    }
    Label(stringResource(R.string.line_width) + " · " + stringResource(R.string.px_value, width.roundToInt()))
    Slider(
        value = width, onValueChange = { width = it }, onValueChangeFinished = { ops.onLine(null, null, width, null) },
        valueRange = 1f..10f,
        colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
    )
    Label(stringResource(R.string.line_color))
    ColorChoices(RecolorChoices, argb) { argb = it; ops.onLine(null, null, null, it) }
}

@Composable
private fun Label(text: String) = Text(text, style = NoteriTheme.type.headline, color = NoteriTheme.colors.ink)

@Composable
private fun Chip(label: String, on: Boolean, icon: ImageVector?, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Row(
        Modifier.heightIn(min = Sizes.touchMin).background(if (on) c.ink else c.surface2, Shapes.chip)
            .pressScale(onClick, role = Role.Button).padding(horizontal = Space.l)
            .semantics { role = Role.Button; selected = on },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        if (icon != null) Icon(icon, null, tint = if (on) c.bg else c.ink, modifier = Modifier.size(Sizes.iconSmall))
        Text(label, style = NoteriTheme.type.label, color = if (on) c.bg else c.ink, maxLines = 1)
    }
}

/** Outline colours offered for a group (a short, readable set). */
private val GroupColors: List<Int> = RecolorChoices.take(12)
