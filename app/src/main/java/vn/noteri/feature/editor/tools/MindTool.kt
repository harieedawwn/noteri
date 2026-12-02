package vn.noteri.feature.editor.tools

import vn.noteri.R
import vn.noteri.core.design.NoteriIcons

/** "Sơ đồ tư duy": tap empty paper for a node, "+" for a child, drag the link handle onto another node. Size = line width. */
val MindTool = ToolSpec(
    id = "mind", label = R.string.tool_mind, icon = NoteriIcons.Mind, kind = ToolKind.MIND,
    sizes = listOf(1.5f, 2.2f, 3.5f), defaultSize = 1, colors = PastelColors.all, minSize = 1f, maxSize = 6f,
)
