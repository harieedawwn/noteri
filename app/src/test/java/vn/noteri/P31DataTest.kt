package vn.noteri

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import vn.noteri.core.data.db.PageText
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.feature.backup.RestoreMode
import vn.noteri.feature.backup.legacy.LegacyConverter
import vn.noteri.feature.backup.legacy.LegacyReader
import vn.noteri.feature.export.ExportFiles
import vn.noteri.feature.settings.AppMode
import vn.noteri.feature.settings.AppSettings
import vn.noteri.feature.settings.ThemeMode
import vn.noteri.feature.settings.backupMap
import vn.noteri.feature.settings.restoreMap
import java.io.File

/** P31 items 1: backup/restore completeness, export contract MIME, legacy import. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class P31DataTest {
    private val made = ArrayList<BackupHarness>()
    private fun device(name: String) = BackupHarness(name).also { made += it }
    @After fun tearDown() = made.forEach { it.close() }

    @Test fun backupCarriesTheTimetableAndReplaceBringsItBack() = runBlocking {
        val a = device("a")
        a.db.timetable().upsert(TimetableSlot(weekday = 2, start = 480, end = 540, subject = "Giải tích — tiết 1", room = "B3-201", colorIndex = 3))
        val b = device("b")
        b.service.restore(b.service.prepare(a.exportBytes().inputStream()), RestoreMode.Replace)
        val slots = b.db.timetable().all()
        assertEquals(1, slots.size); assertEquals("Giải tích — tiết 1", slots[0].subject); assertEquals("B3-201", slots[0].room)
    }

    @Test fun replaceClearsSlotsSearchIndexThumbsAndPdfCache() = runBlocking {
        val src = device("src")
        val d = device("dst")
        val doc = d.repo.createDoc(DocKind.NOTEBOOK, "Sổ cũ", Paper())
        d.db.timetable().upsert(TimetableSlot(weekday = 1, start = 1, end = 2, subject = "Cũ", room = null, colorIndex = 0))
        d.db.pageText().insert(PageText(doc = doc.id, pageIndex = 0, stamp = 1, text = "chữ cũ", body = "chu cu"))
        val thumbs = File(d.root, "thumbs").apply { mkdirs() }.also { File(it, "${doc.id}.webp").writeBytes(byteArrayOf(1)) }
        val pdfCache = File(d.cache, "pdf/${doc.id}").apply { mkdirs() }.also { File(it, "t.webp").writeBytes(byteArrayOf(1)) }
        d.service.restore(d.service.prepare(src.exportBytes().inputStream()), RestoreMode.Replace)
        assertEquals(0, d.db.timetable().all().size)
        assertEquals(0, d.db.pageText().stamps().size)
        assertFalse(thumbs.exists()); assertFalse(pdfCache.exists())
    }

    @Test fun exportContractUsesTheMimeOfTheCurrentFormat() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        var mime = "application/pdf"
        val c = ExportFiles.createContract { mime }
        assertEquals("application/pdf", c.createIntent(ctx, "a.pdf").type)
        mime = ExportFiles.mime("zip")
        assertEquals("application/zip", c.createIntent(ctx, "a.zip").type)
        mime = ExportFiles.mime("png")
        assertEquals("image/png", c.createIntent(ctx, "a.png").type)
    }

    @org.junit.Ignore("hangs forever under Robolectric (DataStore wake-up lost); blocked CI for 40 min, see P33 log") @Test fun settingsBackupRoundTripsEverythingTheUserChanged() = runBlocking {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        val s = AppSettings(ctx)
        s.setMode(AppMode.Dim); s.setHue(130f, 0.8f); s.setKeepScreenOn(true); s.setWeekStartsMonday(false)
        s.setDefaultReminderMin(30); s.setUiSounds(false); s.setAccent(3)
        val saved = s.backupMap()
        s.setMode(AppMode.Light); s.setPalette(2); s.setKeepScreenOn(false); s.setWeekStartsMonday(true)
        s.setDefaultReminderMin(5); s.setUiSounds(true); s.setAccent(0)
        s.restoreMap(saved)
        val p = s.current()
        assertEquals(ThemeMode.Dark, p.theme); assertTrue(p.dim); assertEquals(12, p.palette); assertEquals(130f, p.hue, 0f)
        assertEquals(0.8f, p.strength, 0f); assertTrue(p.keepScreenOn); assertFalse(p.weekStartsMonday)
        assertEquals(30, p.defaultReminderMin); assertFalse(p.uiSounds); assertEquals(3, p.accentIndex)
        s.restoreMap(mapOf("theme" to "Light", "reduceEffects" to "true"))   // an old backup: only two keys, nothing else breaks
        assertEquals(ThemeMode.Light, s.current().theme); assertTrue(s.current().reduceEffects)
    }

    private fun legacyPdfFile(): ByteArray = LegacyFileBuilder().run {
        str("manifest", """{"app":"noteri","fmt":1,"t":1,"scope":"all","folders":[],"docs":[{"id":"p1","name":"PDF ngang","type":"pdf","folder":null,"updated":5}]}""")
        blob("p:p1", "application/pdf", ByteArray(4096) { 1 })
        finish()
    }

    @Test fun legacyPdfKeepsEachPagesOwnSize() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        val tmp = File(ctx.cacheDir, "p31-legacy").apply { deleteRecursively(); mkdirs() }
        val f = File(tmp, "in.noteri").apply { writeBytes(legacyPdfFile()) }
        val a = LegacyReader.read(f, File(tmp, "blobs"))
        val plan = LegacyConverter(File(tmp, "stage"), pdfPageSizes = { listOf(842f to 595f, 595f to 842f) }).convert(a)
        val pages = plan.pages.sortedBy { it.index }
        assertEquals(listOf(842f to 595f, 595f to 842f), pages.map { it.widthPt to it.heightPt })
        tmp.deleteRecursively()
    }

    @Test fun legacyPreviewSkipsBlobBodies() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        val tmp = File(ctx.cacheDir, "p31-peek").apply { deleteRecursively(); mkdirs() }
        val f = File(tmp, "in.noteri").apply { writeBytes(legacyPdfFile()) }
        val a = LegacyReader.read(f, File(tmp, "peek"), skipBlobs = true)
        assertTrue(a.blobs.isEmpty()); assertEquals(1, a.manifest["docs"]!!.let { (it as kotlinx.serialization.json.JsonArray).size })
        assertEquals(0, File(tmp, "peek").listFiles()?.size ?: 0)
        tmp.deleteRecursively()
    }
}
