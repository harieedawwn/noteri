package vn.noteri.feature.editor.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import vn.noteri.R
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.FilterChips
import vn.noteri.core.design.components.pressScale
import vn.noteri.feature.editor.select.ColorChoices
import vn.noteri.feature.editor.select.SnapLevel
import vn.noteri.feature.library.NoteriSheet

/** "Hình" options: what to draw, colour, line width and the snap level. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShapeSheet(
    mode: Int, pref: BrushPref, snap: Int,
    onMode: (Int) -> Unit, onBrush: (BrushPref) -> Unit, onSnap: (Int) -> Unit, onDismiss: () -> Unit,
) {
    val c = NoteriTheme.colors
    NoteriSheet(onDismiss, stringResource(R.string.tool_shape)) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                for (m in ShapeMode.entries) {
                    val on = m.ordinal == mode
                    val label = stringResource(m.label)
                    Box(
                        Modifier.size(Sizes.touch).background(if (on) c.surface2 else androidx.compose.ui.graphics.Color.Transparent, Shapes.button)
                            .pressScale({ onMode(m.ordinal) }, role = Role.Button).semantics { contentDescription = label; selected = on },
                        contentAlignment = Alignment.Center,
                    ) { Icon(m.icon, null, tint = if (on) c.accent else c.ink, modifier = Modifier.size(Sizes.icon)) }
                }
            }
            Text(stringResource(ShapeMode.of(mode).label), style = NoteriTheme.type.label, color = c.ink2)
            ColorChoices(ShapeTool.colors, pref.argb) { onBrush(pref.copy(argb = it)) }
            Text(stringResource(R.string.editor_size), style = NoteriTheme.type.headline, color = c.ink)
            Slider(
                value = pref.size, onValueChange = { onBrush(pref.copy(size = it)) }, valueRange = ShapeTool.minSize..ShapeTool.maxSize,
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
            )
            Text(stringResource(R.string.snap_label), style = NoteriTheme.type.headline, color = c.ink)
            FilterChips(
                listOf(SnapLevel.OFF to stringResource(R.string.snap_off), SnapLevel.MEDIUM to stringResource(R.string.snap_medium),
                    SnapLevel.STRONG to stringResource(R.string.snap_strong)),
                SnapLevel.of(snap), { onSnap(it.ordinal) },
            )
            Box(Modifier.padding(bottom = Space.xs))
        }
    }
}
