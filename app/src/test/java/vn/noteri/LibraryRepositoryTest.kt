package vn.noteri

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.data.library.LibraryRepository
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class LibraryRepositoryTest {
    private lateinit var ctx: Context
    private lateinit var root: File
    private var db: AppDatabase? = null
    private var now = 1_000L

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        root = File(ctx.cacheDir, "lib-test").apply { deleteRecursively(); mkdirs() }
        ctx.deleteDatabase("test.db")
    }
    @After fun tearDown() { db?.close(); root.deleteRecursively() }

    /** "App start": a fresh database + repository over the same files, like after a process restart. */
    private fun open(): LibraryRepository {
        db?.close()
        db = Room.databaseBuilder(ctx, AppDatabase::class.java, "test.db").allowMainThreadQueries().build()
        var n = 0
        return LibraryRepository(db!!, DocFiles(root), clock = { ++now }, newId = { "id${++n}-${now}" })
    }

    @Test fun createRenameMoveSurviveRestart() = runBlocking {
        var repo = open()
        val folder = repo.createFolder("Đồ án tốt nghiệp", null, 2)
        val doc = repo.createDoc(DocKind.NOTEBOOK, "Giải tích", Paper(PaperStyle.GRID), null)
        repo.renameDoc(doc.id, "Giải tích 1 — Đạo hàm")
        repo.moveDoc(doc.id, folder.id)
        repo = open()
        val d = repo.docs.first().single()
        assertEquals("Giải tích 1 — Đạo hàm", d.title)
        assertEquals(folder.id, d.folderId)
        assertEquals(PaperStyle.GRID, d.paper.style)
        assertEquals("Đồ án tốt nghiệp", repo.folders.first().single().name)
        // meta.json mirror exists and is valid.
        assertEquals("Giải tích 1 — Đạo hàm", DocFiles(root).readMeta(d.id)?.title)
    }

    @Test fun deleteAndUndoPersist() = runBlocking {
        var repo = open()
        val a = repo.createDoc(DocKind.NOTE, "a", Paper())
        val stamp = repo.trashDoc(a.id)
        repo = open()
        assertTrue(repo.docs.first().isEmpty())
        repo.restore(stamp)
        repo = open()
        assertEquals(1, repo.docs.first().size)
    }

    @Test fun folderDeleteTakesContentsAndUndoRestoresOnlyThem() = runBlocking {
        val repo = open()
        val f = repo.createFolder("F", null, 0)
        val sub = repo.createFolder("Sub", f.id, 1)
        val inF = repo.createDoc(DocKind.NOTEBOOK, "in", Paper(), f.id)
        val inSub = repo.createDoc(DocKind.NOTEBOOK, "deep", Paper(), sub.id)
        val earlier = repo.createDoc(DocKind.NOTEBOOK, "earlier", Paper(), f.id)
        repo.trashDoc(earlier.id)
        val stamp = repo.trashFolder(f.id)
        assertTrue(repo.docs.first().isEmpty() && repo.folders.first().isEmpty())
        repo.restore(stamp)
        assertEquals(setOf(inF.id, inSub.id), repo.docs.first().map { it.id }.toSet())
        assertEquals(2, repo.folders.first().size)
    }

    @Test fun duplicateCopiesDocAndFiles() = runBlocking {
        val repo = open()
        val d = repo.createDoc(DocKind.NOTEBOOK, "Gốc", Paper())
        File(DocFiles(root).dir(d.id), "pages").mkdirs()
        File(DocFiles(root).dir(d.id), "pages/0.json").writeText("{}")
        val copy = repo.duplicate(d.id)
        assertNotNull(copy)
        assertTrue(File(DocFiles(root).dir(copy!!.id), "pages/0.json").exists())
        assertEquals(2, repo.docs.first().size)
    }

    @Test fun moveFolderRefusesCycle() = runBlocking {
        val repo = open()
        val a = repo.createFolder("A", null, 0)
        val b = repo.createFolder("B", a.id, 0)
        assertFalse(repo.moveFolder(a.id, b.id))
        assertTrue(repo.moveFolder(b.id, null))
    }

    @Test fun foldersReorderInsideTheirLevelAndCyclesAreRefused() = runBlocking {
        var repo = open()
        val a = repo.createFolder("A", null, 0)
        val inA = repo.createFolder("A1", a.id, 0)
        val b = repo.createFolder("B", null, 0)
        val c = repo.createFolder("C", null, 0)
        val deep = repo.createFolder("A1a", inA.id, 0)
        repo.reorderFolders(listOf(c.id, a.id, b.id))
        repo = open()
        assertEquals(listOf("C", "A1", "A", "B", "A1a"), repo.folders.first().map { it.name })
        assertFalse("into its own grandchild", repo.moveFolder(a.id, deep.id))
        assertFalse("into itself", repo.moveFolder(a.id, a.id))
        assertEquals(null, repo.folders.first().first { it.id == a.id }.parentId)
        assertTrue(repo.moveFolder(a.id, b.id))
    }

    @Test fun reorderPersists() = runBlocking {
        var repo = open()
        val a = repo.createDoc(DocKind.NOTEBOOK, "a", Paper())
        val b = repo.createDoc(DocKind.NOTEBOOK, "b", Paper())
        val c = repo.createDoc(DocKind.NOTEBOOK, "c", Paper())
        repo.reorderDocs(listOf(c.id, a.id, b.id))
        repo = open()
        assertEquals(listOf(c.id, a.id, b.id), repo.docs.first().map { it.id })
    }

    @Test fun reorderingAFewDocsKeepsTheOthersInPlace() = runBlocking {
        val repo = open()
        val (a, b, c, d) = listOf("a", "b", "c", "d").map { repo.createDoc(DocKind.NOTEBOOK, it, Paper()) }
        repo.reorderDocs(listOf(d.id, b.id))
        assertEquals(listOf(a.id, d.id, c.id, b.id), repo.docs.first().map { it.id })
    }

    @Test fun movingIsNotEditing() = runBlocking {
        val repo = open()
        val d = repo.createDoc(DocKind.NOTEBOOK, "a", Paper())
        val f = repo.createFolder("F", null, 0)
        repo.moveDoc(d.id, f.id)
        assertEquals(d.updatedAt, repo.getDoc(d.id)!!.updatedAt)
    }

    @Test fun purgeRemovesFilesOfOldTrash() = runBlocking {
        val repo = open()
        val d = repo.createDoc(DocKind.NOTEBOOK, "x", Paper())
        repo.trashDoc(d.id)
        repo.purgeOlderThan(Long.MAX_VALUE)
        assertNull(repo.getDoc(d.id))
        assertFalse(DocFiles(root).dir(d.id).exists())
    }

    @Test fun atomicWriteLeavesNoTmp() {
        val files = DocFiles(root)
        val f = File(root, "a/b.json")
        files.writeAtomic(f, "1".toByteArray()); files.writeAtomic(f, "22".toByteArray())
        assertEquals("22", f.readText())
        assertFalse(File(f.path + ".tmp").exists())
    }
}
