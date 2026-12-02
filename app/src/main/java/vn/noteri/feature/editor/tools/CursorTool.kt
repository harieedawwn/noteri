package vn.noteri.feature.editor.tools

import vn.noteri.R
import vn.noteri.core.design.NoteriIcons

/**
 * "Con trỏ": the default tool. One finger pans, two pinch; hold still 350ms then drag = lasso; tap or drag an object
 * moves it. Tapping the active cursor collapses the dock to just this button (legacy `compact`).
 */
val CursorTool = ToolSpec(
    id = "cursor", label = R.string.tool_cursor, icon = NoteriIcons.Cursor, kind = ToolKind.CURSOR, sizes = listOf(1f), defaultSize = 0,
)
