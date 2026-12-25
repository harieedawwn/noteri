package vn.noteri.feature.library

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import vn.noteri.core.design.Motion
import vn.noteri.core.model.Doc

/** Grid and shelf keys of folder pockets start with this; doc cells use the plain doc id. */
internal const val FOLDER_KEY = "f-"
/** Grid key of the horizontal folder shelf on the library tab. */
internal const val SHELF_KEY = "folders"

/**
 * Where cells rest, in grid coordinates, without running animations or the lift. Lazy layouts report item offsets
 * without the content padding, so it is added here ([padX] = left padding of the grid).
 */
internal class Slots(private val grid: LazyStaggeredGridState, private val padX: Float, private val shelf: LazyListState?) {
    private val pad: Offset get() = Offset(padX, grid.layoutInfo.beforeContentPadding.toFloat())

    fun shelfRect(): Rect? {
        val s = shelf ?: return null
        val row = grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == SHELF_KEY } ?: return null
        return Rect(0f, row.offset.y + pad.y, s.layoutInfo.viewportSize.width.toFloat(), row.offset.y + pad.y + row.size.height)
    }

    fun rect(key: String): Rect? {
        grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.let {
            return Rect(it.offset.x + pad.x, it.offset.y + pad.y, it.offset.x + pad.x + it.size.width, it.offset.y + pad.y + it.size.height)
        }
        val row = shelfRect() ?: return null
        val info = shelf!!.layoutInfo
        val i = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
        val left = (i.offset - info.viewportStartOffset).toFloat()
        return Rect(left, row.top, left + i.size, row.bottom)
    }

    /** The cell under [p] whose key passes [ok]. */
    fun hit(p: Offset, ok: (String) -> Boolean): String? {
        for (i in grid.layoutInfo.visibleItemsInfo) { val k = i.key as? String; if (k != null && ok(k) && rect(k)?.contains(p) == true) return k }
        val row = shelfRect()?.takeIf { it.contains(p) } ?: return null
        for (i in shelf!!.layoutInfo.visibleItemsInfo) { val k = i.key as? String; if (k != null && ok(k) && row.height > 0 && rect(k)?.contains(p) == true) return k }
        return null
    }
}

/**
 * Long-press + drag in the library: docs and folders reorder (neighbours slide aside), both drop into folder pockets, and inside
 * a folder the top edge moves them one level up. Per-frame state is only read in graphicsLayer lambdas, so dragging does not
 * recompose the grid.
 */
@Stable
class DragState {
    /** The doc being dragged, or null. */
    var dragId by mutableStateOf<String?>(null)
        private set
    /** The folder being dragged, or null. */
    var dragFolder by mutableStateOf<String?>(null)
        private set
    /** The folder that would receive the held item. */
    var overFolder by mutableStateOf<String?>(null)
        private set
    /** True while the pointer is in the top-edge zone and the current folder has somewhere to go up to. */
    var overUp by mutableStateOf(false)
        private set
    /** Set by the folder screen: dragging to the top edge moves the item one level up. */
    var upEnabled = false
    /** Ids in display order while a drag is live; null otherwise. */
    private var live by mutableStateOf<List<String>?>(null)
    private var liveFolders by mutableStateOf<List<String>?>(null)
    /** The order just dropped, shown until the database reports it, so the cells do not jump back and forth. */
    var pending by mutableStateOf<List<String>?>(null)
        private set
    var pendingFolders by mutableStateOf<List<String>?>(null)
        private set
    var pointer by mutableStateOf(Offset.Zero)
        private set
    /** The released cell on its way to its slot, or into a pocket. */
    internal var landing by mutableStateOf<Landing?>(null)
        private set
    internal val landed = Animatable(0f)
    private var grab = Offset.Zero
    private var startAt = Offset.Zero
    internal var wasMoved = false
        private set

    internal class Landing(val key: String, val from: Offset, val into: Rect?)

    /** Grid or shelf key of the held cell. */
    internal val heldKey: String? get() = dragId ?: dragFolder?.let { FOLDER_KEY + it }

    fun order(docs: List<Doc>): List<Doc> = arranged(docs, live ?: pending) { it.id }
    fun orderFolders(folders: List<FolderUi>): List<FolderUi> = arranged(folders, liveFolders ?: pendingFolders) { it.folder.id }

    /** [items] in the order of [ids]; unchanged when an item came or went meanwhile. */
    private inline fun <T> arranged(items: List<T>, ids: List<String>?, id: (T) -> String): List<T> {
        if (ids == null) return items
        val byId = items.associateBy(id)
        val out = ids.mapNotNull { byId[it] }
        return if (out.size == items.size) out else items
    }

    internal fun start(key: String, docs: List<String>, folders: List<String>, at: Offset, topLeft: Offset) {
        if (key.startsWith(FOLDER_KEY)) { dragFolder = key.removePrefix(FOLDER_KEY); liveFolders = folders; pendingFolders = null }
        else { dragId = key; live = docs; pending = null }
        pointer = at; startAt = at; grab = at - topLeft; wasMoved = false; overFolder = null
    }

    internal fun move(at: Offset, slots: Slots) {
        pointer = at
        if (!wasMoved && (at - startAt).getDistance() > SLOP) wasMoved = true
        if (!wasMoved) return
        overUp = upEnabled && at.y < UP_ZONE
        if (overUp) { overFolder = null; return }
        val held = heldKey ?: return
        val pocket = slots.hit(at) { it != held && it.startsWith(FOLDER_KEY) }?.removePrefix(FOLDER_KEY)
        if (dragFolder != null) moveFolder(at, pocket, slots) else moveDoc(at, pocket, slots)
    }

    private fun moveDoc(at: Offset, pocket: String?, slots: Slots) {
        overFolder = pocket
        if (pocket != null) return
        val id = dragId ?: return
        val l = live ?: return
        val to = slots.hit(at) { it != id && it in l }?.let(l::indexOf) ?: return
        val from = l.indexOf(id)
        if (from >= 0 && from != to) live = l.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** The middle of a pocket takes the folder in; its left and right sides make room before or after it. */
    private fun moveFolder(at: Offset, pocket: String?, slots: Slots) {
        val id = dragFolder ?: return
        val r = pocket?.let { slots.rect(FOLDER_KEY + it) }
        if (r == null) { overFolder = null; return }
        val f = (at.x - r.left) / r.width
        overFolder = pocket.takeIf { f > SIDE && f < 1f - SIDE }
        if (overFolder != null) return
        val rest = (liveFolders ?: return) - id
        val i = rest.indexOf(pocket)
        if (i < 0) return
        val next = rest.toMutableList().apply { add(if (f >= 1f - SIDE) i + 1 else i, id) }
        if (next != liveFolders) liveFolders = next
    }

    /** Top-left of the held cell under the finger. */
    internal fun heldAt(): Offset = pointer - grab

    /** Carries the released cell from the finger to its slot, or shrinks it into the pocket [into]. */
    internal suspend fun land(key: String, from: Offset, into: Rect?, reduced: Boolean) {
        val mine = Landing(key, from, into)
        landing = mine
        try {
            landed.snapTo(0f)
            if (!reduced) landed.animateTo(1f, if (into != null) Motion.exit(Motion.MEDIUM_MS) else Motion.settle())
        } finally { if (landing === mine) landing = null }
    }

    internal fun hold(ids: List<String>) { pending = ids }
    internal fun holdFolders(ids: List<String>) { pendingFolders = ids }
    internal fun settle() { pending = null }
    internal fun settleFolders() { pendingFolders = null }

    internal fun finish(): Result {
        val r = Result(dragId, dragFolder, overFolder, live, liveFolders, wasMoved, overUp)
        dragId = null; dragFolder = null; overFolder = null; live = null; liveFolders = null; overUp = false
        return r
    }

    internal class Result(val doc: String?, val folder: String?, val into: String?, val docs: List<String>?, val folders: List<String>?, val moved: Boolean, val up: Boolean)

    private companion object {
        const val SLOP = 24f
        const val UP_ZONE = 56f
        const val SIDE = 0.28f
    }
}
