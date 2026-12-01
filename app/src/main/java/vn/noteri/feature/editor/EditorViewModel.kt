package vn.noteri.feature.editor

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vn.noteri.AppContainer
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.model.Doc
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.tools.ToolRegistry
import vn.noteri.feature.editor.tools.ToolSpec
import vn.noteri.feature.editor.undo.AddPage
import vn.noteri.feature.editor.undo.AddStrokes
import vn.noteri.feature.editor.undo.DeletePage
import vn.noteri.feature.editor.undo.EraseStrokes
import vn.noteri.feature.editor.undo.UndoStack
import vn.noteri.feature.library.thumbs.InkThumbnails
import vn.noteri.core.model.DocKind
import vn.noteri.feature.pdf.PdfBackdrop

@Immutable
data class EditorUi(
    val loading: Boolean = true,
    val title: String = "",
    val paper: Paper = Paper(),
    val pageCount: Int = 1,
    val page: Int = 0,
    val toolId: String = ToolRegistry.all.first().id,
    val ink: InkSettings = InkSettings(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val drawing: Boolean = false,
    /** PDF document: "new page" inserts a blank page after the current one. */
    val pdf: Boolean = false,
    /** Bumps whenever the document changed outside a live stroke; the surface refreshes on it. */
    val tick: Int = 0,
    /** (sequence, page): the surface scrolls to page when the sequence changes. */
    val scrollTo: Pair<Int, Int> = 0 to -1,
) {
    val tool: ToolSpec get() = ToolRegistry.byId(toolId)

    /** Colour/size for a tool: saved choice or the tool's defaults. */
    fun brushFor(t: ToolSpec): BrushPref {
        val saved = t.ink?.let { ink.brushes[it] }
        val size = saved?.size?.takeIf { it > 0f } ?: t.sizes[t.defaultSize]
        return BrushPref(saved?.argb ?: t.colors.firstOrNull() ?: 0, size)
    }
}

/** Owns the open document, its undo history and autosave. The surface talks to it through [SurfaceCallbacks]. */
class EditorViewModel(private val c: AppContainer, private val docId: String, startPage: Int) : ViewModel(), SurfaceCallbacks {
    private val _ui = MutableStateFlow(EditorUi(page = startPage))
    val ui: StateFlow<EditorUi> = _ui

    var document: InkDocument? = null; private set
    /** PDF documents: the page renderer under the ink. Set before [EditorUi.loading] turns false. */
    var backdrop: PdfBackdrop? = null; private set
    private var savedStructure = 0
    private var undoStack: UndoStack? = null
    private var doc: Doc? = null
    private var saveJob: Job? = null
    private var savedChanges = 0L
    private var erasePage = -1
    private val erasedIds = HashSet<Long>()
    private val eraseBatches = ArrayList<List<Pair<Int, InkStroke>>>()

    init {
        viewModelScope.launch {
            val d = c.library.getDoc(docId) ?: return@launch
            doc = d
            val geom = if (d.kind == DocKind.PDF) c.pdf.loadPages(docId).takeIf { it.isNotEmpty() } else null
            val pages = c.pages.readAll(docId, (geom?.size ?: d.pageCount).coerceAtLeast(1))
            val document = InkDocument(pages, geom)
            this@EditorViewModel.document = document
            if (geom != null) openBackdrop(document, geom)
            undoStack = UndoStack(document)
            _ui.update { it.copy(loading = false, title = d.title, paper = d.paper, pageCount = document.pageCount, pdf = geom != null,
                page = it.page.coerceIn(0, document.pageCount - 1)) }
            c.library.markOpened(docId, _ui.value.page)
        }
        viewModelScope.launch { c.inkPrefs.flow.collect { s -> _ui.update { it.copy(ink = s) } } }
    }

    fun selectTool(id: String) = _ui.update { it.copy(toolId = id) }

    fun setBrush(t: ToolSpec, pref: BrushPref) {
        val ink = t.ink
        if (ink == null) { viewModelScope.launch { c.inkPrefs.setEraserSize(pref.size) }; return }
        val recent = (listOf(pref.argb) + _ui.value.ink.recentColors).distinct().filter { it !in t.colors }.take(RECENT)
        viewModelScope.launch { c.inkPrefs.setBrush(ink, pref, recent) }
    }

    fun addPage() {
        val d = document ?: return
        // PDF: a blank page right after the one being read; notebooks append at the end.
        val at = if (d.geom != null) (_ui.value.page + 1).coerceAtMost(d.pageCount) else d.pageCount
        push(AddPage(at))
        _ui.update { it.copy(scrollTo = it.scrollTo.first + 1 to at) }
    }

    fun deletePage(page: Int) {
        val d = document ?: return
        if (d.pageCount <= 1) {
            // Last page: clear it instead of leaving a notebook without pages.
            val all = d.remove(page, d.strokes(page).mapTo(HashSet()) { it.id })
            if (all.isNotEmpty()) { undoStack?.record(EraseStrokes(page, listOf(all))); changed(scrollTo = page) }
            return
        }
        push(DeletePage(page))
    }

    fun goTo(page: Int) = _ui.update { it.copy(scrollTo = it.scrollTo.first + 1 to page) }

    // ---- SurfaceCallbacks ----
    override fun commit(page: Int, stroke: InkStroke) {
        val u = undoStack ?: return
        u.push(AddStrokes(page, listOf(stroke)))
        changed(scroll = false, live = true)
    }

    override fun eraseLive(page: Int, ids: Set<Long>) {
        val d = document ?: return
        if (erasePage != page && erasePage >= 0) eraseEnd()
        erasePage = page
        val fresh = ids.filterTo(HashSet()) { it !in erasedIds }
        if (fresh.isEmpty()) return
        erasedIds += fresh
        eraseBatches += d.remove(page, fresh)
        changed(scroll = false, live = true)
    }

    override fun eraseEnd() {
        val u = undoStack ?: return
        if (erasePage >= 0 && eraseBatches.isNotEmpty()) {
            u.record(EraseStrokes(erasePage, eraseBatches.toList()))
            changed(scroll = false, live = true)
        }
        erasedIds.clear(); eraseBatches.clear(); erasePage = -1
    }

    override fun undo() { undoStack?.undo()?.let { changed(scrollTo = it) } }
    override fun redo() { undoStack?.redo()?.let { changed(scrollTo = it) } }
    override fun visiblePage(page: Int) = _ui.update { it.copy(page = page) }
    override fun stylusSeen() { viewModelScope.launch { c.inkPrefs.markStylusSeen() } }
    override fun drawing(active: Boolean) = _ui.update { it.copy(drawing = active) }

    private fun push(cmd: vn.noteri.feature.editor.undo.Command) {
        undoStack?.push(cmd) ?: return
        changed(scrollTo = cmd.page)
    }

    /** [live] = the surface already shows the change (no refresh tick needed). */
    private fun changed(scroll: Boolean = true, live: Boolean = false, scrollTo: Int = -1) {
        val d = document ?: return
        val u = undoStack ?: return
        _ui.update {
            it.copy(canUndo = u.canUndo, canRedo = u.canRedo, pageCount = d.pageCount,
                tick = if (live) it.tick else it.tick + 1,
                scrollTo = if (scroll && scrollTo >= 0) it.scrollTo.first + 1 to scrollTo else it.scrollTo)
        }
        saveJob?.cancel()
        saveJob = viewModelScope.launch { delay(AUTOSAVE_MS); save() }
    }

    /** Writes dirty pages now. Runs in the app scope so leaving the editor never drops ink. */
    fun save(thumbnail: Boolean = false) {
        val d = document ?: return
        val docModel = doc ?: return
        val changes = d.changeCount
        if (changes == savedChanges && !thumbnail) return
        val dirty = d.dirty.associateWith { d.snapshot(it) }
        val erased = d.erased.toSet()
        val count = d.pageCount
        val firstPage = d.snapshot(0)
        val geomNow = if (d.structureVersion != savedStructure) d.geom?.toList() else null
        savedStructure = d.structureVersion
        d.dirty.clear(); d.erased.clear()
        val wrote = changes != savedChanges
        savedChanges = changes
        c.appScope.launch {
            if (wrote) {
                c.pages.writePages(docId, dirty, erased, count)
                geomNow?.let { c.pdf.savePages(docId, it) }
                c.library.savedPages(docId, count)
            }
            if (thumbnail && (wrote || !InkThumbnails.exists(c, docId))) InkThumbnails.write(c, docModel, firstPage)
        }
    }

    private suspend fun openBackdrop(document: InkDocument, geom: List<vn.noteri.feature.pdf.PageGeom>) {
        val source = c.pdf.open(docId) ?: return
        val mem = (c.context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager).memoryClass
        backdrop = PdfBackdrop(source, document.geom ?: geom, viewModelScope, c.pdf.cacheDir(docId), PdfBackdrop.budgetBytes(mem))
    }

    override fun onCleared() { save(thumbnail = true); backdrop?.close() }

    companion object {
        const val AUTOSAVE_MS = 1000L
        const val RECENT = 6

        fun factory(c: AppContainer, docId: String, page: Int) =
            viewModelFactory { initializer { EditorViewModel(c, docId, page) } }
    }
}
