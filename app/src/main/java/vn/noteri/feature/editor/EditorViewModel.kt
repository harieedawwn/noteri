package vn.noteri.feature.editor

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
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
import kotlinx.coroutines.sync.withLock
import vn.noteri.AppContainer
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.model.Doc
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.doc.PageFlow
import vn.noteri.feature.editor.objects.Crop
import vn.noteri.feature.editor.objects.ImageStore
import vn.noteri.feature.editor.objects.ObjectCodec
import vn.noteri.feature.editor.select.Change
import vn.noteri.feature.editor.select.EditItems
import vn.noteri.feature.editor.select.ImagePrompt
import vn.noteri.feature.editor.select.ObjectEditing
import vn.noteri.feature.editor.select.SelectionInfo
import vn.noteri.feature.editor.select.SelectionModel
import vn.noteri.feature.editor.select.TextEdit
import vn.noteri.feature.editor.tools.HoldToShape
import vn.noteri.feature.editor.tools.MindTool
import vn.noteri.feature.editor.tools.StickyTool
import vn.noteri.feature.editor.input.GestureAction
import vn.noteri.feature.editor.objects.EdgeSpec
import vn.noteri.core.data.settings.DockLayout
import vn.noteri.core.data.settings.DockPos
import vn.noteri.feature.editor.tools.ShapeRecognition
import vn.noteri.feature.editor.tools.ToolKind
import vn.noteri.feature.editor.tools.ToolRegistry
import vn.noteri.feature.editor.tools.ToolSpec
import vn.noteri.feature.editor.undo.AddPage
import vn.noteri.feature.editor.undo.AddStrokes
import vn.noteri.feature.editor.undo.DeletePage
import vn.noteri.feature.editor.undo.EraseStrokes
import vn.noteri.feature.editor.undo.UndoStack
import vn.noteri.feature.library.thumbs.InkThumbnails
import vn.noteri.core.model.DocKind
import vn.noteri.feature.pdf.Backdrop
import vn.noteri.feature.pdf.ImageBackdrop
import vn.noteri.feature.pdf.PageGeom
import vn.noteri.feature.pdf.PdfBackdrop
import vn.noteri.feature.editor.objects.PagePaper

@Immutable
data class EditorUi(
    val loading: Boolean = true,
    val title: String = "",
    val paper: Paper = Paper(),
    val pageCount: Int = 1,
    val page: Int = 0,
    val toolId: String = ToolRegistry.all.first().id,
    /** The last pen or highlighter, so "Đổi bút ↔ tẩy" can go back. */
    val lastInk: String = "pen",
    /** Cursor tool tapped again: the dock shows only the cursor button (legacy `compact`). */
    /** "Ẩn thanh công cụ" gesture: dock and top bar hidden. */
    val chromeHidden: Boolean = false,
    /** Counts "Mở bảng màu" gestures; the screen opens the colour sheet when it grows. */
    val colorsTick: Int = 0,
    /** Look of new mind-map lines (width comes from the tool's size). */
    val mindEdge: EdgeSpec = EdgeSpec(),
    val ink: InkSettings = InkSettings(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    /** PDF document: "new page" inserts a blank page after the current one. */
    val pdf: Boolean = false,
    /** "Khóa trang vào giữa" (per editor session) and the counter that triggers "Vừa khung". */
    val lockCenter: Boolean = false,
    /** Counts failed saves (disk full); the screen shows "Không lưu được" each time it grows. */
    val saveError: Int = 0,
    val fitTick: Int = 0,
    /** Bumps whenever the document changed outside a live stroke; the surface refreshes on it. */
    val tick: Int = 0,
    /** (sequence, page): the surface scrolls to page when the sequence changes. */
    val scrollTo: Pair<Int, Int> = 0 to -1,
    /** Set when undo/redo changed a page that is not the visible one (chip "Đã hoàn tác ở trang N"). */
    val historyNote: HistoryNote? = null,
    /** Dock order and favourites changed in this session; they win over [ink], which follows a moment later. */
    val dockLocal: DockLayout? = null,
    /** The favourite pen in use, see [dockKey]. */
    val penKey: String? = null,
    /** Colour/size chosen this session, keyed by tool id. */
    val toolBrushes: Map<String, BrushPref> = emptyMap(),
    val shapeIndex: Int = 0,
    val snap: Int = 1,
    val bold: Boolean = false,
    val noteKind: Boolean = false,
    val selection: SelectionInfo? = null,
    val textEdit: TextEdit? = null,
    val imagePrompt: ImagePrompt? = null,
    val cropOpen: Boolean = false,
) {
    val tool: ToolSpec get() = ToolRegistry.byId(toolId)

    /** Colour/size for a tool: saved choice or the tool's defaults. */
    fun brushFor(t: ToolSpec): BrushPref {
        if (t.ink == null && t.colors.isNotEmpty()) {
            val b = toolBrushes[t.id]
            return BrushPref(b?.argb ?: t.colors.first(), b?.size ?: t.sizes[t.defaultSize])
        }
        toolBrushes[t.id]?.let { return it }
        val saved = t.ink?.let { ink.brushes[it] }
        val size = saved?.size?.takeIf { it > 0f } ?: t.sizes[t.defaultSize]
        return BrushPref(saved?.argb ?: t.colors.firstOrNull() ?: 0, size)
    }

    val dockLayout: DockLayout get() = (dockLocal ?: ink.dock ?: ToolRegistry.defaultDock(::brushFor)).normalized(ToolRegistry.dockIds)

    /** The dock tile in use: the picked favourite, or the one that writes like the current pen, or the first of its kind. */
    fun dockKey(layout: DockLayout): String {
        val ink = tool.ink ?: return toolId
        val same = layout.order.mapNotNull { layout.pen(it) }.filter { it.tool == ink }
        val b = brushFor(tool)
        return (same.firstOrNull { it.key == penKey } ?: same.firstOrNull { it.argb == b.argb && it.size == b.size } ?: same.firstOrNull())?.key ?: toolId
    }
}

/** Owns the open document, its undo history and autosave. The surface talks to it through [SurfaceCallbacks]. */
class EditorViewModel(private val c: AppContainer, private val docId: String, startPage: Int) : ViewModel(), SurfaceCallbacks {
    private val resuming = startPage < 0
    private val _ui = MutableStateFlow(EditorUi(page = startPage.coerceAtLeast(0)))
    /** "Resume exactly": the last zoom and scroll, only when the doc was opened without a target page. */
    val resumeView: vn.noteri.feature.editor.canvas.ViewState? = if (resuming) c.viewMemory.get(docId) else null
    val ui: StateFlow<EditorUi> = _ui

    var document: InkDocument? = null; private set
    /** PDF documents: the page renderer under the ink. Set before [EditorUi.loading] turns false. */
    var backdrop: Backdrop? = null; private set
    private var savedStructure = 0
    val selection = SelectionModel()
    val tapes = vn.noteri.feature.editor.objects.TapeState()
    var images: ImageStore? = null; private set
    private var editing: ObjectEditing? = null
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
            val geom = when (d.kind) {
                DocKind.PDF -> c.pdf.loadPages(docId)
                DocKind.IMAGE -> c.imageDocs.loadPages(docId)
                else -> null
            }?.takeIf { it.isNotEmpty() }
            val count = (geom?.size ?: d.pageCount).coerceAtLeast(1)
            val pages = c.pages.readAll(docId, count)
            val objects = c.pages.readObjectBytes(docId, count).mapIndexed { n, bytes ->
                val r = bytes?.let { ObjectCodec.decode(it) }
                if (r != null && r.dropped > 0) c.pages.keepObjectBackup(docId, n)
                r?.objects.orEmpty()
            }
            val document = InkDocument(pages, geom, objects)
            this@EditorViewModel.document = document
            if (geom != null) openBackdrop(document, geom, d.kind)
            undoStack = UndoStack(document)
            images = ImageStore(c.docFiles, docId, viewModelScope) { _ui.update { it.copy(tick = it.tick + 1) } }
            editing = ObjectEditing({ this@EditorViewModel.document }, ::push, selection,
                mindEdge = { _ui.value.mindEdge.copy(width = _ui.value.brushFor(MindTool).size) })
            HoldToShape.recognizer = ShapeRecognition
            val note = d.kind == vn.noteri.core.model.DocKind.NOTE
            val typing = note && c.settings.current().noteTypingFirst
            _ui.update { it.copy(loading = false, title = d.title, paper = d.paper, pageCount = document.pageCount, pdf = geom != null,
                page = (if (resuming) d.lastPage else it.page).coerceIn(0, document.pageCount - 1), noteKind = note,
                toolId = if (typing) "text" else it.toolId) }
            c.library.markOpened(docId, _ui.value.page)
        }
        var snapSeeded = false
        viewModelScope.launch { c.inkPrefs.flow.collect { s ->
            _ui.update { it.copy(ink = s, snap = if (snapSeeded) it.snap else s.snap) }
            snapSeeded = true
        } }
    }

    /** Every tool, the cursor included, only selects itself. */
    fun selectTool(id: String) = _ui.update {
        it.copy(toolId = id, lastInk = if (ToolRegistry.byId(id).kind == ToolKind.INK) id else it.lastInk)
    }

    val dock = DockController(_ui, c.inkPrefs, viewModelScope)

    fun setDockPos(landscape: Boolean, pos: DockPos) { viewModelScope.launch { c.inkPrefs.setDockPos(landscape, pos) } }
    fun setMindEdge(e: EdgeSpec) = _ui.update { it.copy(mindEdge = e) }

    /** Runs a resolved multi-finger tap, silently. True when it changed something (the surface then buzzes lightly). */
    override fun gesture(action: GestureAction): Boolean {
        when (action) {
            GestureAction.UNDO -> return stepHistory(true)
            GestureAction.REDO -> return stepHistory(false)
            GestureAction.TOGGLE_DOCK -> _ui.update { it.copy(chromeHidden = !it.chromeHidden) }
            GestureAction.SWAP_ERASER -> _ui.update {
                val eraser = ToolRegistry.byId(it.toolId).kind == ToolKind.ERASER
                it.copy(toolId = if (eraser) it.lastInk else "eraser")
            }
            GestureAction.FIT -> fitPage()
            GestureAction.LOCK_PAGE -> setLockCenter(!_ui.value.lockCenter)
            GestureAction.COLORS -> _ui.update { it.copy(colorsTick = it.colorsTick + 1) }
            GestureAction.CURSOR -> _ui.update { it.copy(toolId = CURSOR_ID) }
            GestureAction.NONE -> return false
        }
        return true
    }

    /** Back (system or top-edge tap) while the chrome is hidden brings it back; true when it did. */
    fun showChrome(): Boolean {
        if (!_ui.value.chromeHidden) return false
        _ui.update { it.copy(chromeHidden = false) }
        return true
    }

    fun setBrush(t: ToolSpec, pref: BrushPref) {
        if (t.ink == null && t.colors.isNotEmpty()) {
            _ui.update { it.copy(toolBrushes = it.toolBrushes + (t.id to pref)) }; return
        }
        if (t.ink == null) { viewModelScope.launch { c.inkPrefs.setEraserSize(pref.size) }; return }
        dock.setBrush(t, pref)
    }

    fun toggleSavedColor(argb: Int) { viewModelScope.launch { c.inkPrefs.toggleSavedColor(argb) } }

    fun addPage() {
        val d = document ?: return
        // PDF: a blank page right after the one being read; notebooks append at the end (after a page kept ready, when that is the one in view).
        val next = _ui.value.page + 1
        val at = (if (d.geom != null) next else maxOf(d.keptCount, next)).coerceAtMost(d.pageCount)
        push(AddPage(at))
        _ui.update { it.copy(scrollTo = it.scrollTo.first + 1 to at) }
    }

    /** "Thêm trang giấy khác": a page on [paper] right after the one being read, in any document. */
    fun addPaperPage(paper: Paper) {
        val d = document ?: return
        val at = (_ui.value.page + 1).coerceAtMost(d.pageCount)
        push(AddPage(at, PageGeom(PAGE_PT, PAGE_PT / paper.aspect, -1), listOf(PagePaper.of(d.newId(), paper))))
        _ui.update { it.copy(scrollTo = it.scrollTo.first + 1 to at) }
    }

    fun deletePage(page: Int) {
        val d = document ?: return
        if (page !in 0 until d.pageCount) return
        // The blank page kept ready at the end is not there to delete: go back to the note.
        if (page >= d.keptCount) return goTo(d.keptCount - 1)
        if (d.keptCount <= 1) {
            // Last page: clear it (ink and objects, one undo step) instead of leaving a notebook without pages.
            val ink = d.strokes(page).map { Change(it, null) }
            val objs = d.objects(page).filter { it !is PagePaper }.map { Change(it, null) }
            if (ink.isNotEmpty() || objs.isNotEmpty()) { selection.clear(); updateSelection(); push(EditItems(page, ink, objs)) }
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

    // Undo/redo never move, zoom or scroll the view; if the change is on another page a chip offers to go there.
    override fun undo() { stepHistory(true) }
    override fun redo() { stepHistory(false) }

    private fun stepHistory(undo: Boolean): Boolean {
        val page = (if (undo) undoStack?.undo() else undoStack?.redo()) ?: return false
        selection.prune(document ?: return false)
        changed(scroll = false)
        updateSelection()
        _ui.update { it.copy(historyNote = if (page != it.page) HistoryNote(page, undo) else null) }
        return true
    }
    fun clearHistoryNote() = _ui.update { it.copy(historyNote = null) }
    override fun visiblePage(page: Int) = _ui.update { it.copy(page = page) }
    override fun reachedEnd() { readyNext(atEnd = true) }

    /** "Nối trang" ([PageFlow]): one blank page below the last when that one fills up. The surface lays it out by itself. */
    private fun readyNext(atEnd: Boolean) {
        val d = document ?: return
        val paper = _ui.value.paper
        if (doc?.kind != DocKind.NOTEBOOK || d.geom != null || !PageFlow.flows(paper)) return
        val last = d.pageCount - 1
        if (PageFlow.needsNext(d.contentBottom(last), PageLayout.PAGE_W / paper.aspect, atEnd)) d.appendNext()
    }
    override fun stylusSeen() { viewModelScope.launch { c.inkPrefs.markStylusSeen() } }

    private fun push(cmd: vn.noteri.feature.editor.undo.Command) {
        undoStack?.push(cmd) ?: return
        changed(scroll = false, scrollTo = cmd.page)
        updateSelection()
    }

    // ---- objects and selection (P07) ----
    override fun edit(cmd: vn.noteri.feature.editor.undo.Command) = push(cmd)
    override fun selectionChanged() = updateSelection()

    private fun updateSelection() { _ui.update { it.copy(selection = SelectionInfo.of(selection, document)) } }

    override fun requestText(page: Int, objectId: Long, x: Float, y: Float) {
        val e = editing ?: return
        val u = _ui.value; val t = ToolRegistry.byId("text"); val b = u.brushFor(t)
        val size = if (u.noteKind) b.size * NOTE_TEXT_SCALE else b.size
        _ui.update { it.copy(textEdit = e.textEditFor(page, objectId, x, y, b.argb, size, u.bold)) }
    }

    override fun requestMind(page: Int, parentId: Long, x: Float, y: Float) {
        val e = editing ?: return
        val b = _ui.value.brushFor(MindTool)
        _ui.update { it.copy(textEdit = e.mindEditFor(page, parentId, x, y, b.argb)) }
    }

    override fun requestSticky(page: Int, x: Float, y: Float) {
        val e = editing ?: return
        val b = _ui.value.brushFor(StickyTool)
        _ui.update { it.copy(textEdit = e.stickyEditFor(page, x, y, b.argb, b.size)) }
    }

    private val pendingMarks = ArrayList<Long>()
    private val _marks = MutableStateFlow(0)
    val marks: StateFlow<Int> = _marks

    /** Remembers a time mark during a recording; [flushMarks] places them once the clip exists. */
    fun addMark(posMs: Long) { pendingMarks += posMs; _marks.value = pendingMarks.size }

    /** Puts one [vn.noteri.feature.editor.objects.AudioMark] per remembered time on the visible page (stacked top-left, movable). */
    fun flushMarks(audioId: String) {
        val d = document ?: return
        val page = _ui.value.page
        pendingMarks.forEachIndexed { i, ms ->
            push(vn.noteri.feature.editor.select.SelectionActions.add(page, vn.noteri.feature.editor.objects.AudioMark.create(d.newId(), 60f, 40f + i * 34f, audioId, ms)))
        }
        pendingMarks.clear(); _marks.value = 0
    }

    /** Bookmarks, contents and links between notes. */
    val pageMarks = PageMarks({ document }, ::push)
    private val _openDoc = kotlinx.coroutines.channels.Channel<String?>(kotlinx.coroutines.channels.Channel.CONFLATED)
    /** Notes to open because their label was tapped; null = that note is gone. */
    val openDoc: kotlinx.coroutines.flow.Flow<String?> = _openDoc.receiveAsFlow()
    override fun openLink(docId: String) {
        save()
        viewModelScope.launch { _openDoc.send(docId.takeIf { c.library.getDoc(it)?.deletedAt == null && c.library.getDoc(it) != null }) }
    }
    suspend fun linkable() = c.library.docs.first().filter { it.id != docId && it.deletedAt == null }.sortedByDescending { it.updatedAt }
    suspend fun backlinks() = c.links.backlinks(docId, linkable())

    /** The label lands selected under the cursor tool, so the next drag puts it where it belongs. */
    fun insertLink(page: Int, x: Float, y: Float, doc: vn.noteri.core.model.Doc, title: String) {
        val id = pageMarks.addLink(page, x, y, doc.id, title) ?: return
        selectTool(vn.noteri.feature.editor.tools.CursorTool.id)
        selection.set(page, emptySet(), setOf(id))
        updateSelection()
        _ui.update { it.copy(tick = it.tick + 1) }
    }

    private var markPlayer: vn.noteri.feature.audio.AudioPlayer? = null
    private var markAudio: String? = null

    override fun playAudioMark(audioId: String, posMs: Long) {
        val dir = c.docFiles.dir(audioId)
        val info = vn.noteri.feature.audio.AudioFiles.readInfo(dir) ?: return
        val p = markPlayer ?: vn.noteri.feature.audio.AudioPlayer(viewModelScope).also { markPlayer = it }
        if (markAudio != audioId) { if (!p.load(vn.noteri.feature.audio.AudioFiles.clip(dir, info), info.durMs)) return; markAudio = audioId }
        p.playFrom(posMs)
    }

    override fun requestImage(page: Int, x: Float, y: Float) = _ui.update { it.copy(imagePrompt = ImagePrompt(page, x, y)) }

    fun confirmText(e: TextEdit, text: String, argb: Int, size: Float, bold: Boolean) {
        editing?.confirmText(e, text, argb, size, bold)
        _ui.update { it.copy(textEdit = null, bold = bold) }
    }

    fun dismissText() = _ui.update { it.copy(textEdit = null) }
    fun dismissImage() = _ui.update { it.copy(imagePrompt = null) }

    /** Imports the picked/captured picture and places it where the image tool was tapped. */
    fun importImage(resolver: android.content.ContentResolver, uri: android.net.Uri) {
        val prompt = _ui.value.imagePrompt ?: return
        val store = images ?: return
        _ui.update { it.copy(imagePrompt = null) }
        viewModelScope.launch {
            val r = store.import(resolver, uri) ?: return@launch
            editing?.placeImage(prompt, r.first, r.second[0], r.second[1])
            _ui.update { it.copy(toolId = CURSOR_ID) }
            updateSelection()
        }
    }

    /** A fresh file the camera app writes to (shared through the FileProvider). */
    fun cameraUri(): android.net.Uri {
        val dir = java.io.File(c.context.cacheDir, "editor").apply { mkdirs() }
        val f = java.io.File(dir, "camera-${System.currentTimeMillis()}.jpg")
        return androidx.core.content.FileProvider.getUriForFile(c.context, "${c.context.packageName}.files", f)
    }

    fun setEraserWhole(v: Boolean) { viewModelScope.launch { c.inkPrefs.setEraserWhole(v) } }
    fun selectionDelete() { editing?.delete(); updateSelection() }
    fun selectionDuplicate() { editing?.duplicate(); updateSelection() }
    fun selectionRecolor(argb: Int) = editing?.recolor(argb)
    fun selectionLock() { editing?.toggleLock(); updateSelection() }
    fun setLockCenter(on: Boolean) = _ui.update { it.copy(lockCenter = on) }
    fun fitPage() = _ui.update { it.copy(fitTick = it.fitTick + 1) }
    fun rename(title: String) {
        val clean = title.trim().ifEmpty { return }
        _ui.update { it.copy(title = clean) }
        viewModelScope.launch { c.library.renameDoc(docId, clean) }
    }
    fun selectionFlip() { editing?.flip(true) }
    fun selectionAlpha(a: Float) { editing?.setAlpha(a); updateSelection() }
    fun selectionOrder(front: Boolean) { editing?.order(front); updateSelection() }
    fun selectionTextStep(bigger: Boolean) { editing?.textStep(bigger); updateSelection() }
    fun selectionGroup(name: String, argb: Int) { editing?.group(name, argb); updateSelection() }
    fun selectionUngroup() { editing?.ungroup(); updateSelection() }
    fun selectionGroupStyle(name: String, argb: Int) { editing?.groupStyle(name, argb); updateSelection() }
    fun selectionLine(style: vn.noteri.feature.editor.objects.ArrowStyle?, head: vn.noteri.feature.editor.objects.HeadStyle?, width: Float?, argb: Int?) {
        editing?.lineStyle(style, head, width, argb); updateSelection()
    }
    fun selectionTidyInk(straighten: Boolean) { editing?.tidyInk(straighten); updateSelection() }
    fun selectionAutoLayout() { editing?.autoLayout() }
    fun selectionCrop(c: Crop) { editing?.crop(c) }
    fun openCrop(open: Boolean) = _ui.update { it.copy(cropOpen = open) }
    fun selectionEditText() {
        val o = editing?.single() ?: return
        val page = selection.page
        val b = o.let { if (it is vn.noteri.feature.editor.objects.TextBox) it.frame.x to it.frame.y else 0f to 0f }
        requestText(page, o.id, b.first, b.second)
    }
    fun selectionSingle() = editing?.single()
    fun setShape(i: Int) = _ui.update { it.copy(shapeIndex = i) }
    fun setSnap(i: Int) { _ui.update { it.copy(snap = i) }; viewModelScope.launch { c.inkPrefs.setSnap(i) } }
    fun clearSelection() { selection.clear(); updateSelection() }

    /** [live] = the surface already shows the change (no refresh tick needed). */
    private fun changed(scroll: Boolean = true, live: Boolean = false, scrollTo: Int = -1) {
        val d = document ?: return
        val u = undoStack ?: return
        readyNext(atEnd = false)
        _ui.update {
            it.copy(canUndo = u.canUndo, canRedo = u.canRedo, pageCount = d.keptCount,
                page = it.page.coerceIn(0, (d.pageCount - 1).coerceAtLeast(0)),
                tick = if (live) it.tick else it.tick + 1,
                scrollTo = if (scroll && scrollTo >= 0) it.scrollTo.first + 1 to scrollTo else it.scrollTo)
        }
        saveJob?.cancel()
        // "Chế độ mượt": autosave writes the pages only; library row, widgets and thumbnail wait until the editor closes.
        saveJob = viewModelScope.launch { delay(AUTOSAVE_MS); save(quiet = _ui.value.ink.smooth) }
    }

    /** Set when ink was written with [save] `quiet = true`: the library row and thumbnail still need updating. */
    private var libraryStale = false
    /** Set when ink was written without redrawing the thumbnail (pause saves it, stop draws it). */
    private var thumbStale = false

    /**
     * Writes dirty pages now. Runs in the app scope so leaving the editor never drops ink. [quiet] writes the ink
     * files only and leaves the library row (updatedAt, page count) and thumbnail for a later save: used while the
     * close transition runs, so the library grid does not re-sort or swap thumbnails under the moving page.
     */
    fun save(thumbnail: Boolean = false, quiet: Boolean = false) {
        val d = document ?: return
        val docModel = doc ?: return
        val changes = d.changeCount
        if (changes == savedChanges && !thumbnail && !libraryStale) return
        if (changes == savedChanges && thumbnail && !thumbStale && !libraryStale && d.structureVersion == savedStructure && InkThumbnails.exists(c, docId)) return
        // The blank pages kept ready at the end are not saved; a file one of them left behind (ink undone) goes with the page count.
        val count = d.keptCount
        val writes = d.dirty.filter { it < count }
        val dirty = writes.associateWith { d.snapshot(it) }
        val objectBytes = writes.associateWith { n -> d.objects(n).takeIf { it.isNotEmpty() }?.let { ObjectCodec.encode(it) } }
        val erased = d.erased.toSet()
        val firstPage = d.snapshot(0)
        val firstObjects = d.objects(0).toList()
        val links = if (dirty.isNotEmpty()) pageMarks.links() else null
        val geomNow = if (d.structureVersion != savedStructure) d.geom?.toList() else null
        savedStructure = d.structureVersion
        d.dirty.clear(); d.erased.clear()
        val wrote = changes != savedChanges
        val notify = !quiet && (wrote || libraryStale)
        libraryStale = quiet && (wrote || libraryStale)
        savedChanges = changes
        val drawThumb = thumbnail && !quiet && (notify || thumbStale || wrote)
        thumbStale = !drawThumb && (thumbStale || wrote)
        // appScope runs on Main.immediate: coroutines start in call order, and the queue keeps that order on disk.
        c.appScope.launch { saveQueue.run {
            var drawn = false
            if (wrote || notify) {
                try {
                    if (wrote) c.pages.writePages(docId, dirty, erased, count, objectBytes)
                    links?.let { c.links.write(docId, it) }
                    geomNow?.let { c.pdf.savePages(docId, it) }
                    // Cover first, then the row: the library then finds a ready cover instead of rendering page 0 again.
                    if (notify && drawThumb) { InkThumbnails.publish(c, docId, InkThumbnails.write(c, docModel, firstPage, firstObjects)); drawn = true }
                    if (notify) c.library.savedPages(docId, count)
                } catch (e: java.io.IOException) {
                    // Disk full or unwritable: keep the pages dirty so the next autosave retries, and tell the user.
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        d.dirty += dirty.keys; d.erased += erased; savedChanges = -1
                        _ui.update { it.copy(saveError = it.saveError + 1) }
                    }
                }
            }
            if (!drawn && (drawThumb || (thumbnail && !quiet && !InkThumbnails.exists(c, docId)))) InkThumbnails.write(c, docModel, firstPage, firstObjects)
        } }
    }

    private val saveQueue = SaveQueue()

    private var exportPdf: vn.noteri.feature.pdf.PdfSource? = null
    private var stripPdf: vn.noteri.feature.pdf.PdfSource? = null
    private val stripLock = kotlinx.coroutines.sync.Mutex()

    /** The PDF page or photo under page [page] as a [widthPx]-wide bitmap for the page strip; null = plain paper. */
    suspend fun stripBackground(page: Int, widthPx: Int): android.graphics.Bitmap? {
        val g = document?.geom?.getOrNull(page) ?: return null
        if (g.blank) return null
        g.image?.let { id -> return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { c.imageDocs.render(docId, id, widthPx) } }
        if (g.widthPt <= 0f || g.heightPt <= 0f) return null
        val src = stripLock.withLock { stripPdf ?: c.pdf.open(docId)?.also { stripPdf = it } } ?: return null
        val h = (widthPx * g.heightPt / g.widthPt).toInt().coerceAtLeast(1)
        val bmp = android.graphics.Bitmap.createBitmap(widthPx, h, android.graphics.Bitmap.Config.ARGB_8888)
        src.render(g.src, bmp, widthPx / g.widthPt, 0, 0)
        return bmp
    }

    /** Snapshot-free view of the open document for the export sheet (reads the live in-memory state). */
    fun exportSource(): vn.noteri.feature.export.ExportSource? {
        val d = document ?: return null
        val geom = d.geom
        return vn.noteri.feature.export.ExportSource(
            paper = _ui.value.paper, pageCount = d.keptCount, geom = geom?.toList(),
            strokes = { d.renderStrokes(it) }, objects = { d.renderObjects(it) },
            ctx = images?.worker ?: vn.noteri.feature.editor.objects.ObjectContext.None,
            pdfPage = pdf@{ srcPage, widthPx ->
                val g = geom?.firstOrNull { it.src == srcPage } ?: return@pdf null
                g.image?.let { return@pdf c.imageDocs.render(docId, it, widthPx) }
                val src = exportPdf ?: kotlinx.coroutines.runBlocking { c.pdf.open(docId) }?.also { exportPdf = it } ?: return@pdf null
                val h = (widthPx * g.heightPt / g.widthPt).toInt().coerceAtLeast(1)
                val bmp = android.graphics.Bitmap.createBitmap(widthPx, h, android.graphics.Bitmap.Config.ARGB_8888)
                kotlinx.coroutines.runBlocking { src.render(srcPage, bmp, widthPx / g.widthPt, 0, 0) }
                bmp
            },
        )
    }

    private suspend fun openBackdrop(document: InkDocument, geom: List<vn.noteri.feature.pdf.PageGeom>, kind: DocKind) {
        if (kind == DocKind.IMAGE) {
            backdrop = ImageBackdrop(document.geom ?: geom, viewModelScope, { id -> c.imageDocs.decode(docId, id) })
            return
        }
        val source = c.pdf.open(docId) ?: return
        val mem = (c.context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager).memoryClass
        backdrop = PdfBackdrop(source, document.geom ?: geom, viewModelScope, c.pdf.cacheDir(docId), PdfBackdrop.budgetBytes(mem))
    }

    override fun onCleared() {
        save(thumbnail = true)
        markPlayer?.release()
        // PDF sources close off the main thread: a stuck sandbox service must not freeze the exit.
        val bd = backdrop; val ex = exportPdf; val st = stripPdf
        if (bd != null || ex != null || st != null) c.appScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { bd?.close() }; runCatching { ex?.close() }; runCatching { st?.close() }
        }
    }

    companion object {
        const val AUTOSAVE_MS = 1000L
        const val RECENT = 6
        const val CURSOR_ID = "cursor"
        /** Width of a page in points (the height of an inserted one follows its paper). */
        private const val PAGE_PT = 595f
        /** Giấy note types 1.5× larger (old behaviour). */
        const val NOTE_TEXT_SCALE = 1.5f

        fun factory(c: AppContainer, docId: String, page: Int) =
            viewModelFactory { initializer { EditorViewModel(c, docId, page) } }
    }
}

/** [page] is 0-based; [undo] false = redo. */
data class HistoryNote(val page: Int, val undo: Boolean)
