package vn.noteri.feature.editor.tools

import vn.noteri.R
import vn.noteri.core.design.NoteriIcons

/** Pastel papers of the sticky-note tool and the mind-map nodes (content colours, same set the legacy app offered). */
object PastelColors {
    val all: List<Int> = listOf(
        0xFFFFF3A8.toInt(), 0xFFFFD6A5.toInt(), 0xFFFFB5B5.toInt(), 0xFFF7C6E3.toInt(),
        0xFFD7C6FF.toInt(), 0xFFB7DDFF.toInt(), 0xFFB5F0D2.toInt(), 0xFFD9F2A6.toInt(),
    )
}

/** "Giấy note": tap to put a sticky paper there and type on it. Size = text size in points. */
val StickyTool = ToolSpec(
    id = "sticky", label = R.string.tool_sticky, icon = NoteriIcons.Sticky, kind = ToolKind.STICKY,
    sizes = listOf(12f, 14f, 16f, 20f, 26f), defaultSize = 2, colors = PastelColors.all, minSize = 8f, maxSize = 48f,
)
