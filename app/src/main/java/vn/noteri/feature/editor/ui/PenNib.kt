package vn.noteri.feature.editor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import vn.noteri.core.data.settings.FavPen
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.model.InkTool
import vn.noteri.feature.editor.tools.ToolRegistry

/** A pen standing in the dock: its tip shows the ink colour and how thick it writes; a highlighter has a slanted, wide tip. */
@Composable
fun PenNib(pen: FavPen, modifier: Modifier) {
    val c = NoteriTheme.colors
    val spec = ToolRegistry.forInk(pen.tool)
    val f = spec.sizeShare(pen.size)
    val ink = Color(pen.argb)
    Canvas(modifier) {
        val body = EditorTokens.nibBody.toPx(); val line = Sizes.hairline.toPx()
        val tip = EditorTokens.nibMin.toPx() + f * (EditorTokens.nibMax - EditorTokens.nibMin).toPx()
        val l = (size.width - body) / 2; val r = l + body; val mid = size.width / 2
        val shoulder = size.height * SHOULDER; val neck = size.height * NECK; val top = size.height * TOP
        val slant = if (pen.tool == InkTool.HIGHLIGHTER) tip * SLANT else 0f
        drawRoundRect(EditorTokens.nibBarrel, Offset(l, shoulder), Size(body, size.height - shoulder), CornerRadius(line * 2))
        drawRect(ink, Offset(l, shoulder + line * BAND_AT), Size(body, line * BAND))
        val cone = Path().apply { moveTo(l, shoulder); lineTo(mid - tip / 2, neck); lineTo(mid + tip / 2, neck); lineTo(r, shoulder); close() }
        drawPath(cone, EditorTokens.nibCone)
        val nib = Path().apply {
            moveTo(mid - tip / 2, neck)
            if (slant > 0f) { lineTo(mid - tip / 2, top + slant); lineTo(mid + tip / 2, top) }
            else quadraticTo(mid, top - (neck - top) * ROUND, mid + tip / 2, neck)
            lineTo(mid + tip / 2, neck); close()
        }
        // A light edge under the ink keeps a dark tip readable on a dark dock.
        if (c.isDark) drawPath(nib, EditorTokens.nibBarrel, style = Stroke(EditorTokens.nibEdge.toPx() * 2))
        drawPath(nib, ink)
        if (!c.isDark) drawPath(nib, c.ink2.copy(alpha = EDGE), style = Stroke(line))
        val outline = Path().apply { moveTo(l, size.height); lineTo(l, shoulder); lineTo(mid - tip / 2, neck); moveTo(mid + tip / 2, neck); lineTo(r, shoulder); lineTo(r, size.height) }
        drawPath(outline, c.ink2.copy(alpha = EDGE), style = Stroke(line))
    }
}

private const val TOP = 0.14f
private const val NECK = 0.34f
private const val SHOULDER = 0.56f
private const val SLANT = 0.45f
private const val ROUND = 0.6f
private const val BAND = 3f
private const val BAND_AT = 3f
private const val EDGE = 0.75f
