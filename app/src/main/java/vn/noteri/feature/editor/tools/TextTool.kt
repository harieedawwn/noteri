package vn.noteri.feature.editor.tools

import androidx.compose.ui.graphics.toArgb
import vn.noteri.R
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriIcons

/** "Chữ": tap to place a text box exactly there. Size = font size in points. */
val TextTool = ToolSpec(
    id = "text", label = R.string.tool_text, icon = NoteriIcons.Text, kind = ToolKind.TEXT,
    sizes = listOf(12f, 16f, 20f, 28f, 40f), defaultSize = 1, colors = InkColors.all.map { it.toArgb() },
    minSize = 8f, maxSize = 72f,
)
