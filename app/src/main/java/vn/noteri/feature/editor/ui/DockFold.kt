package vn.noteri.feature.editor.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import vn.noteri.core.data.settings.DockPos
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.Motion

/**
 * The dock folded into its cursor. [at] is where the lone cursor sits (null = open); the open dock keeps its own
 * [DockPos], moved along whenever the cursor is dropped somewhere else ([DockMath.unfold]). [progress] 0 = open, 1 = folded:
 * the dock stays laid out at full size and only its outline, tiles' alpha and offset follow it.
 */
@Stable
class DockFold(start: DockPos? = null) {
    var at by mutableStateOf(start); private set
    /** The last [at]: an opening dock grows out of it. */
    var last = start; private set
    val progress = Animatable(if (start == null) 0f else 1f)
    /** Tiles exist; false once the dock rests folded. Changes only at the two ends of the animation. */
    val tiles by derivedStateOf { at == null || progress.value < 1f }

    /** Px, set by [ToolDock]: the dock with only the cursor, and with everything, lying and standing. */
    var small = IntSize.Zero
    var row = IntSize.Zero
    var column = IntSize.Zero
    /** Top-left of the open dock, set by the placement. */
    var homeX = 0; var homeY = 0

    fun toggle(scope: CoroutineScope, edge: Int, box: IntSize, reduced: Boolean) {
        val fold = at == null
        if (fold) { if (box.width == 0 || box.height == 0) return; moveTo(DockMath.fold(edge, homeX, homeY, small, box)) } else at = null
        val to = if (fold) 1f else 0f
        scope.launch { if (reduced) progress.snapTo(to) else progress.animateTo(to, Motion.emphasized(Motion.MEDIUM_MS)) }
    }

    fun moveTo(p: DockPos) { at = p; last = p }

    companion object {
        val Saver = Saver<DockFold, String>({ it.at?.encode().orEmpty() }, { DockFold(if (it.isEmpty()) null else DockPos.parse(it)) })
    }
}

/** One per open document, so every newly opened one starts with the full dock. */
@Composable
fun rememberDockFold(docId: String): DockFold = rememberSaveable(docId, saver = DockFold.Saver) { DockFold() }

/** The dock's outline: the whole of it when open, shrinking to the cursor at its start. */
class DockShape(private val fold: DockFold) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = fold.progress.value
        val r = with(density) { lerp(EditorTokens.dockRadius.toPx(), EditorTokens.dockRadiusFolded.toPx(), p) }
        val w = lerp(size.width, minOf(size.width, fold.small.width.toFloat()), p); val h = lerp(size.height, minOf(size.height, fold.small.height.toFloat()), p)
        return Outline.Rounded(RoundRect(0f, 0f, w, h, CornerRadius(minOf(r, w / 2, h / 2))))
    }
}
