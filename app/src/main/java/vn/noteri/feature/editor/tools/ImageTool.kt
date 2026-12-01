package vn.noteri.feature.editor.tools

import vn.noteri.R
import vn.noteri.core.design.NoteriIcons

/** "Ảnh": tap where the picture should go, then pick from the gallery or the camera. */
val ImageTool = ToolSpec(
    id = "image", label = R.string.tool_image, icon = NoteriIcons.Image, kind = ToolKind.IMAGE, sizes = listOf(1f), defaultSize = 0,
)
