package vn.noteri.core.data.library

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.db.PageEntity
import vn.noteri.core.data.db.toEntity
import vn.noteri.core.data.db.toModel
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper
import java.util.UUID

/** Library CRUD. Deletes are soft (`deletedAt`) so the undo snackbar can restore; [purgeOlderThan] removes for good. */
class LibraryRepository(
    private val db: AppDatabase,
    private val files: DocFiles,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    val folders: Flow<List<Folder>> = db.folders().observeAll().map { l -> l.map { it.toModel() } }
    val docs: Flow<List<Doc>> = db.docs().observeAll().map { l -> l.map { it.toModel() }.onEach(::remember) }

    private val kinds = java.util.concurrent.ConcurrentHashMap<String, DocKind>()
    private fun remember(d: Doc) { kinds[d.id] = d.kind }
    /** The kind of a doc seen in this process, without a database read (which screen a tap opens); null = ask [getDoc]. */
    fun kindNow(id: String): DocKind? = kinds[id]

    suspend fun getDoc(id: String): Doc? = db.docs().get(id)?.toModel()?.also(::remember)

    suspend fun createDoc(kind: DocKind, title: String, paper: Paper, folderId: String? = null): Doc = io {
        val now = clock()
        val doc = Doc(newId(), folderId, kind, title, paper, pageCount = 1, lastPage = 0,
            sort = db.docs().maxSort() + 1, createdAt = now, updatedAt = now, openedAt = now)
        db.withTransaction {
            db.docs().upsert(doc.toEntity())
            db.pages().upsertAll(listOf(PageEntity(doc.id, 0, PAGE_W, PAGE_W / paper.aspect, "paper")))
        }
        files.writeMeta(doc)
        remember(doc)
        doc
    }

    suspend fun createFolder(name: String, parentId: String?, colorIndex: Int, icon: Int = 0): Folder = io {
        val now = clock()
        val f = Folder(newId(), parentId, name, colorIndex, db.folders().maxSort() + 1, now, now, icon = icon)
        db.folders().upsert(f.toEntity())
        f
    }

    suspend fun renameDoc(id: String, title: String) = updateDoc(id) { it.copy(title = title) }
    suspend fun setKind(id: String, kind: DocKind) = updateDoc(id) { it.copy(kind = kind) }
    suspend fun setPaper(id: String, paper: Paper) = updateDoc(id) { it.copy(paper = paper) }
    /** Moving is not editing: `updatedAt` stays, so the doc keeps its place under "Gần đây" and its cover. */
    suspend fun moveDoc(id: String, folderId: String?) = updateDoc(id, touch = false) { it.copy(folderId = folderId) }
    /** Editor saved: new page count and `updatedAt` (the library re-renders the thumbnail). */
    suspend fun savedPages(id: String, pageCount: Int) = updateDoc(id) { it.copy(pageCount = pageCount) }
    suspend fun markOpened(id: String, page: Int) =
        updateDoc(id, touch = false) { it.copy(openedAt = clock(), lastPage = page) }

    suspend fun renameFolder(id: String, name: String) = io {
        db.folders().get(id)?.let { db.folders().upsert(it.copy(name = name, updatedAt = clock())) }
    }

    suspend fun recolorFolder(id: String, colorIndex: Int) = io {
        db.folders().get(id)?.let { db.folders().upsert(it.copy(colorIndex = colorIndex, updatedAt = clock())) }
    }

    suspend fun setFolderIcon(id: String, icon: Int) = io {
        db.folders().get(id)?.let { db.folders().upsert(it.copy(icon = icon, updatedAt = clock())) }
    }

    /** Moves [id] under [parentId] (null = top level). Refuses cycles. */
    suspend fun moveFolder(id: String, parentId: String?): Boolean = io {
        val all = db.folders().live().map { it.toModel() }
        if (parentId != null && parentId in descendantIds(all, id)) return@io false
        db.folders().get(id)?.let { db.folders().upsert(it.copy(parentId = parentId, updatedAt = clock())) }
        true
    }

    suspend fun duplicate(id: String): Doc? = io {
        val src = db.docs().get(id)?.toModel() ?: return@io null
        val now = clock()
        val copy = src.copy(id = newId(), title = src.title + COPY_SUFFIX, sort = db.docs().maxSort() + 1,
            createdAt = now, updatedAt = now, openedAt = now, deletedAt = null)
        db.withTransaction {
            db.docs().upsert(copy.toEntity())
            db.pages().upsertAll(db.pages().forDoc(id).map { it.copy(docId = copy.id) })
        }
        files.copyDoc(id, copy.id)
        files.writeMeta(copy)
        remember(copy)
        copy
    }

    /** Returns the deletion stamp to pass to [restore] (undo). */
    suspend fun trashDoc(id: String): Long = io { clock().also { db.docs().trash(id, it) } }

    suspend fun trashFolder(id: String): Long = io {
        val at = clock()
        val ids = descendantIds(db.folders().live().map { it.toModel() }, id)
        db.withTransaction { db.folders().trash(ids, at); db.docs().trashInFolders(ids, at) }
        at
    }

    suspend fun restore(at: Long) = io { db.withTransaction { db.folders().restore(at); db.docs().restore(at) } }

    /** Removes items trashed before [before] together with their files. */
    suspend fun purgeOlderThan(before: Long) = io {
        db.docs().purgeable(before).forEach { files.deleteDoc(it); db.pages().deleteForDoc(it) }
        db.docs().purge(before)
        db.folders().purge(before)
    }

    /**
     * Manual order ("Tự sắp xếp"): the docs in [ids] take the given order inside the places they already hold among all
     * docs. So reordering one folder or one filter never pushes its docs in front of everything else.
     */
    suspend fun reorderDocs(ids: List<String>) = io {
        val all = db.docs().live().sortedBy { it.sort }
        val byId = all.associateBy { it.id }
        val wanted = ids.mapNotNull { byId[it] }
        val moving = wanted.mapTo(HashSet()) { it.id }
        val next = wanted.iterator()
        val rows = all.mapIndexedNotNull { i, row ->
            val here = if (row.id in moving) next.next() else row
            if (here.sort == i.toLong()) null else here.copy(sort = i.toLong())
        }
        db.docs().upsertAll(rows)
    }

    /** Same rule as [reorderDocs] for folders: [ids] (one level) trade the places they already hold. */
    suspend fun reorderFolders(ids: List<String>) = io {
        val all = db.folders().live().sortedBy { it.sort }
        val byId = all.associateBy { it.id }
        val wanted = ids.mapNotNull { byId[it] }
        val moving = wanted.mapTo(HashSet()) { it.id }
        val next = wanted.iterator()
        db.withTransaction {
            all.forEachIndexed { i, row ->
                val here = if (row.id in moving) next.next() else row
                if (here.sort != i.toLong()) db.folders().upsert(here.copy(sort = i.toLong()))
            }
        }
    }

    private suspend fun updateDoc(id: String, touch: Boolean = true, f: (Doc) -> Doc) = io {
        val cur = db.docs().get(id)?.toModel() ?: return@io
        val next = f(cur).let { if (touch) it.copy(updatedAt = clock()) else it }
        db.docs().upsert(next.toEntity())
        files.writeMeta(next)
    }

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    private companion object {
        const val PAGE_W = 595f
        const val COPY_SUFFIX = " (bản sao)"
    }
}
