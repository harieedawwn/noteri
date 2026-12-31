package vn.noteri.feature.editor.select

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import vn.noteri.R
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.design.material
import vn.noteri.feature.editor.tools.MindTool
import vn.noteri.feature.editor.tools.StickyTool
import vn.noteri.feature.editor.tools.TextTool
import kotlin.math.roundToInt

/** Look of the text being typed, one slim row right above the keyboard: size, bold, colour. A node only has a colour. */
@Composable
fun TypingBar(e: TextEdit, onStyle: (argb: Int, size: Float, bold: Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val spec = if (e.mind) MindTool else if (e.sticky) StickyTool else TextTool
    // The colour it came with is first: always in sight, and on offer when it is not one of the presets.
    val colors = remember(e.id) { listOf(e.argb) + (spec.colors - e.argb) }
    // The empty pointer input keeps a touch between the controls from reaching the page.
    Row(modifier.widthIn(max = Sizes.updateCardMax).material(Shapes.capsule).pointerInput(Unit) {}.padding(horizontal = Space.xs).testTag("typing-bar"),
        verticalAlignment = Alignment.CenterVertically) {
        if (!e.mind) {
            Letter(R.string.sel_text_smaller, "A−") { onStyle(e.argb, TextSteps.next(e.size, false, spec.minSize, spec.maxSize), e.bold) }
            Text(e.size.roundToInt().toString(), style = NoteriTheme.type.label.copy(fontFeatureSettings = "tnum"), color = c.ink2,
                textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.width(Space.xl))
            Letter(R.string.sel_text_bigger, "A+") { onStyle(e.argb, TextSteps.next(e.size, true, spec.minSize, spec.maxSize), e.bold) }
            if (!e.sticky) {
                val label = stringResource(R.string.text_bold)
                Box(Modifier.size(Sizes.touchMin).pressScale({ onStyle(e.argb, e.size, !e.bold) }, role = Role.Button).semantics { contentDescription = label; selected = e.bold },
                    contentAlignment = Alignment.Center) { Icon(NoteriIcons.Bold, null, tint = if (e.bold) c.accent else c.ink, modifier = Modifier.size(Sizes.icon)) }
            }
            Box(Modifier.padding(horizontal = Space.xs).width(Sizes.hairline).height(EditorTokens.swatch).background(c.line))
        }
        Row(Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.Start) {
            for (col in colors) Swatch(col, col == e.argb) { onStyle(col, e.size, e.bold) }
        }
    }
}

@Composable
private fun Letter(label: Int, face: String, onClick: () -> Unit) {
    val text = stringResource(label)
    Box(Modifier.size(Sizes.touchMin).pressScale(onClick, role = Role.Button).semantics { contentDescription = text }, contentAlignment = Alignment.Center) {
        Text(face, style = NoteriTheme.type.headline.copy(fontWeight = FontWeight.SemiBold), color = NoteriTheme.colors.ink, maxLines = 1)
    }
}

@Composable
private fun Swatch(argb: Int, on: Boolean, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val label = stringResource(R.string.editor_color)
    Box(Modifier.size(Sizes.touchMin).pressScale(onClick, role = Role.Button).semantics { contentDescription = label; selected = on }, contentAlignment = Alignment.Center) {
        if (on) Box(Modifier.size(EditorTokens.swatchBig).border(EditorTokens.swatchRing, c.accent, CircleShape))
        Box(Modifier.size(EditorTokens.swatch).background(Color(argb), CircleShape).border(Sizes.hairline, c.line, CircleShape))
    }
}

/** Text sizes grow in steps one can see: 1 pt for small text, 2 up to 32, then 4. */
object TextSteps {
    fun next(size: Float, bigger: Boolean, min: Float, max: Float): Float {
        val now = size.roundToInt()
        val ref = if (bigger) now else now - 1
        val step = if (ref < 16) 1 else if (ref < 32) 2 else 4
        return (if (bigger) (now / step + 1) * step else ((now - 1) / step) * step).toFloat().coerceIn(min, max)
    }
}
