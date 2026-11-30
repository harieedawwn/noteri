package vn.noteri.feature.editor.canvas

import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PenOffset
import vn.noteri.feature.editor.tools.ToolKind

/** Everything the drawing surface needs from settings and the dock; set from Compose on change. */
data class SurfaceConfig(
    val kind: ToolKind = ToolKind.INK,
    val ink: InkTool = InkTool.PEN,
    val argb: Int = android.graphics.Color.BLACK,
    val size: Float = 2f,
    val eraserRadius: Float = 16f,
    val stylusOffset: PenOffset = PenOffset.Identity,
    val fingerOffset: PenOffset = PenOffset.Identity,
    val drawWithFinger: Boolean = false,
    val palmRejection: Boolean = true,
    val smoothing: Float = 0f,
    val reducedMotion: Boolean = false,
    /** Theme colours (desk = bg, line = hairline, accent = hover ring), filled from NoteriTheme. */
    val deskArgb: Int = 0,
    val lineArgb: Int = 0,
    val accentArgb: Int = 0,
    /** Debug builds: frame time + stroke count overlay. */
    val debugOverlay: Boolean = false,
)

/** What the surface reports back. All calls on the main thread. */
interface SurfaceCallbacks {
    /** A finished stroke (already in page-local points). Push it as one undo step. */
    fun commit(page: Int, stroke: InkStroke)
    /** Stroke eraser touched [ids] on [page]: remove them now. */
    fun eraseLive(page: Int, ids: Set<Long>)
    /** Eraser lifted: record everything removed during the gesture as one undo step. */
    fun eraseEnd()
    fun undo()
    fun redo()
    fun visiblePage(page: Int)
    fun stylusSeen()
    /** Drawing started / ended (the dock collapses to a pill while drawing). */
    fun drawing(active: Boolean)
}
