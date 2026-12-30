package vn.noteri.feature.editor.tools

import vn.noteri.R
import vn.noteri.core.design.ToolIcons

/** "Chọn vùng": draw a loop (or tap) to select strokes and objects; move, scale, rotate, duplicate, delete… */
val LassoTool = ToolSpec(
    id = "lasso", label = R.string.tool_lasso, icon = ToolIcons.Lasso, kind = ToolKind.LASSO, sizes = listOf(1f), defaultSize = 0,
)
