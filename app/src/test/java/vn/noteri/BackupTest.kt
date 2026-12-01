package vn.noteri

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import vn.noteri.core.data.files.StrokeCodec
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.audio.AudioFiles
import vn.noteri.feature.audio.AudioInfo
import vn.noteri.feature.backup.BackupError
import vn.noteri.feature.backup.BackupException
import vn.noteri.feature.backup.PreparedBackup
import vn.noteri.feature.backup.RestoreMode
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class BackupTest {
    private val made = ArrayList<BackupHarness>()
    private fun device(name: String, hook: () -> Unit = {}) = BackupHarness(name, hook).also { made += it }
    @After fun tearDown() = made.forEach { it.close() }
    @Before fun clean() { made.clear() }

    private fun stroke(id: Long) = InkStroke(id, InkTool.PEN, 0xFF112233.toInt(), 2f,
        FloatArray(InkStroke.STRIDE * 3) { if (it % InkStroke.STRIDE < 2) it.toFloat() else -1f })

    /** Notebook with ink, a PDF with bytes, an audio clip and a folder holding one note, plus today data. */
    private fun fill(d: BackupHarness) = runBlocking {
        val folder = d.repo.createFolder("Đồ án tốt nghiệp — Hệ thống thông tin quản lý", null, 2)
        val nb = d.repo.createDoc(DocKind.NOTEBOOK, "Giải tích 1 — Đạo hàm và tích phân", Paper(PaperStyle.GRID), folder.id)
        File(d.files.dir(nb.id), "pages").mkdirs()
        File(d.files.dir(nb.id), "pages/0.ink").writeBytes(StrokeCodec.encode(PageInk(listOf(stroke(1), stroke(2)))))
        val pdf = d.repo.createDoc(DocKind.PDF, "Giáo trình", Paper())
        File(d.files.dir(pdf.id), "source.pdf").writeBytes(ByteArray(5000) { (it * 7).toByte() })
        val au = d.repo.createDoc(DocKind.AUDIO, "Ghi âm 30/11", Paper())
        AudioFiles.clip(d.files.dir(au.id), "m4a").also { it.parentFile!!.mkdirs() }.writeBytes(ByteArray(3000) { it.toByte() })
        AudioFiles.writeInfo(d.files.dir(au.id), AudioInfo(61_000, List(48) { 10 + it }))
        d.db.todos().upsert(vn.noteri.core.data.today.Todo(date = "2026-12-01", time = 540, reminderMinutes = 10, text = "Nộp bài", sort = 1))
        d.db.todayCards().upsert(vn.noteri.core.data.today.TodayCard("agenda", "AGENDA", 0))
        d.db.dayMarks().upsert(vn.noteri.core.data.today.DayMark("2026-12-02", 3, "Thi"))
        Triple(folder, nb, pdf)
    }

    private suspend fun docsOf(d: BackupHarness) = d.db.docs().observeAll().first()

    private fun prepare(d: BackupHarness, bytes: ByteArray): PreparedBackup = runBlocking { d.service.prepare(bytes.inputStream()) }

    @Test fun v2RoundTripIsByteEqual() = runBlocking {
        val a = device("a"); fill(a)
        val first = a.exportBytes()
        val b = device("b")
        val p = prepare(b, first)
        assertEquals(3, p.preview.docs); assertEquals(1, p.preview.folders); assertTrue(p.preview.allScope); assertFalse(p.preview.legacy)
        b.service.restore(p, RestoreMode.Replace)
        assertArrayEquals(first, b.exportBytes())
        assertEquals(a.tree(), b.tree())
        assertEquals(1, b.db.todos().all().size)
    }

    @Test fun addKeepsExistingAndRemapsClashes() = runBlocking {
        val a = device("a"); fill(a)
        val bytes = a.exportBytes()
        val before = docsOf(a).size
        val s = a.service.restore(prepare(a, bytes), RestoreMode.Add)
        assertEquals(3, s.docs)
        val after = docsOf(a)
        assertEquals(before * 2, after.size)
        assertEquals(after.size, after.map { it.id }.toSet().size)
        // The restored copy of the notebook keeps its ink.
        val copies = after.filter { it.title.startsWith("Giải tích 1") }
        assertEquals(2, copies.size)
        copies.forEach { assertTrue(File(a.files.dir(it.id), "pages/0.ink").length() > 0) }
    }

    @Test fun folderBackupContainsOnlyThatSubtree() = runBlocking {
        val a = device("a"); val (folder, _, _) = fill(a)
        val p = prepare(a, a.exportBytes(folder.id))
        assertFalse(p.preview.allScope); assertEquals(1, p.preview.docs); assertEquals("Đồ án tốt nghiệp — Hệ thống thông tin quản lý", p.preview.rootName)
        val b = device("b")
        b.service.restore(p, RestoreMode.Add)
        assertEquals(0, b.db.todos().all().size) // today data is not part of a folder backup
        assertEquals(1, b.db.folders().live().size)
    }

    @Test fun corruptFilesGiveTheRightErrors() {
        val a = device("a"); fill(a)
        val good = a.exportBytes()
        fun err(bytes: ByteArray): BackupError {
            try { prepare(a, bytes) } catch (e: BackupException) { return e.error }
            fail("expected an error"); throw AssertionError()
        }
        assertEquals(BackupError.NotBackup, err(ByteArray(300) { it.toByte() }))
        assertEquals(BackupError.NotBackup, err(ByteArray(3)))
        assertEquals(BackupError.Truncated, err(good.copyOf(good.size / 2)))
        assertEquals(BackupError.NotBackup, err(zipOf("other.txt" to "x".toByteArray())))
        assertEquals(BackupError.Invalid, err(zipOf("manifest.json" to "{ nope".toByteArray())))
        assertEquals(BackupError.NotBackup, err(zipOf("manifest.json" to """{"app":"other","fmt":2}""".toByteArray())))
        assertEquals(BackupError.TooNew, err(zipOf("manifest.json" to """{"app":"noteri-android","fmt":9}""".toByteArray())))
        assertEquals(BackupError.Invalid, err(zipOf("manifest.json" to
            """{"app":"noteri-android","fmt":2,"docs":[{"id":"../x","folderId":null,"kind":"NOTE","title":"t","paperStyle":"BLANK","paperSize":"A4","paperColor":0,"pageCount":1,"lastPage":0,"sort":0,"createdAt":0,"updatedAt":0,"openedAt":0}]}""".toByteArray())))
        // Messages are Vietnamese.
        val ctx = a.ctx
        assertTrue(ctx.getString(BackupError.TooNew.res).contains("phiên bản"))
        assertTrue(ctx.getString(BackupError.Truncated.res).contains("cắt dở"))
        assertTrue(ctx.getString(BackupError.NotBackup.res).contains("không phải"))
    }

    @Test fun pdfWithoutSourceIsIncomplete() = runBlocking {
        val a = device("a"); fill(a)
        val m = String(java.util.zip.ZipFile(File(a.cache, "x").also { it.writeBytes(a.exportBytes()) }).use { z -> z.getInputStream(z.getEntry("manifest.json")).readBytes() })
        val b = device("b")
        val p = prepare(b, zipOf("manifest.json" to m.toByteArray()))
        try { b.service.restore(p, RestoreMode.Add); fail() } catch (e: BackupException) { assertEquals(BackupError.Incomplete, e.error) }
        assertEquals(0, b.db.folders().live().size)
    }

    @Test fun failedRestoreLeavesDataUntouched() = runBlocking {
        var boom = false
        val d = device("a") { if (boom) error("disk died") }
        fill(d)
        val bytes = d.exportBytes()
        val docsBefore = docsOf(d).map { it.id to it.title }.sortedBy { it.first }
        val treeBefore = d.tree(); val todosBefore = d.db.todos().all().size
        boom = true
        for (mode in RestoreMode.entries) {
            try { d.service.restore(prepare(d, bytes), mode); fail() } catch (e: BackupException) { assertEquals(BackupError.Failed, e.error) }
            assertEquals(docsBefore, docsOf(d).map { it.id to it.title }.sortedBy { it.first })
            assertEquals(treeBefore, d.tree())
            assertEquals(todosBefore, d.db.todos().all().size)
            assertFalse(File(d.root, "restore-tmp").exists())
            assertFalse(File(d.root, "docs.old").exists())
        }
    }

    // --- legacy v1 ---

    private fun legacyFile(): ByteArray = LegacyFileBuilder().run {
        str("manifest", """{"app":"noteri","fmt":1,"ver":"1.0","t":1700000000000,"scope":"all","root":null,
            "folders":[{"id":"f1","name":"Môn học","parent":null},{"id":"f2","name":"Toán","parent":"f1"}],
            "docs":[
              {"id":"n1","name":"Giải tích — chương 1","type":"page","folder":"f2","updated":1700000001000,"pattern":"grid","ratio":0.7},
              {"id":"n2","name":"Giấy note","type":"note","folder":null,"updated":1700000002000},
              {"id":"p1","name":"Giáo trình","type":"pdf","folder":"f1","updated":1700000003000},
              {"id":"a1","name":"Ghi âm 01/09/2025","type":"audio","folder":null,"updated":1700000004000,"dur":12.5,"wf":[10,50,100]},
              {"id":"i1","name":"Ảnh bảng","type":"image","folder":null,"updated":1700000005000},
              {"id":"bad","name":"Hỏng","type":"page","folder":null}]}""")
        str("d:n1", """{"cw":800,"ch":1100,"pattern":"grid","paper":"#fff","custom":{"k":1},
            "strokes":[{"t":"p","c":"#102030","w":3,"p":[0,0,10,10,20,5]},{"t":"h","c":"rgba(255,235,59,0.5)","w":18,"p":[5,5,50,5]}],
            "objs":[{"id":"t1","k":"text","x":10,"y":20,"w":300,"h":40,"fs":24,"txt":"Đạo hàm của x² là 2x","c2":"#000"},
                    {"id":"g1","k":"img","x":0,"y":100,"w":100,"h":80,"src":"data:image/png;base64,AAAA"},
                    {"id":"m1","k":"node","x":0,"y":300,"w":200,"h":60,"txt":"Ý chính"},{"id":"m2","k":"node","x":300,"y":300,"w":200,"h":60,"txt":"Ý phụ"}],
            "edges":[{"id":"e1","a":"m1","b":"m2","st":1}]}""")
        str("d:n2", """{"strokes":[],"objs":[],"edges":[]}""")
        str("d:bad", "{ không phải json")
        blob("p:p1", "application/pdf", ByteArray(2048) { (it % 251).toByte() })
        blob("a:a1", "audio/webm", ByteArray(1500) { (it % 13).toByte() })
        blob("i:i1", "image/png", ByteArray(700) { 9 })
        finish()
    }

    @Test fun legacyImportMapsEverything() = runBlocking {
        val d = device("a")
        val p = prepare(d, legacyFile())
        assertTrue(p.preview.legacy); assertEquals(6, p.preview.docs); assertEquals(2, p.preview.folders)
        val s = d.service.restore(p, RestoreMode.Add)
        assertEquals(5, s.docs); assertEquals(1, s.unreadable)
        assertEquals(mapOf("notebooks" to 2, "pdfs" to 1, "images" to 1, "audios" to 1), s.counts)
        val docs = docsOf(d)
        val folders = d.db.folders().live().associateBy { it.name }
        assertEquals(folders.getValue("Môn học").id, folders.getValue("Toán").parentId)
        val nb = docs.single { it.title.startsWith("Giải tích") }
        assertEquals(folders.getValue("Toán").id, nb.folderId); assertEquals("GRID", nb.paperStyle); assertEquals(1700000001000, nb.updatedAt)
        val ink = StrokeCodec.decode(File(d.files.dir(nb.id), "pages/0.ink").readBytes()).strokes
        assertEquals(2, ink.size)
        assertEquals(InkTool.PEN, ink[0].tool); assertEquals(0xFF102030.toInt(), ink[0].argb); assertEquals(3, ink[0].count); assertEquals(20f, ink[0].x(2), 0f)
        assertEquals(InkTool.HIGHLIGHTER, ink[1].tool); assertEquals(0x80FFEB3B.toInt(), ink[1].argb)
        val legacy = File(d.files.dir(nb.id), "pages/0.legacy.json").readText()
        assertTrue(legacy.contains("Đạo hàm của x² là 2x")); assertTrue(legacy.contains("data:image/png;base64,AAAA"))
        assertTrue(legacy.contains("\"edges\":[{\"id\":\"e1\"")); assertTrue(legacy.contains("\"custom\""))
        val objs = vn.noteri.feature.editor.objects.ObjectCodec.decode(File(d.files.dir(nb.id), "pages/0.json").readBytes()).objects
        assertEquals(4, objs.size)
        assertEquals("Đạo hàm của x² là 2x", (objs[0] as vn.noteri.feature.editor.objects.TextBox).text)
        assertTrue(objs[1] is vn.noteri.feature.editor.objects.ImageObj)
        assertEquals(objs[2].id, (objs[3] as vn.noteri.feature.editor.objects.MindNode).parentId)
        assertEquals(800f, d.db.pages().forDoc(nb.id).single().widthPt, 0f)
        val pdf = docs.single { it.kind == "PDF" }
        assertEquals(2048, File(d.files.dir(pdf.id), "source.pdf").length())
        val au = docs.single { it.kind == "AUDIO" }
        val info = AudioFiles.readInfo(d.files.dir(au.id))!!
        assertEquals(12_500, info.durMs); assertEquals("webm", info.ext); assertEquals(listOf(10, 50, 100), info.wave)
        assertEquals(1500, AudioFiles.clip(d.files.dir(au.id), info).length())
        assertEquals(700, File(d.files.dir(docs.single { it.kind == "IMAGE" }.id), "images/main").length())
        assertFalse(docs.any { it.title == "Hỏng" })
    }

    @Test fun legacyErrors() {
        val d = device("a")
        fun err(b: ByteArray): BackupError { try { prepare(d, b) } catch (e: BackupException) { return e.error }; fail(); throw AssertionError() }
        val good = legacyFile()
        assertEquals(BackupError.TooNew, err(good.clone().also { it[6] = 2 }))
        assertEquals(BackupError.Truncated, err(good.copyOf(good.size - 600)))
        assertEquals(BackupError.Truncated, err(good.copyOf(40)))
        val noEnd = LegacyFileBuilder().run { str("manifest", """{"app":"noteri","fmt":1,"folders":[],"docs":[]}"""); finish(withEnd = false) }
        assertEquals(BackupError.Incomplete, err(noEnd))
        val wrongCount = LegacyFileBuilder().run { str("manifest", """{"app":"noteri","fmt":1,"folders":[],"docs":[]}"""); str("d:x", "{}"); str("end", """{"n":9}"""); finish(withEnd = false) }
        assertEquals(BackupError.Incomplete, err(wrongCount))
        val badManifest = LegacyFileBuilder().run { str("manifest", """{"app":"x"}"""); finish() }
        assertEquals(BackupError.Invalid, err(badManifest))
    }

    @Test fun legacyReplaceWipesOldData() = runBlocking {
        val d = device("a"); fill(d)
        d.service.restore(prepare(d, legacyFile()), RestoreMode.Replace)
        val docs = docsOf(d)
        assertEquals(5, docs.size)
        assertFalse(docs.any { it.title.startsWith("Giáo trình") && it.kind == "PDF" && File(d.files.dir(it.id), "source.pdf").length() == 5000L })
        assertEquals(0, d.db.todos().all().size)
        assertEquals(setOf("Môn học", "Toán"), d.db.folders().live().map { it.name }.toSet())
    }

    private fun zipOf(vararg e: Pair<String, ByteArray>): ByteArray {
        val o = java.io.ByteArrayOutputStream()
        ZipOutputStream(o).use { z -> for ((n, b) in e) { z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() } }
        return o.toByteArray()
    }
}
