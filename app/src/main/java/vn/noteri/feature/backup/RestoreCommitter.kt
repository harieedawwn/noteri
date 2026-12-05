package vn.noteri.feature.backup

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.db.DocEntity
import java.io.File
import java.util.UUID

/**
 * Applies a [RestorePlan]. Files first (reversible renames), then one Room transaction. Any failure puts the files back
 * and leaves the database as it was, so a failed restore changes nothing.
 */
class RestoreCommitter(
    private val db: AppDatabase,
    private val filesRoot: File,
    private val cacheDir: File = File(filesRoot, "cache"),
    private val newId: () -> String = { UUID.randomUUID().toString() },
    /** Test hook: runs between the file swap and the database transaction. */
    private val afterFileSwap: () -> Unit = {},
) {
    private val docsDir get() = File(filesRoot, "docs")

    /** [targetFolderId]: where top-level restored items land in add mode (null = library root). */
    suspend fun commit(plan: RestorePlan, mode: RestoreMode, targetFolderId: String? = null): RestoreSummary =
        if (mode == RestoreMode.Replace) replace(plan) else add(remap(plan, targetFolderId))

    private suspend fun add(p: RestorePlan): RestoreSummary {
        val moved = ArrayList<File>()
        try {
            docsDir.mkdirs()
            for ((id, dir) in p.staged) {
                val to = File(docsDir, id)
                check(!to.exists()) { "doc dir exists" }
                check(dir.renameTo(to)) { "cannot move staged doc" }
                moved += to
            }
            afterFileSwap()
            db.withTransaction {
                p.folders.forEach { db.folders().upsert(it) }
                db.docs().upsertAll(p.docs)
                db.pages().upsertAll(p.pages)
            }
        } catch (e: Throwable) {
            moved.forEach { it.deleteRecursively() }
            throw wrap(e)
        }
        return RestoreSummary(p.docs.size, p.folders.size, p.unreadable, p.counts)
    }

    private suspend fun replace(p: RestorePlan): RestoreSummary {
        val old = File(filesRoot, "docs.old").also { it.deleteRecursively() }
        val staged = File(filesRoot, "docs.new").also { it.deleteRecursively(); it.mkdirs() }
        var swapped = false
        try {
            for ((id, dir) in p.staged) check(dir.renameTo(File(staged, id))) { "cannot move staged doc" }
            if (docsDir.exists()) check(docsDir.renameTo(old)) { "cannot move old docs" }
            swapped = true
            check(staged.renameTo(docsDir)) { "cannot move new docs" }
            afterFileSwap()
            db.withTransaction {
                wipe()
                p.folders.forEach { db.folders().upsert(it) }
                db.docs().upsertAll(p.docs)
                db.pages().upsertAll(p.pages)
                p.today?.let { t ->
                    t.todos.forEach { db.todos().upsert(it.entity()) }
                    db.todayCards().upsertAll(t.cards.map { it.entity() })
                    t.dayMarks.forEach { db.dayMarks().upsert(it.entity()) }
                    t.timetable.forEach { db.timetable().upsert(it.entity()) }
                }
            }
        } catch (e: Throwable) {
            if (swapped) { docsDir.deleteRecursively(); old.renameTo(docsDir) }
            staged.deleteRecursively()
            throw wrap(e)
        }
        old.deleteRecursively()
        clearDerived()
        return RestoreSummary(p.docs.size, p.folders.size, p.unreadable, p.counts)
    }

    /** Removes every row, trashed ones included, with the DAOs that exist (no delete-all query). */
    private suspend fun wipe() {
        val now = Long.MAX_VALUE - 1
        db.folders().live().forEach { db.folders().trash(listOf(it.id), now) }
        db.docs().observeAll().first().forEach { d -> db.docs().trash(d.id, now); db.pages().deleteForDoc(d.id) }
        db.docs().purgeable(Long.MAX_VALUE).forEach { db.pages().deleteForDoc(it) }
        db.docs().purge(Long.MAX_VALUE); db.folders().purge(Long.MAX_VALUE)
        db.todos().all().forEach { db.todos().delete(it.id) }
        db.todayCards().observeAll().first().forEach { db.todayCards().delete(it.id) }
        db.dayMarks().observeRange("0000-01-01", "9999-12-31").first().forEach { db.dayMarks().delete(it.date) }
        db.timetable().clear()
        db.pageText().clear()
    }

    /** Thumbnails and the PDF tile cache belong to the docs that were replaced; leaving them shows ghosts of deleted notebooks. */
    private fun clearDerived() {
        File(filesRoot, "thumbs").deleteRecursively()
        File(cacheDir, "pdf").deleteRecursively()
    }

    /** New ids only where they clash with existing data; top-level folders/docs go under [target]. */
    private suspend fun remap(p: RestorePlan, target: String?): RestorePlan {
        val folderIds = p.folders.map { it.id }.toSet()
        val fmap = HashMap<String, String>()
        for (f in p.folders) fmap[f.id] = if (db.folders().get(f.id) != null) newId() else f.id
        val dmap = HashMap<String, String>()
        for (d in p.docs) dmap[d.id] = if (db.docs().get(d.id) != null || File(docsDir, d.id).exists()) newId() else d.id
        val sort0 = db.docs().maxSort()
        val fsort0 = db.folders().maxSort()
        fun folderOf(id: String?) = if (id != null && id in folderIds) fmap.getValue(id) else target
        return RestorePlan(
            folders = p.folders.mapIndexed { i, f -> f.copy(id = fmap.getValue(f.id), parentId = folderOf(f.parentId), sort = fsort0 + 1 + i) },
            docs = p.docs.mapIndexed { i, d: DocEntity -> d.copy(id = dmap.getValue(d.id), folderId = folderOf(d.folderId), sort = sort0 + 1 + i, deletedAt = null) },
            pages = p.pages.map { it.copy(docId = dmap[it.docId] ?: it.docId) },
            staged = p.staged.mapKeys { dmap[it.key] ?: it.key },
            unreadable = p.unreadable, counts = p.counts,
        )
    }

    private fun wrap(e: Throwable): Throwable = if (e is BackupException || e is BackupCancelled) e else when {
        e is java.io.IOException && e.message?.contains("ENOSPC") == true -> BackupException(BackupError.NoSpace, e)
        else -> BackupException(BackupError.Failed, e)
    }
}

