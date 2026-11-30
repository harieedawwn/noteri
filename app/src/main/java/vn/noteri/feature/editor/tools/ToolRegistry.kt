package vn.noteri.feature.editor.tools

/** Tools in dock order. P07 appends Lasso, Text, Image, Shape (one line each). */
object ToolRegistry {
    val all: List<ToolSpec> = listOf(
        PenTool,
        MarkerTool,
        HighlighterTool,
        EraserTool,
    )

    fun byId(id: String): ToolSpec = all.firstOrNull { it.id == id } ?: PenTool
}
