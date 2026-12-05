package vn.noteri.feature.editor.tools

/** Tools in dock order: cursor, pen, highlighter, eraser, text, image, sticky, mind map. */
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
    )

    /** Not in the dock any more (the cursor selects; shapes were dropped in v4) but still resolvable for saved state and old docs. */
    private val hidden: List<ToolSpec> = listOf(LassoTool, ShapeTool)

    fun byId(id: String): ToolSpec = all.firstOrNull { it.id == id } ?: hidden.firstOrNull { it.id == id } ?: PenTool
}
