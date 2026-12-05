package vn.noteri

import android.Manifest
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import vn.noteri.core.data.today.CalendarPrefs
import vn.noteri.core.data.today.CalendarRepository
import vn.noteri.core.data.today.label
import vn.noteri.feature.reminders.NoAlarmScheduler
import java.time.LocalDate

/** Two Google accounts that both own a calendar called "Events", plus a holiday calendar and a read-only one. */
class TwoAccountsProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor {
        if (uri.toString().contains("instances")) {
            lastInstanceSelection = s
            return MatrixCursor(arrayOf("event_id", "title", "begin", "end", "allDay", "eventLocation", "calendar_color", "rrule")).also {
                val day = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).plusHours(9).toInstant().toEpochMilli()
                it.addRow(arrayOf<Any?>(1L, "Họp", day, day + 3_600_000L, 0, null, 0xFF2E7D5B.toInt(), null))
            }
        }
        val c = MatrixCursor(arrayOf("_id", "calendar_displayName", "calendar_color", "account_name", "account_type", "isPrimary", "calendar_access_level", "ownerAccount"))
        c.addRow(arrayOf<Any?>(1L, "Events", 0xFF3E8E8A.toInt(), "an@gmail.com", "com.google", 0, 700, "an@gmail.com"))
        c.addRow(arrayOf<Any?>(2L, "Events", 0xFFC8643F.toInt(), "binh@gmail.com", "com.google", 1, 700, "binh@gmail.com"))
        c.addRow(arrayOf<Any?>(3L, "Ngày lễ ở Việt Nam", 0xFF7A4BC2.toInt(), "an@gmail.com", "com.google", 0, 200, "vi.vietnamese#holiday@group.v.calendar.google.com"))
        c.addRow(arrayOf<Any?>(4L, "Lịch lớp", 0xFF2E7D5B.toInt(), "an@gmail.com", "com.google", 0, 200, "lop@group.calendar.google.com"))
        return c
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, v: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
    companion object { @Volatile var lastInstanceSelection: String? = null }
}

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class P33CalendarTest {
    private val app get() = ApplicationProvider.getApplicationContext<App>()

    @Before fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        Robolectric.setupContentProvider(TwoAccountsProvider::class.java, CalendarContract.AUTHORITY)
        CalendarPrefs.of(app).let { p -> p.hiddenCalendars.value.forEach { p.setCalendarShown(it, true) } }
    }

    @Test fun readsAccountsPrimaryFirstAndDropsHolidayCalendar() = runBlocking {
        val all = CalendarRepository(app).allCalendars()
        assertEquals(setOf(1L, 2L, 4L), all.map { it.id }.toSet())
        assertEquals(listOf("an@gmail.com", "an@gmail.com", "binh@gmail.com"), all.map { it.account })
        assertTrue(all.first { it.id == 2L }.primary)
        assertFalse(all.first { it.id == 4L }.writable)
    }

    @Test fun sameNamedCalendarsShowTheirAccount() = runBlocking {
        val repo = CalendarRepository(app)
        val writable = repo.writableCalendars()
        assertEquals(setOf(1L, 2L), writable.map { it.id }.toSet())
        assertEquals("Events (an@gmail.com)", writable.label(writable.first { it.id == 1L }))
        assertEquals("Events (binh@gmail.com)", writable.label(writable.first { it.id == 2L }))
    }

    @Test fun targetFallsBackToPrimaryThenFirst() = runBlocking {
        val repo = CalendarRepository(app)
        val w = repo.writableCalendars()
        assertEquals(1L, repo.pickTarget(w, 1L)?.id)
        assertEquals(2L, repo.pickTarget(w, 99L)?.id)
        assertEquals(2L, repo.pickTarget(w, null)?.id)
        assertNull(repo.pickTarget(emptyList(), 1L))
    }

    @Test fun oneQueryFiltersHiddenCancelledAndDeclined() = runBlocking {
        CalendarPrefs.of(app).setCalendarShown(2L, false)
        val events = CalendarRepository(app).eventsBetween(LocalDate.now(), LocalDate.now())
        assertEquals(1, events[LocalDate.now()].orEmpty().size)
        val sel = TwoAccountsProvider.lastInstanceSelection.orEmpty()
        assertTrue(sel, "NOT IN (2)" in sel)
        assertTrue(sel, "eventStatus != 2" in sel && "selfAttendeeStatus != 2" in sel)
        assertTrue(sel, "holiday@group.v.calendar.google.com" in sel)
        CalendarPrefs.of(app).setCalendarShown(2L, true)
    }

    @Test fun writePermissionIsReadFromTheSystem() {
        val repo = CalendarRepository(app)
        assertTrue(repo.canWrite())
        shadowOf(app).denyPermissions(Manifest.permission.WRITE_CALENDAR)
        assertTrue(repo.canRead()); assertFalse(repo.canWrite())
    }

    @Test fun rescheduleCallbackRunsEvenWithoutAlarms() {
        var done = false
        NoAlarmScheduler.rescheduleAll { done = true }
        assertTrue(done)
    }
}
