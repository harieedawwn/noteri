package vn.noteri.feature.editor.tools

import androidx.compose.ui.graphics.toArgb
import vn.noteri.R
import vn.noteri.core.design.FolderColors
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.model.InkTool

/** "Bút đánh dấu": drawn at 55% with multiply, under the ink. */
val HighlighterTool = ToolSpec(
    id = "highlighter", label = R.string.tool_highlighter, icon = NoteriIcons.Highlighter, kind = ToolKind.INK,
    ink = InkTool.HIGHLIGHTER, sizes = listOf(8f, 12f, 16f, 22f, 30f), defaultSize = 2,
    colors = listOf(InkColors.highlighter).plus(listOf(1, 2, 3, 7).map { FolderColors.all[it].front }).map { it.toArgb() },
)
