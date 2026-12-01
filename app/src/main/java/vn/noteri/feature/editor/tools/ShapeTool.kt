package vn.noteri.feature.editor.tools

import vn.noteri.core.design.NoteriIcons
import androidx.compose.ui.graphics.toArgb
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import vn.noteri.R
import vn.noteri.core.design.InkColors

/** What the "Hình" tool draws on a drag (or a tap, for the mind map). */
enum class ShapeMode(@StringRes val label: Int, val icon: ImageVector) {
    LINE(R.string.shape_line, NoteriIcons.Line),
    ELLIPSE(R.string.shape_ellipse, NoteriIcons.Ellipse),
    RECT(R.string.shape_rect, NoteriIcons.Rect),
    TRIANGLE(R.string.shape_triangle, NoteriIcons.Triangle),
    ARROW(R.string.shape_arrow, NoteriIcons.Arrow),
    CURVE_ARROW(R.string.shape_curve_arrow, NoteriIcons.CurveArrow),
    MIND(R.string.shape_mind, NoteriIcons.Mind);

    companion object { fun of(i: Int) = entries.getOrElse(i) { LINE } }
}

/** "Hình": shapes, arrows and the mind map. Size = line width in points. */
val ShapeTool = ToolSpec(
    id = "shape", label = R.string.tool_shape, icon = NoteriIcons.Shapes, kind = ToolKind.SHAPE,
    sizes = listOf(1.5f, 2.5f, 4f, 6f, 9f), defaultSize = 1, colors = InkColors.all.map { it.toArgb() },
)
