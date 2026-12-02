package vn.noteri.feature.editor.tools

/** Tools in dock order: cursor, pen, highlighter, eraser, text, image, sticky, mind map, shapes. */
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
        ShapeTool,
    )

    /** Not in the dock any more (the cursor selects) but still resolvable for saved state and the pick-after-insert flow. */
    private val hidden: List<ToolSpec> = listOf(LassoTool)

    fun byId(id: String): ToolSpec = all.firstOrNull { it.id == id } ?: hidden.firstOrNull { it.id == id } ?: PenTool
}
