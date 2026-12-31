package vn.noteri.feature.editor.select

import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.PageObject

/**
 * The text being typed on the page, shared by the view model (which commits it) and the surface (which draws it and
 * holds the caret). The document stays as it was until the session ends: what the edit changes is worked out by [plan]
 * on every key, hidden from page rendering and drawn by the surface instead.
 */
class Typing(private val doc: () -> InkDocument? = { null }, private val plan: (TextEdit) -> EditItems? = { null }) {
    /** Set by the surface: the text, its look or the session changed. */
    var onChange: () -> Unit = {}
    /** The session with its current text and look; null = nobody is typing. */
    var edit: TextEdit? = null; private set
    val active get() = edit != null

    /** The objects the edit adds or changes, as they look now, and the one being typed into. */
    var live: List<PageObject> = emptyList(); private set
    var target: PageObject? = null; private set
    /** Nodes whose mind-map lines touch a [live] node. */
    var links: List<PageObject> = emptyList(); private set
    private var held: Set<Long> = emptySet()

    fun start(e: TextEdit) { edit = e; update() }

    fun change(e: TextEdit) { if (edit != null && edit != e) { edit = e; update() } }

    /** Ends the session and gives the page its objects back; the caller applies the returned edit. */
    fun stop(): TextEdit? {
        val e = edit ?: return null
        edit = null
        if (held.isNotEmpty()) { held = emptySet(); doc()?.takeIf { e.page < it.pageCount }?.hold(e.page, held) }
        return e
    }

    private fun update() {
        val e = edit ?: return; val d = doc() ?: return
        val changes = plan(e)?.objectChanges().orEmpty()
        live = changes.mapNotNull { it.after }
        target = live.firstOrNull { it.id == e.id }
        val ids = changes.mapNotNullTo(HashSet()) { it.before?.id }
        if (ids != held) { held = ids; d.hold(e.page, ids) }
        links = around(d.objects(e.page))
        onChange()
    }

    private fun around(all: List<PageObject>): List<PageObject> {
        if (live.none { it is MindNode }) return emptyList()
        val now = live.associateBy { it.id }
        val nodes = all.filterIsInstance<MindNode>().map { now[it.id] as? MindNode ?: it } + live.filterIsInstance<MindNode>().filter { n -> all.none { it.id == n.id } }
        val parents = live.mapNotNullTo(HashSet()) { (it as? MindNode)?.parentId }
        return nodes.filter { it.id in now || it.id in parents || it.parentId in now }
    }
}
