package vn.noteri.feature.editor.ui

import vn.noteri.core.design.isCompactHeight
import vn.noteri.feature.settings.Segmented

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import vn.noteri.R
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.FolderColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.pressScale
import vn.noteri.feature.editor.tools.ToolSpec
import vn.noteri.feature.library.NoteriSheet

/** Colour (5 defaults + recent + more) and size (5 presets + slider) for one tool. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrushSheet(
    tool: ToolSpec, pref: BrushPref, recent: List<Int>, onChange: (BrushPref) -> Unit, onDismiss: () -> Unit,
    saved: List<Int> = emptyList(), onToggleSaved: (Int) -> Unit = {},
    eraserWhole: Boolean = true, onEraserWhole: (Boolean) -> Unit = {},
) {
    val c = NoteriTheme.colors
    var cur by remember(tool.id) { mutableStateOf(pref) }
    var more by remember { mutableStateOf(false) }
    fun set(p: BrushPref) { cur = p; onChange(p) }
    NoteriSheet(onDismiss, stringResource(tool.label)) {
        // Phone landscape: colours on the left, size on the right, so nothing needs scrolling (QA §I.5.3).
        val twoCols = isCompactHeight()
        val colours: @Composable () -> Unit = {
            if (tool.colors.isNotEmpty()) {
                Label(stringResource(R.string.editor_color))
                SwatchRow(tool.colors, cur.argb) { set(cur.copy(argb = it)) }
                if (recent.isNotEmpty()) {
                    Label(stringResource(R.string.editor_recent_colors))
                    SwatchRow(recent, cur.argb) { set(cur.copy(argb = it)) }
                }
                if (saved.isNotEmpty()) {
                    Label(stringResource(R.string.editor_saved_colors))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        for (col in saved) SwatchDot(col, col == cur.argb, EditorTokens.swatchBig) { set(cur.copy(argb = col)) }
                    }
                }
                val isSaved = cur.argb in saved
                Text(stringResource(if (isSaved) R.string.editor_unsave_color else R.string.editor_save_color), style = NoteriTheme.type.label, color = c.accent,
                    modifier = Modifier.pressScale({ onToggleSaved(cur.argb) }, role = Role.Button).padding(vertical = Space.s))
                if (more) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        for (col in EXTRA) SwatchDot(col, col == cur.argb, EditorTokens.swatchBig) { set(cur.copy(argb = col)) }
                    }
                } else {
                    Text(stringResource(R.string.editor_more_colors), style = NoteriTheme.type.label, color = c.accent,
                        modifier = Modifier.pressScale({ more = true }, role = Role.Button).padding(vertical = Space.s))
                }
            } else {
                Segmented(
                    listOf(false to stringResource(R.string.editor_eraser_partial), true to stringResource(R.string.editor_eraser_whole)),
                    eraserWhole, onEraserWhole, Modifier.fillMaxWidth(),
                )
                Text(stringResource(if (eraserWhole) R.string.editor_eraser_hint else R.string.editor_eraser_partial_hint),
                    style = NoteriTheme.type.body, color = c.ink2)
            }
        }
        val sizes: @Composable () -> Unit = {
            Label(stringResource(if (tool.colors.isEmpty()) R.string.editor_eraser_size else R.string.editor_size))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                tool.sizes.forEachIndexed { i, s ->
                    SizeDot(i, tool.sizes.size, s == cur.size, if (tool.colors.isEmpty()) c.ink2 else if (cur.argb == BLACK) c.ink else Color(cur.argb)) {
                        set(cur.copy(size = s))
                    }
                }
            }
            Slider(
                value = cur.size, onValueChange = { cur = cur.copy(size = it) }, onValueChangeFinished = { onChange(cur) },
                valueRange = tool.minSize..tool.maxSize,
                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
            )
        }
        if (twoCols) Row(horizontalArrangement = Arrangement.spacedBy(Space.xl)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.m)) { colours() }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.m)) { sizes() }
        } else Column(verticalArrangement = Arrangement.spacedBy(Space.m)) { colours(); sizes() }
    }
}

@Composable
private fun Label(text: String) = Text(text, style = NoteriTheme.type.headline, color = NoteriTheme.colors.ink)

@Composable
private fun SwatchRow(colors: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        for (col in colors) SwatchDot(col, col == selected, EditorTokens.swatchBig) { onPick(col) }
    }
}

@Composable
private fun SwatchDot(argb: Int, on: Boolean, size: Dp, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val label = stringResource(R.string.editor_color)
    Box(
        Modifier.size(Sizes.touchMin).pressScale(onClick, role = Role.Button).semantics { contentDescription = label; selected = on },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(size)
                .then(if (on) Modifier.border(EditorTokens.swatchRing, c.accent, CircleShape) else Modifier)
                .padding(if (on) EditorTokens.swatchRing + Sizes.hairline else Sizes.hairline)
                .background(Color(argb), CircleShape)
                .border(Sizes.hairline, c.line, CircleShape),
        )
    }
}

@Composable
private fun SizeDot(i: Int, n: Int, on: Boolean, color: Color, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val label = stringResource(R.string.editor_size_n, i + 1)
    val d = EditorTokens.sizeDotMax * ((i + 1f) / n)
    Box(
        Modifier.size(Sizes.touch).background(if (on) c.surface2 else Color.Transparent, CircleShape)
            .pressScale(onClick, role = Role.Button).semantics { contentDescription = label; selected = on },
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(d).background(color, CircleShape)) }
}

/** "Màu khác": folder and day colours, plus greys. */
private val EXTRA: List<Int> = (FolderColors.all.map { it.front } + DayColors.all.drop(FolderColors.all.size) +
    listOf(Color.Black, Color.DarkGray, Color.Gray)).map { it.toArgb() }.distinct()

/** Pure black ink is drawn with the theme ink so dots stay visible in dark mode. */
private const val BLACK = 0xFF000000.toInt()
