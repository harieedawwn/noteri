package vn.noteri.feature.editor.tools

import androidx.compose.ui.graphics.toArgb
import vn.noteri.R
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.model.InkTool

/** "Bút dạ": uniform-width marker. */
val MarkerTool = ToolSpec(
    id = "marker", label = R.string.tool_marker, icon = NoteriIcons.Marker, kind = ToolKind.INK, ink = InkTool.MARKER,
    sizes = listOf(2f, 3f, 4.5f, 6.5f, 9f), defaultSize = 1, colors = InkColors.all.map { it.toArgb() },
)
