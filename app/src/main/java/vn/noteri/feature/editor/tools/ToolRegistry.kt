package vn.noteri.feature.editor.tools

/** Tools in dock order. */
object ToolRegistry {
    val all: List<ToolSpec> = listOf(
        PenTool,
        MarkerTool,
        HighlighterTool,
        EraserTool,
        LassoTool,
        TextTool,
        ImageTool,
        ShapeTool,
    )

    fun byId(id: String): ToolSpec = all.firstOrNull { it.id == id } ?: PenTool
}
