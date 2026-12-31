package vn.noteri

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
import vn.noteri.core.data.db.MIGRATION_3_4
import vn.noteri.core.data.db.MIGRATION_5_6
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.data.files.PageStore
import vn.noteri.core.data.library.LibraryRepository
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.MIGRATION_1_2
import vn.noteri.core.data.today.MIGRATION_2_3
import vn.noteri.core.data.today.MIGRATION_4_5
import vn.noteri.core.data.today.Todo
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.feature.backup.auto.AutoBackup
import vn.noteri.feature.capture.CaptureSession
import vn.noteri.feature.capture.CaptureStore
import vn.noteri.feature.editor.canvas.ViewState
import vn.noteri.feature.library.reopenDocs
import vn.noteri.feature.recognize.LineGrouper
import vn.noteri.feature.recognize.PageTextQuery
import vn.noteri.feature.recognize.RecognitionIndexer
import vn.noteri.feature.recognize.Recognizer
import vn.noteri.feature.reminders.ImportantAlarm
import vn.noteri.feature.reminders.ImportantDays
import vn.noteri.feature.reminders.ReminderMath
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** P25: handwriting index and search (fake recogniser), migration 5→6, quick capture, resume, backup pruning, smart reminders. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class P25SmartTest {
    private lateinit var ctx: Context
    private lateinit var root: File
    private lateinit var db: AppDatabase
    private lateinit var files: DocFiles
    private lateinit var pages: PageStore
    private lateinit var library: LibraryRepository

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        root = File(ctx.cacheDir, "p25").apply { deleteRecursively(); mkdirs() }
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        files = DocFiles(root); pages = PageStore(files)
        library = LibraryRepository(db, files)
    }
    @After fun tearDown() { db.close(); root.deleteRecursively() }

    private fun stroke(id: Long, tool: InkTool = InkTool.PEN, vararg xy: Float): InkStroke {
        val p = FloatArray(xy.size / 2 * InkStroke.STRIDE) { InkStroke.NONE }
        for (i in 0 until xy.size / 2) { p[i * 6] = xy[i * 2]; p[i * 6 + 1] = xy[i * 2 + 1]; p[i * 6 + 2] = i * 10f }
        return InkStroke(id, tool, 0xFF000000.toInt(), 2f, p)
    }

    /** Pretends every line says [say]; counts the lines it was asked to read. */
    private class FakeRecognizer(var say: String = "Cấp số cộng") : Recognizer {
        var lines = 0
        override suspend fun modelReady() = true
        override suspend fun downloadModel() = true
        override suspend fun recognizeLine(strokes: List<InkStroke>, width: Float, height: Float): String { lines++; return say }
    }

    // ---- pure helpers ----

    @Test fun queryFoldsDiacriticsAndMakesPrefixTerms() {
        assertEquals("cap so cong", PageTextQuery.body("  Cấp   SỐ\ncộng "))
        assertEquals("body:cap* body:so*", PageTextQuery.match("Cấp số"))
        assertEquals("body:do* body:an*", PageTextQuery.match("Đồ án!"))
        assertNull(PageTextQuery.match("  ?! "))
    }

    @Test fun snippetCentresOnTheHitAndTitleTakesTheFirstLine() {
        val text = "Bài giảng tuần ba về dãy số. Cấp số cộng có công sai d không đổi, số hạng tổng quát u_n = u_1 + (n-1)d. Hết."
        val s = PageTextQuery.snippet(text, "cấp số", radius = 14)
        assertTrue(s, "Cấp số cộng" in s)
        assertTrue(s.startsWith("…") && s.endsWith("…"))
        assertEquals("Bài giảng tuần ba về dãy số", PageTextQuery.title("\nBài giảng tuần ba về dãy số\nCấp số cộng"))
        assertTrue(PageTextQuery.title("Một dòng rất dài ".repeat(8))!!.length <= 40)
        assertNull(PageTextQuery.title("  \n "))
    }

    @Test fun lineGrouperSplitsRowsAndSkipsHighlighter() {
        val l1a = stroke(1, xy = floatArrayOf(10f, 10f, 20f, 22f)); val l1b = stroke(2, xy = floatArrayOf(30f, 12f, 40f, 24f))
        val l2 = stroke(3, xy = floatArrayOf(10f, 60f, 40f, 72f))
        val hl = stroke(4, InkTool.HIGHLIGHTER, 0f, 0f, 200f, 200f)
        val lines = LineGrouper.group(listOf(l2, l1b, hl, l1a))
        assertEquals(2, lines.size)
        assertEquals(listOf(1L, 2L), lines[0].strokes.map { it.id })
        assertEquals(listOf(3L), lines[1].strokes.map { it.id })
    }

    @Test fun viewStateRoundTripsAndRejectsGarbage() {
        val s = ViewState(2.5f, 12.5f, 840f)
        assertEquals(s, ViewState.decode(s.encode()))
        assertNull(ViewState.decode("x|1|2")); assertNull(ViewState.decode("1|2")); assertNull(ViewState.decode(null))
    }

    @Test fun backupKeepsTheNewestFourOfOurFilesOnly() {
        val files = listOf("Noteri-2026-11-01.noteri" to 1L, "Noteri-2026-11-08.noteri" to 2L, "Noteri-2026-11-15.noteri" to 3L,
            "Noteri-2026-11-22.noteri" to 4L, "Noteri-2026-11-29.noteri" to 5L, "Noteri-2026-11-29 (1).noteri" to 6L, "bai-tap.pdf" to 0L, "Noteri-ghi-chu.txt" to 0L)
        val doomed = AutoBackup.toDelete(files)
        assertEquals(setOf("Noteri-2026-11-01.noteri" to 1L, "Noteri-2026-11-08.noteri" to 2L), doomed)
        assertEquals("Noteri-2026-12-02.noteri", AutoBackup.fileName(LocalDate.of(2026, 12, 2)))
    }

    @Test fun reopenRowShowsOnlyOpenedDocsNewestFirstMaxFive() = runBlocking {
        var t = 100L
        val l = LibraryRepository(db, files, clock = { t++ })
        val docs = (1..7).map { l.createDoc(DocKind.NOTEBOOK, "N$it", Paper()) }
        for (d in docs.take(6)) l.markOpened(d.id, 2)
        val shown = reopenDocs(runBlocking { l.docs.first() })
        assertEquals(5, shown.size)
        assertEquals(listOf("N6", "N5", "N4", "N3", "N2"), shown.map { it.title })
        assertFalse(shown.any { it.title == "N7" })
    }

    // ---- smart reminders ----

    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private fun at(d: LocalDate, h: Int, m: Int = 0) = d.atTime(h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun timedTodoWithoutReminderGetsTheDefaultOnlyWhenSmartIsOn() {
        val day = LocalDate.of(2027, 3, 2)
        val t = Todo(id = 1, date = day.toString(), time = 8 * 60, reminderMinutes = null, text = "Ôn Giải tích", sort = 1)
        assertNull(ReminderMath.triggerAt(t, zone))
        assertEquals(at(day, 7, 50), ReminderMath.triggerAt(t, zone, defaultMin = 10))
        // An explicit reminder always wins over the default.
        assertEquals(at(day, 7, 30), ReminderMath.triggerAt(t.copy(reminderMinutes = 30), zone, defaultMin = 10))
        // No time (all-day) or done: nothing.
        assertNull(ReminderMath.triggerAt(t.copy(time = null), zone, 10)); assertNull(ReminderMath.triggerAt(t.copy(done = true), zone, 10))
    }

    @Test fun importantDayNotifiesAt7ThreeDaysBeforeAndOnTheDay() {
        val exam = LocalDate.of(2027, 3, 10)
        val marks = listOf(DayMark(exam.toString(), 3, "Thi giữa kỳ", important = true), DayMark("2027-03-12", 1, "x", important = false))
        val all = ImportantDays.pending(marks, now = at(LocalDate.of(2027, 3, 1), 12), zone = zone)
        assertEquals(listOf(ImportantAlarm(exam, 3) to at(LocalDate.of(2027, 3, 7), 7), ImportantAlarm(exam, 0) to at(exam, 7)), all)
        // Already past the first one: only the day itself is left.
        assertEquals(1, ImportantDays.pending(marks, at(LocalDate.of(2027, 3, 8), 9), zone).size)
        assertTrue(ImportantDays.requestCode(ImportantAlarm(exam, 3)) < 0)
        assertTrue(ImportantDays.requestCode(ImportantAlarm(exam, 3)) != ImportantDays.requestCode(ImportantAlarm(exam, 0)))
    }

    // ---- handwriting index (fake recogniser) ----

    @Test fun searchFindsAHandwrittenWordAndUntitledPagesGetATitle() = runBlocking {
        val d = library.createDoc(DocKind.NOTEBOOK, "", Paper())
        pages.write(d.id, 0, PageInk(listOf(stroke(1, xy = floatArrayOf(10f, 10f, 80f, 24f)))), erased = false)
        val fake = FakeRecognizer("Cấp số cộng")
        val indexer = RecognitionIndexer(db, pages, library, fake)
        assertEquals(1, indexer.pending().size)
        assertEquals(1, indexer.run())
        // Diacritic-insensitive, prefix, multi-word.
        for (q in listOf("cấp số", "cap so cong", "CỘNG", "cong")) {
            val hits = db.pageText().search(PageTextQuery.match(q)!!, 10)
            assertEquals(q, 1, hits.size); assertEquals(d.id, hits[0].doc); assertEquals(0, hits[0].pageIndex)
        }
        assertTrue(db.pageText().search(PageTextQuery.match("tích phân")!!, 10).isEmpty())
        // Only the body column matches: the doc id can never be found as text.
        assertTrue(db.pageText().search(PageTextQuery.match(d.id.take(6))!!, 10).isEmpty())
        assertEquals("Cấp số cộng", library.getDoc(d.id)!!.title)
        // Unchanged ink is not read again; a new stroke is.
        val before = fake.lines
        assertEquals(0, indexer.pending().size); assertEquals(0, indexer.run()); assertEquals(before, fake.lines)
        fake.say = "Tích phân từng phần"
        val f = pages.inkFile(d.id, 0)
        pages.write(d.id, 0, PageInk(listOf(stroke(1, xy = floatArrayOf(10f, 10f, 80f, 24f)), stroke(2, xy = floatArrayOf(10f, 40f, 80f, 54f)))), erased = false)
        f.setLastModified(f.lastModified() + 5_000)
        assertEquals(1, indexer.run())
        assertEquals(1, db.pageText().search(PageTextQuery.match("tich phan")!!, 10).size)
        assertTrue(db.pageText().search(PageTextQuery.match("cap so")!!, 10).isEmpty()) // old text replaced
        assertEquals("Cấp số cộng", library.getDoc(d.id)!!.title) // a title the app set is not overwritten
    }

    @Test fun trashedOrShortenedDocsLoseTheirIndexedText() = runBlocking {
        val d = library.createDoc(DocKind.NOTEBOOK, "Giải tích", Paper())
        pages.write(d.id, 0, PageInk(listOf(stroke(1, xy = floatArrayOf(1f, 1f, 50f, 10f)))), erased = false)
        val indexer = RecognitionIndexer(db, pages, library, FakeRecognizer("đạo hàm"))
        indexer.run()
        assertEquals(1, db.pageText().search("body:dao*", 10).size)
        library.trashDoc(d.id)
        indexer.pending() // cleanup happens when the worker looks for work
        assertEquals(0, db.pageText().search("body:dao*", 10).size)
        assertEquals("Giải tích", library.getDoc(d.id)!!.title)
    }

    // ---- quick capture ----

    @Test fun captureSessionSavesIntoGhiNhanhFolderAndKeepsOneNotebook() = runBlocking {
        val store = CaptureStore(db, library, pages, "Ghi nhanh")
        val session = CaptureSession(store::save, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined))
        session.saveNow() // nothing written yet: nothing saved
        assertTrue(library.docs.first().isEmpty())
        session.commit(0, stroke(session.document.newId(), xy = floatArrayOf(5f, 5f, 60f, 30f)))
        session.saveNow()
        session.commit(0, stroke(session.document.newId(), xy = floatArrayOf(5f, 50f, 60f, 70f)))
        session.saveNow()
        val docs = library.docs.first()
        assertEquals(1, docs.size)
        val folder = db.folders().live().single { it.name == "Ghi nhanh" }
        assertEquals(folder.id, docs[0].folderId)
        assertEquals(2, pages.read(docs[0].id, 0).strokes.size)
        // Undo then redo; the saved page follows the next save.
        session.undo(); assertTrue(session.canRedo)
        session.saveNow()
        assertEquals(1, pages.read(docs[0].id, 0).strokes.size)
        // A second capture reuses the folder.
        val again = CaptureSession(store::save, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined))
        again.commit(0, stroke(again.document.newId(), xy = floatArrayOf(1f, 1f, 9f, 9f))); again.saveNow()
        assertEquals(1, db.folders().live().count { it.name == "Ghi nhanh" })
        assertEquals(2, library.docs.first().size)
    }

    @Test fun captureFolderMadeUnderTheOldNameIsRenamedNotDoubled() = runBlocking {
        val old = CaptureStore(db, library, pages, "Ghi nhanh").folderId()
        assertEquals(old, CaptureStore(db, library, pages, "Note").folderId())
        assertEquals(listOf("Note"), db.folders().live().map { it.name })
    }

    // ---- migration ----

    @Test fun migration5To6AddsTheSearchTableAndKeepsDocs() {
        ctx.deleteDatabase("migr6.db")
        val file = ctx.getDatabasePath("migr6.db").also { it.parentFile?.mkdirs() }
        val json = JSONObject(File("schemas/vn.noteri.core.data.db.AppDatabase/5.json").readText())
        val entities = json.getJSONObject("database").getJSONArray("entities")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { sq ->
            for (i in 0 until entities.length()) {
                val e = entities.getJSONObject(i); val table = e.getString("tableName")
                sq.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
                val idx = e.optJSONArray("indices")
                for (k in 0 until (idx?.length() ?: 0)) sq.execSQL(idx!!.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", table))
            }
            sq.execSQL("INSERT INTO docs(id,folderId,kind,title,paperStyle,paperSize,paperColor,pageCount,lastPage,sort,createdAt,updatedAt,openedAt,deletedAt,paperDensity) VALUES('d1',NULL,'NOTEBOOK','Đại số','LINED','A4',0,1,0,1,1,1,1,NULL,1)")
            sq.version = 5
        }
        val room = Room.databaseBuilder(ctx, AppDatabase::class.java, "migr6.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).allowMainThreadQueries().build()
        runBlocking {
            assertEquals("Đại số", room.docs().get("d1")!!.title)
            room.pageText().put(vn.noteri.core.data.db.PageText(doc = "d1", pageIndex = 0, stamp = 1, text = "Ma trận", body = "ma tran"))
            assertNotNull(room.pageText().search("body:ma*", 5).singleOrNull())
        }
        room.close()
    }
}
