package vn.noteri.core.data.today

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

private typealias K = CalendarContract.Calendars

data class CalendarInfo(
    val id: Long, val name: String, val color: Int,
    val account: String = "", val accountType: String = "", val primary: Boolean = false, val writable: Boolean = true,
)

/** Chips show the account only when two calendars share a name (e.g. two "Events"). */
fun List<CalendarInfo>.label(c: CalendarInfo): String =
    if (c.account.isNotBlank() && count { it.name == c.name } > 1) "${c.name} (${c.account})" else c.name

/** Reads/writes the device calendar (which syncs with Google). All queries run off the main thread. */
class CalendarRepository(private val context: Context) {
    fun canRead() = granted(Manifest.permission.READ_CALENDAR)
    fun canWrite() = canRead() && granted(Manifest.permission.WRITE_CALENDAR)
    private fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    suspend fun eventsOn(day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<AgendaItem> =
        eventsBetween(day, day, zone)[day].orEmpty()

    /** Events grouped per local day for [from]..[to] inclusive (one provider query). */
    suspend fun eventsBetween(from: LocalDate, to: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Map<LocalDate, List<AgendaItem>> = withContext(Dispatchers.IO) {
        if (!canRead()) return@withContext emptyMap()
        val (b, e) = queryRangeWindow(from, to, zone)
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().let {
            ContentUris.appendId(it, b); ContentUris.appendId(it, e); it.build()
        }
        val rows = ArrayList<InstanceRow>()
        val hidden = CalendarPrefs.of(context).hiddenCalendars.value
        val notHidden = if (hidden.isEmpty()) "" else " AND ${CalendarContract.Instances.CALENDAR_ID} NOT IN (${hidden.joinToString(",")})"
        fun read(selection: String?, columns: Array<String>) = runCatching {
            rows.clear()
            context.contentResolver.query(uri, columns, selection, null, null)?.use { c -> while (c.moveToNext()) rows += c.instance() }
        }.isSuccess
        fun read(selection: String?) = read(selection, PROJECTION + EDIT_COLUMNS) || read(selection, PROJECTION)
        // Hidden calendars, holiday calendars, cancelled and declined events never show (P26: the user cannot delete
        // Google's holiday calendar, only hide it). A provider that rejects some columns gets the simpler filter, never "everything".
        if (!read(VISIBLE_NO_HOLIDAYS + ACTIVE + notHidden)) read(VISIBLE_NO_HOLIDAYS + notHidden) || read("${CalendarContract.Instances.VISIBLE} = 1$notHidden")
        groupByDay(rows.map { it.toItem() }, from, to, zone)
    }

    /** Every device calendar with its account (holiday calendars left out), for Cài đặt → Lịch. Primary first, then by account. */
    suspend fun allCalendars(): List<CalendarInfo> = withContext(Dispatchers.IO) {
        if (!canRead()) return@withContext emptyList()
        val out = ArrayList<CalendarInfo>()
        runCatching {
            context.contentResolver.query(
                K.CONTENT_URI, arrayOf(K._ID, K.CALENDAR_DISPLAY_NAME, K.CALENDAR_COLOR, K.ACCOUNT_NAME, K.ACCOUNT_TYPE, K.IS_PRIMARY, K.CALENDAR_ACCESS_LEVEL, K.OWNER_ACCOUNT),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    if (c.getString(7)?.endsWith("#holiday@group.v.calendar.google.com") == true) continue
                    out += CalendarInfo(
                        c.getLong(0), c.getString(1).orEmpty(), c.getInt(2), c.getString(3).orEmpty(), c.getString(4).orEmpty(),
                        c.getInt(5) == 1, c.getInt(6) >= K.CAL_ACCESS_CONTRIBUTOR,
                    )
                }
            }
        }
        out.sortedWith(compareBy({ it.account }, { !it.primary }, { it.name }))
    }

    suspend fun writableCalendars(): List<CalendarInfo> = allCalendars().filter { it.writable }

    /** Calendar new events go to: the saved choice if still writable, else a primary one, else the first. */
    fun pickTarget(list: List<CalendarInfo>, saved: Long?): CalendarInfo? =
        list.firstOrNull { it.id == saved } ?: list.firstOrNull { it.primary } ?: list.firstOrNull()

    /** Inserts an event; [allDay] events use UTC midnight bounds as the provider requires. Returns the event id or null. */
    suspend fun addEvent(calendarId: Long, title: String, day: LocalDate, startMinutes: Int?, durationMinutes: Int, zone: ZoneId = ZoneId.systemDefault(), reminderMinutes: Int? = null): Long? =
        withContext(Dispatchers.IO) {
            if (!canWrite()) return@withContext null
            val v = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, title)
                if (startMinutes == null) {
                    val s = day.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
                    put(CalendarContract.Events.DTSTART, s); put(CalendarContract.Events.DTEND, s + DAY_MS)
                    put(CalendarContract.Events.ALL_DAY, 1); put(CalendarContract.Events.EVENT_TIMEZONE, "UTC")
                } else {
                    val s = day.atStartOfDay(zone).plusMinutes(startMinutes.toLong()).toInstant().toEpochMilli()
                    put(CalendarContract.Events.DTSTART, s); put(CalendarContract.Events.DTEND, s + durationMinutes * 60_000L)
                    put(CalendarContract.Events.EVENT_TIMEZONE, zone.id.ifBlank { TimeZone.getDefault().id })
                }
            }
            val id = runCatching { context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, v)?.lastPathSegment?.toLongOrNull() }.getOrNull()
            if (id != null && reminderMinutes != null) runCatching {
                val r = ContentValues().apply {
                    put(CalendarContract.Reminders.EVENT_ID, id); put(CalendarContract.Reminders.MINUTES, reminderMinutes)
                    put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                }
                context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, r)
            }
            id
        }

    /** Moves or rewrites one non-recurring event. All-day bounds must already be UTC midnights. False = nothing was written. */
    suspend fun updateEvent(id: Long, begin: Long, end: Long, allDay: Boolean, title: String? = null, zone: ZoneId = ZoneId.systemDefault()): Boolean = withContext(Dispatchers.IO) {
        if (!canWrite()) return@withContext false
        val v = ContentValues().apply {
            put(CalendarContract.Events.DTSTART, begin); put(CalendarContract.Events.DTEND, end)
            put(CalendarContract.Events.ALL_DAY, if (allDay) 1 else 0)
            if (title != null) put(CalendarContract.Events.TITLE, title)
            // A plain move keeps the zone the event was made in; only the edit form can switch between timed and all-day.
            if (title != null || allDay) put(CalendarContract.Events.EVENT_TIMEZONE, if (allDay) "UTC" else zone.id)
        }
        runCatching { context.contentResolver.update(eventUri(id), v, null, null) }.getOrDefault(0) > 0
    }

    suspend fun deleteEvent(id: Long): Boolean = withContext(Dispatchers.IO) {
        canWrite() && runCatching { context.contentResolver.delete(eventUri(id), null, null) }.getOrDefault(0) > 0
    }

    fun eventUri(id: Long): Uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id)

    private companion object {
        const val DAY_MS = 86_400_000L
        val VISIBLE_NO_HOLIDAYS = "${CalendarContract.Instances.VISIBLE} = 1 AND (${CalendarContract.Instances.OWNER_ACCOUNT} IS NULL OR " +
            "${CalendarContract.Instances.OWNER_ACCOUNT} NOT LIKE '%#holiday@group.v.calendar.google.com')"
        const val ACTIVE = " AND (${CalendarContract.Instances.STATUS} IS NULL OR ${CalendarContract.Instances.STATUS} != ${CalendarContract.Events.STATUS_CANCELED})" +
            " AND (${CalendarContract.Instances.SELF_ATTENDEE_STATUS} IS NULL OR ${CalendarContract.Instances.SELF_ATTENDEE_STATUS} != ${CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED})"
        val PROJECTION = arrayOf(
            CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.CALENDAR_COLOR, CalendarContract.Instances.RRULE,
        )
        /** What decides whether an event may be dragged or edited; read separately because some providers lack them. */
        val EDIT_COLUMNS = arrayOf(
            CalendarContract.Instances.CALENDAR_ACCESS_LEVEL, CalendarContract.Instances.CALENDAR_DISPLAY_NAME, CalendarContract.Instances.RDATE,
            CalendarContract.Instances.IS_ORGANIZER, CalendarContract.Instances.GUESTS_CAN_MODIFY,
        )

        fun Cursor.instance(): InstanceRow {
            fun at(name: String) = getColumnIndex(name).takeIf { it >= 0 && !isNull(it) }
            val access = at(CalendarContract.Instances.CALENDAR_ACCESS_LEVEL)?.let(::getInt) ?: 0
            val mine = at(CalendarContract.Instances.IS_ORGANIZER)?.let(::getInt) != 0 || at(CalendarContract.Instances.GUESTS_CAN_MODIFY)?.let(::getInt) == 1
            val repeats = getString(7) ?: at(CalendarContract.Instances.RDATE)?.let(::getString)
            return InstanceRow(
                getLong(0), getString(1), getLong(2), getLong(3), getInt(4) == 1, getString(5), getInt(6), repeats,
                writable = access >= K.CAL_ACCESS_CONTRIBUTOR && mine,
                calendar = at(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)?.let(::getString).orEmpty(),
            )
        }
    }
}
