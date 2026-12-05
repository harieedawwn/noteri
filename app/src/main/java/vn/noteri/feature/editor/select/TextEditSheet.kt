package vn.noteri.feature.editor.select

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.pressScale
import vn.noteri.feature.editor.tools.StickyTool
import vn.noteri.feature.editor.tools.ToolRegistry
import vn.noteri.feature.library.NoteriSheet
import androidx.compose.ui.graphics.toArgb
import vn.noteri.feature.settings.SettingsSwitch

/** Typing sheet for a text box or a mind-map node. Closing it (swipe/back) also saves what was typed. */
@Composable
fun TextEditSheet(e: TextEdit, onDone: (text: String, argb: Int, size: Float, bold: Boolean) -> Unit, onDismiss: () -> Unit) {
    val c = NoteriTheme.colors
    var text by remember(e) { mutableStateOf(e.text) }
    var argb by remember(e) { mutableStateOf(e.argb) }
    var size by remember(e) { mutableStateOf(e.size) }
    var bold by remember(e) { mutableStateOf(e.bold) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(e) { runCatching { focus.requestFocus() } }
    val spec = ToolRegistry.byId("text")
    NoteriSheet({ onDone(text, argb, size, bold) },
        stringResource(if (e.mind) R.string.mind_sheet_title else if (e.sticky) R.string.tool_sticky else R.string.text_sheet_title)) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
            Box(Modifier.fillMaxWidth().heightIn(min = Sizes.searchField * 2, max = Sizes.searchField * 6).background(c.surface2, Shapes.field).padding(Space.m)) {
                if (text.isEmpty()) Text(stringResource(R.string.text_hint), style = NoteriTheme.type.body, color = c.ink2)
                BasicTextField(
                    value = text, onValueChange = { text = it }, textStyle = NoteriTheme.type.body.copy(color = c.ink),
                    cursorBrush = SolidColor(c.accent), modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            if (!e.mind) {
                ColorChoices(if (e.sticky) StickyTool.colors else spec.colors, argb) { argb = it }
                if (!e.sticky) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.text_bold), style = NoteriTheme.type.body, color = c.ink, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    SettingsSwitch(bold) { bold = it }
                }
                Text(stringResource(R.string.text_size), style = NoteriTheme.type.headline, color = c.ink)
                Slider(
                    value = size, onValueChange = { size = it }, valueRange = spec.minSize..spec.maxSize,
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
                )
            }
            Text(stringResource(R.string.text_done), style = NoteriTheme.type.label, color = c.accent,
                modifier = Modifier.pressScale({ onDone(text, argb, size, bold) }, role = Role.Button).padding(vertical = Space.s))
        }
    }
}
