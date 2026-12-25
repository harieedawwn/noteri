package vn.noteri.feature.editor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import vn.noteri.R
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.FolderColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.design.isCompactHeight
import vn.noteri.core.model.InkTool
import vn.noteri.feature.editor.tools.ToolKind
import vn.noteri.feature.editor.tools.ToolSpec
import vn.noteri.feature.settings.Segmented

/** Colours the popover offers besides the tool's own five, and what can be done with the current one. */
class BrushColors(val recent: List<Int> = emptyList(), val saved: List<Int> = emptyList(), val onToggleSaved: (Int) -> Unit = {})

/** Popover content for one tool: live stroke, colours, size. The eraser has its mode instead of colours. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrushPanel(
    tool: ToolSpec, pref: BrushPref, onChange: (BrushPref) -> Unit, colors: BrushColors = BrushColors(),
    eraserWhole: Boolean = true, onEraserWhole: (Boolean) -> Unit = {},
) {
    val c = NoteriTheme.colors
    var cur by remember(tool.id, pref) { mutableStateOf(pref) }
    var more by remember { mutableStateOf(false) }
    fun set(p: BrushPref) { cur = p; onChange(p) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        if (tool.kind == ToolKind.INK) StrokePreview(cur, tool.ink == InkTool.HIGHLIGHTER)
        if (tool.colors.isNotEmpty()) {
            // One scrolling line: the tool's colours, then kept ones, then recent ones.
            val line = (tool.colors + colors.saved + colors.recent + cur.argb).distinct()
            Row(verticalAlignment = Alignment.CenterVertically) {
                val scroll = rememberScrollState()
                // The five defaults share the width; more colours scroll.
                val few = line.size <= tool.colors.size
                Row(Modifier.weight(1f).then(if (few) Modifier else Modifier.edgeFade(scroll).horizontalScroll(scroll))) {
                    for (col in line) SwatchDot(col, col == cur.argb, if (few) Modifier.weight(1f) else Modifier) { set(cur.copy(argb = col)) }
                }
                if (tool.kind != ToolKind.TAPE) MoreColors(more) { more = !more }
            }
            if (more) {
                FlowRow { for (col in EXTRA) SwatchDot(col, col == cur.argb) { set(cur.copy(argb = col)) } }
                PanelAction(stringResource(if (cur.argb in colors.saved) R.string.editor_unsave_color else R.string.editor_save_color)) { colors.onToggleSaved(cur.argb) }
            }
        } else {
            Segmented(
                listOf(false to stringResource(R.string.editor_eraser_partial), true to stringResource(R.string.editor_eraser_whole)),
                eraserWhole, onEraserWhole, Modifier.fillMaxWidth(),
            )
        }
        // Pens show the stroke itself instead of size dots.
        if (tool.kind != ToolKind.INK) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            tool.sizes.forEachIndexed { i, s ->
                SizeDot(i, tool.sizes.size, s == cur.size, if (tool.colors.isEmpty()) c.ink2 else if (cur.argb == BLACK) c.ink else Color(cur.argb)) { set(cur.copy(size = s)) }
            }
        }
        val sizeLabel = stringResource(if (tool.colors.isEmpty()) R.string.editor_eraser_size else R.string.editor_size)
        Slider(
            value = cur.size, onValueChange = { cur = cur.copy(size = it) }, onValueChangeFinished = { onChange(cur) },
            valueRange = tool.minSize..tool.maxSize, modifier = Modifier.semantics { contentDescription = sizeLabel },
            colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2),
        )
    }
}

/** A text button in the popover. */
@Composable
fun PanelAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(label, style = NoteriTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = NoteriTheme.colors.accent,
        modifier = modifier.pressScale(onClick, role = Role.Button).padding(vertical = Space.m))
}

/** The stroke as it will look on an A4 page at fit width, on paper white in both themes. */
@Composable
private fun StrokePreview(p: BrushPref, highlighter: Boolean) {
    Canvas(Modifier.fillMaxWidth().height(if (isCompactHeight()) EditorTokens.strokePreviewCompact else EditorTokens.strokePreview).background(vn.noteri.core.design.PaperColors.white, Shapes.field)) {
        val w = (p.size * size.width / PAGE_PT).coerceAtMost(size.height * 0.8f)
        val m = size.height / 2; val l = size.height * 0.6f; val step = (size.width - 2 * l) / 4
        val path = Path().apply {
            moveTo(l, m)
            for (i in 0 until 4) { val x = l + i * step; val up = if (i % 2 == 0) -1 else 1; cubicTo(x + step * 0.35f, m + up * m * 0.7f, x + step * 0.65f, m + up * m * 0.7f, x + step, m) }
        }
        drawPath(path, Color(p.argb).copy(alpha = if (highlighter) 0.55f else 1f), style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun MoreColors(open: Boolean, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val label = stringResource(R.string.editor_more_colors)
    Box(Modifier.size(Sizes.touchMin).pressScale(onClick, role = Role.Button).semantics { contentDescription = label; selected = open }, contentAlignment = Alignment.Center) {
        Icon(NoteriIcons.Palette, null, tint = if (open) c.accent else c.ink, modifier = Modifier.size(Sizes.icon))
    }
}

@Composable
private fun SwatchDot(argb: Int, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val label = stringResource(R.string.editor_color)
    Box(
        modifier.widthIn(max = Sizes.touchMin).size(Sizes.touchMin).pressScale(onClick, role = Role.Button).semantics { contentDescription = label; selected = on },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(EditorTokens.swatchBig)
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
    ) { Box(Modifier.size(d).background(color, CircleShape).border(Sizes.hairline, c.ink2, CircleShape)) }
}

/** "Màu khác": folder and day colours, plus greys. */
private val EXTRA: List<Int> = (FolderColors.all.map { it.front } + DayColors.all.drop(FolderColors.all.size) +
    listOf(Color.Black, Color.DarkGray, Color.Gray)).map { it.toArgb() }.distinct()

/** Pure black ink is drawn with the theme ink so dots stay visible in dark mode. */
private const val BLACK = 0xFF000000.toInt()
/** A4 width in points. */
private const val PAGE_PT = 595f
