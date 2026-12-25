package vn.noteri

import android.Manifest
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import vn.noteri.feature.calendar.CalMode
import vn.noteri.feature.calendar.CalendarViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** One device event; [access] 700 = owner, 200 = read only. */
data class FakeEvent(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean = false, val rrule: String? = null, val access: Int = 700, val color: Int = 0xFF3E8E8A.toInt())

/** A device calendar that can be written to, answering only for the asked time range like the real one. */
class EditableCalendarProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor {
        val c = MatrixCursor(p ?: emptyArray())
        if (!uri.toString().contains("instances")) return c
        val (from, to) = uri.pathSegments.takeLast(2).map { it.toLong() }
        for (e in events) if (e.begin < to && e.end > from) c.addRow(p!!.map<String, Any?> { col ->
            when (col) {
                "event_id" -> e.id; "title" -> e.title; "begin" -> e.begin; "end" -> e.end; "allDay" -> if (e.allDay) 1 else 0
                "calendar_color" -> e.color; "rrule" -> e.rrule; "calendar_access_level" -> e.access; "calendar_displayName" -> "Lịch lớp"
                else -> null
            }
        }.toTypedArray<Any?>())
        return c
    }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, v: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int { val id = ContentUris.parseId(uri); return if (events.removeAll { it.id == id }) 1 else 0 }
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?): Int {
        val i = events.indexOfFirst { it.id == ContentUris.parseId(uri) }
        if (i < 0 || v == null) return 0
        events[i] = events[i].copy(begin = v.getAsLong("dtstart"), end = v.getAsLong("dtend"), title = v.getAsString("title") ?: events[i].title)
        return 1
    }
    companion object { val events = java.util.concurrent.CopyOnWriteArrayList<FakeEvent>() }
}

/** Wednesday 16 December 2026, 10:00: mid-month, mid-week. */
val P37_TODAY: LocalDate = LocalDate.of(2026, 12, 16)

fun millis(d: LocalDate, h: Int, m: Int = 0): Long = d.atTime(h, m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun p37ViewModel(mode: CalMode, compact: Boolean = false, now: () -> LocalDateTime = { P37_TODAY.atTime(10, 0) }): CalendarViewModel {
    val app = ApplicationProvider.getApplicationContext<App>()
    shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
    Robolectric.setupContentProvider(EditableCalendarProvider::class.java, "com.android.calendar")
    return CalendarViewModel(app.container, now).also { it.setMode(mode); it.setCompact(compact) }
}
