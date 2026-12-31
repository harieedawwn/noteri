package vn.noteri.feature.editor.tools

import vn.noteri.R
import vn.noteri.core.design.ToolIcons

/**
 * "Con trỏ": the default tool. One finger pans, two pinch; hold still 350ms then drag = lasso; tap or drag an object
 * moves it. Its tile is also the dock's handle: a tap folds the dock into it or opens it again.
 */
val CursorTool = ToolSpec(
    id = "cursor", label = R.string.tool_cursor, icon = ToolIcons.Cursor, kind = ToolKind.CURSOR, sizes = listOf(1f), defaultSize = 0,
)
