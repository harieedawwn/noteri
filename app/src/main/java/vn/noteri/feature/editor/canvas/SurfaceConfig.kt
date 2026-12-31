package vn.noteri.feature.editor.canvas

import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PenOffset
import vn.noteri.feature.editor.select.SnapLevel
import vn.noteri.feature.editor.tools.ShapeMode
import vn.noteri.feature.editor.tools.ToolKind

/** Everything the drawing surface needs from settings and the dock; set from Compose on change. */
data class SurfaceConfig(
    val kind: ToolKind = ToolKind.INK,
    val ink: InkTool = InkTool.PEN,
    val argb: Int = android.graphics.Color.BLACK,
    val size: Float = 2f,
    val eraserRadius: Float = 16f,
    /** "Cả nét" = whole strokes, otherwise "Từng phần". */
    val eraserWhole: Boolean = true,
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
    /** "Hình" tool: what a drag draws; "Hít căn chỉnh" level; bold for new text. */
    val shape: ShapeMode = ShapeMode.LINE,
    val snap: SnapLevel = SnapLevel.MEDIUM,
    val bold: Boolean = false,
    /** "Khóa trang vào giữa" and the PDF page magnet (P11). */
    val lockCenter: Boolean = false,
    val magnet: Boolean = false,
    /** Multi-finger tap actions (P20) and the hint in an empty text box. */
    val gestures: vn.noteri.feature.editor.input.GestureMap = vn.noteri.feature.editor.input.GestureMap.Default,
    val textHint: String = "",
    /** "Chế độ mượt": only on-screen pages cached, no tile fades. */
    val smooth: Boolean = false,
    /** "Giữ bút để nắn hình": a stroke that ends with the pen resting 500 ms is snapped to a line or shape (never the highlighter). */
    val holdToShape: Boolean = false,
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
    /** The reader scrolled to the end of the last page. */
    fun reachedEnd() {}
    fun stylusSeen()
    /** Drawing started / ended. Only for listeners that need it; the editor chrome never reacts to it. */
    fun drawing(active: Boolean) {}

    // ---- objects and selection (P07) ----
    /** An edit built by the surface (shape drawn, selection moved…): push it as one undo step. */
    fun edit(cmd: vn.noteri.feature.editor.undo.Command) {}
    /** The selection changed (the action bar follows it). */
    fun selectionChanged() {}
    /** Text tool: tap at ([x],[y]) on [page]; [objectId] ≠ 0 = edit that text box / node. */
    fun requestText(page: Int, objectId: Long, x: Float, y: Float) {}
    /** Image tool: tap at ([x],[y]) on [page]. */
    fun requestImage(page: Int, x: Float, y: Float) {}
    /** Mind-map mode: tap on empty paper ([parentId] 0) or on a node. */
    fun requestMind(page: Int, parentId: Long, x: Float, y: Float) {}
    /** Sticky tool: tap at ([x],[y]) on [page] puts a paper there. */
    fun requestSticky(page: Int, x: Float, y: Float) {}
    /** The text being typed on the page is now [text]. */
    fun typed(text: String) {}
    /** A tap beside the text being typed: keep it and stop. */
    fun typingDone() {}
    /** A multi-finger tap resolved to [action] (undo, hide the dock…). True when it changed something (light haptic). */
    fun gesture(action: vn.noteri.feature.editor.input.GestureAction): Boolean = false
    /** Tap on an audio mark: play recording [audioId] from [posMs]. */
    fun playAudioMark(audioId: String, posMs: Long) {}
    /** Tap on a link label: open that note. */
    fun openLink(docId: String) {}
}
