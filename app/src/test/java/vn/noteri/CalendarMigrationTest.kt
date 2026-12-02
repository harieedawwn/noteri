package vn.noteri

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.db.MIGRATION_3_4
import vn.noteri.core.data.db.MIGRATION_5_6
import vn.noteri.core.data.today.MIGRATION_1_2
import vn.noteri.core.data.today.MIGRATION_2_3
import vn.noteri.core.data.today.MIGRATION_4_5
import vn.noteri.core.data.today.TimetableSlot
import java.io.File

/** Builds a real v4 database from the exported schema, migrates it to v5 with Room and checks nothing was lost. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class CalendarMigrationTest {
    private fun v4Tables(): List<String> {
        val json = JSONObject(File("schemas/vn.noteri.core.data.db.AppDatabase/4.json").readText())
        val entities = json.getJSONObject("database").getJSONArray("entities")
        return (0 until entities.length()).flatMap { i ->
            val e = entities.getJSONObject(i)
            val table = e.getString("tableName")
            val idx = e.optJSONArray("indices")
            listOf(e.getString("createSql").replace("\${TABLE_NAME}", table)) +
                (0 until (idx?.length() ?: 0)).map { k -> idx!!.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", table) }
        }
    }

    @Test fun migration4To5KeepsRowsAndAddsImportantAndTimetable() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        ctx.deleteDatabase("migr.db")
        val file = ctx.getDatabasePath("migr.db").also { it.parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            v4Tables().forEach { db.execSQL(it) }
            db.execSQL("INSERT INTO day_marks(date,color,note) VALUES('2027-03-02',3,'Thi giữa kỳ')")
            db.execSQL("INSERT INTO day_marks(date,color,note) VALUES('2027-03-03',NULL,NULL)")
            db.execSQL("INSERT INTO todos(date,time,reminderMinutes,text,done,sort) VALUES('2027-03-02',480,10,'Ôn Giải tích',0,1)")
            db.version = 4
        }
        val room = Room.databaseBuilder(ctx, AppDatabase::class.java, "migr.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).allowMainThreadQueries().build()
        runBlocking {
            val m = room.dayMarks().get("2027-03-02")!!
            assertEquals(3, m.color); assertEquals("Thi giữa kỳ", m.note); assertFalse(m.important)
            assertNull(room.dayMarks().get("2027-03-03")!!.color)
            assertEquals("Ôn Giải tích", room.todos().all().single().text)
            val id = room.timetable().upsert(TimetableSlot(weekday = 2, start = 450, end = 540, subject = "Giải tích 1", room = "A2.301", colorIndex = 4))
            room.dayMarks().upsert(m.copy(important = true))
            assertTrue(room.dayMarks().get("2027-03-02")!!.important)
            assertEquals("A2.301", room.timetable().observeAll().first().single { it.id == id }.room)
        }
        room.close()
    }

    @Test fun schema5ExportExists() {
        assertTrue(File("schemas/vn.noteri.core.data.db.AppDatabase/5.json").readText().contains("timetable_slots"))
    }
}
