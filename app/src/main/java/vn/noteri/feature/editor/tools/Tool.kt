package vn.noteri.feature.editor.tools

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import vn.noteri.core.model.InkTool
import kotlin.math.ln

/** What a tool does with pen input. */
enum class ToolKind { INK, ERASER, LASSO, TEXT, IMAGE, SHAPE, CURSOR, STICKY, MIND, TAPE }

/**
 * A dock tool. New tool = one file declaring a [ToolSpec] + one line in [ToolRegistry].
 * [sizes] are the 5 presets in page points; [colors] the 5 default colours (empty = no colour picker).
 */
@Immutable
data class ToolSpec(
    val id: String,
    @StringRes val label: Int,
    val icon: ImageVector,
    val kind: ToolKind,
    val ink: InkTool? = null,
    val sizes: List<Float>,
    val defaultSize: Int = 1,
    val colors: List<Int> = emptyList(),
    val minSize: Float = sizes.first() / 2,
    val maxSize: Float = sizes.last() * 2,
) {
    /** Tapping it again in the dock opens its popover. */
    val hasPanel get() = colors.isNotEmpty() || kind == ToolKind.ERASER

    /** 0..1 between the thinnest and thickest size, the same step for each doubling. */
    fun sizeShare(size: Float) = (ln(size / minSize) / ln(maxSize / minSize)).coerceIn(0f, 1f)
}
