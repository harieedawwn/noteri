package vn.noteri.feature.editor.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import vn.noteri.R
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.FilterChips
import vn.noteri.core.design.components.pressScale
import vn.noteri.feature.editor.objects.ArrowStyle
import vn.noteri.feature.editor.objects.EdgeSpec
import vn.noteri.feature.editor.objects.HeadStyle
import vn.noteri.feature.editor.select.ColorChoices
import vn.noteri.feature.library.NoteriSheet

/** "Sơ đồ tư duy" popup: line style, arrow head, thickness, node colours and "Sắp xếp tự động". Applies to new nodes. */
@Composable
fun MindSheet(
    pref: BrushPref, edge: EdgeSpec, canTidy: Boolean,
    onBrush: (BrushPref) -> Unit, onEdge: (EdgeSpec) -> Unit, onTidy: () -> Unit, onDismiss: () -> Unit,
) {
    val c = NoteriTheme.colors
    NoteriSheet(onDismiss, stringResource(R.string.tool_mind)) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
            Text(stringResource(R.string.line_style), style = NoteriTheme.type.headline, color = c.ink)
            FilterChips(
                listOf(ArrowStyle.STRAIGHT to stringResource(R.string.line_straight), ArrowStyle.CURVE to stringResource(R.string.line_curve),
                    ArrowStyle.POLYLINE to stringResource(R.string.line_elbow)),
                edge.style, { onEdge(edge.copy(style = it)) },
            )
            Text(stringResource(R.string.line_head), style = NoteriTheme.type.headline, color = c.ink)
            FilterChips(
                listOf(false to stringResource(R.string.head_none), true to stringResource(R.string.head_open)),
                edge.head != HeadStyle.NONE, { onEdge(edge.copy(head = if (it) HeadStyle.OPEN else HeadStyle.NONE)) },
            )
            Text(stringResource(R.string.line_width), style = NoteriTheme.type.headline, color = c.ink)
            Slider(
                value = pref.size, onValueChange = { onBrush(pref.copy(size = it)) }, valueRange = MindTool.minSize..MindTool.maxSize,
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
            )
            Text(stringResource(R.string.mind_node_color), style = NoteriTheme.type.headline, color = c.ink)
            ColorChoices(MindTool.colors, pref.argb) { onBrush(pref.copy(argb = it)) }
            if (canTidy) Text(stringResource(R.string.sel_tidy), style = NoteriTheme.type.label, color = c.accent,
                modifier = Modifier.pressScale({ onTidy(); onDismiss() }, role = Role.Button).padding(vertical = Space.s))
        }
    }
}
