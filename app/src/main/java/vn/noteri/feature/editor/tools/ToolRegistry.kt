package vn.noteri.feature.editor.tools

import androidx.compose.ui.graphics.toArgb
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.data.settings.DockLayout
import vn.noteri.core.data.settings.FavPen
import vn.noteri.core.design.InkColors
import vn.noteri.core.model.InkTool

/** Tools in dock order: cursor, pen, highlighter, eraser, text, image, sticky, mind map, tape. */
object ToolRegistry {
    val all: List<ToolSpec> = listOf(
        CursorTool,
        PenTool,
        HighlighterTool,
        EraserTool,
        TextTool,
        ImageTool,
        StickyTool,
        MindTool,
        TapeTool,
    )

    /** Not in the dock any more (the cursor selects; shapes were dropped in v4) but still resolvable for saved state and old docs. */
    private val hidden: List<ToolSpec> = listOf(LassoTool, ShapeTool)

    /** Tools the dock keeps in its own order after the cursor; the ink tools are there as favourite pens. */
    val dockIds: List<String> = all.filter { it.kind != ToolKind.CURSOR && it.kind != ToolKind.INK }.map { it.id }

    fun forInk(ink: InkTool): ToolSpec = all.firstOrNull { it.ink == ink } ?: PenTool

    /** First start: today's pen, a red pen like it, the current highlighter, then the tools ([brush] = the saved choice). */
    fun defaultDock(brush: (ToolSpec) -> BrushPref): DockLayout {
        val red = InkColors.all[2].toArgb()
        val pen = brush(PenTool); val mark = brush(HighlighterTool)
        return DockLayout(
            listOf(FavPen("p1", InkTool.PEN, pen.argb, pen.size), FavPen("p2", InkTool.PEN, if (pen.argb == red) InkColors.all[0].toArgb() else red, pen.size),
                FavPen("p3", InkTool.HIGHLIGHTER, mark.argb, mark.size)),
            listOf("p1", "p2", "p3") + dockIds,
        )
    }

    fun byId(id: String): ToolSpec = all.firstOrNull { it.id == id } ?: hidden.firstOrNull { it.id == id } ?: PenTool
}
