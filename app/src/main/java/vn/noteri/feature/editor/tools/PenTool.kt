package vn.noteri.feature.editor.tools

import androidx.compose.ui.graphics.toArgb
import vn.noteri.R
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.model.InkTool

/** "Bút": pressure-sensitive pen. */
val PenTool = ToolSpec(
    id = "pen", label = R.string.tool_pen, icon = NoteriIcons.Pen, kind = ToolKind.INK, ink = InkTool.PEN,
    sizes = listOf(1.2f, 2f, 3f, 4.5f, 7f), defaultSize = 1, colors = InkColors.all.map { it.toArgb() },
)
