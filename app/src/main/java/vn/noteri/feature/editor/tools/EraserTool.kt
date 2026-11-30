package vn.noteri.feature.editor.tools

import vn.noteri.R
import vn.noteri.core.design.NoteriIcons

/** "Tẩy": stroke eraser; removes whole strokes it touches. Size = eraser radius in points. */
val EraserTool = ToolSpec(
    id = "eraser", label = R.string.tool_eraser, icon = NoteriIcons.Eraser, kind = ToolKind.ERASER,
    sizes = listOf(4f, 8f, 16f, 28f, 44f), defaultSize = 2,
)
