package vn.noteri.feature.calendar

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vn.noteri.AppContainer
import vn.noteri.R
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.CalendarInfo
import vn.noteri.core.data.today.CalendarPrefs
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.data.today.Todo
import vn.noteri.feature.calendar.drag.DragItem
import vn.noteri.feature.calendar.drag.Landing
import vn.noteri.feature.calendar.drag.moved
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

/** The last change the user can still take back. */
sealed interface CalUndo {
    data class DeletedTodo(val todo: Todo) : CalUndo
    /** Already gone from the screen; the device calendar only hears about it when the undo time is over. */
    data class DeletedEvent(val event: AgendaItem) : CalUndo
    data class MovedTodo(val before: Todo, val after: Todo) : CalUndo
    data class MovedEvent(val before: AgendaItem, val after: AgendaItem) : CalUndo
}

/** What the app itself stores for the calendar, read together so the first frame already has all of it. */
@Immutable
data class LocalCal(val monday: Boolean, val marks: Map<String, DayMark>, val todos: List<Todo>, val timetable: List<TimetableSlot>)

class CalendarViewModel(private val c: AppContainer, private val clock: () -> LocalDateTime = LocalDateTime::now) : ViewModel() {
    private val repo = c.today
    private val prefs = CalendarPrefs.of(c.context)
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val _today = MutableStateFlow(clock().toLocalDate())
    val today: StateFlow<LocalDate> = _today.asStateFlow()

    val mode = MutableStateFlow(CalMode.entries.firstOrNull { it.name == prefs.mode.value } ?: CalMode.MONTH)
    val anchor = MutableStateFlow(_today.value)
    val compact: StateFlow<Boolean> = prefs.compactMonth
    private val _undo = MutableStateFlow<CalUndo?>(null)
    val undo: StateFlow<CalUndo?> = _undo.asStateFlow()
    val calendarGranted = MutableStateFlow(c.calendar.canRead())
    val canWrite = MutableStateFlow(c.calendar.canWrite())
    /** One-line message (string id; null = nothing to show). */
    val message = MutableStateFlow<Int?>(null)
    val permissionDenials = MutableStateFlow(0)
    private val refresh = MutableStateFlow(0)

    val monday: StateFlow<Boolean> = c.settings.flow.map { it.weekStartsMonday }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), c.settings.last?.weekStartsMonday ?: true)
    val defaultReminder: StateFlow<Int> = c.settings.flow.map { it.defaultReminderMin }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), c.settings.last?.defaultReminderMin ?: DEFAULT_REMINDER)
    val timetable: StateFlow<List<TimetableSlot>> = repo.timetable.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    /** Null until the database has answered once; the calendar draws nothing before that instead of filling in piece by piece. */
    val local: StateFlow<LocalCal?> = combine(
        c.settings.flow.map { it.weekStartsMonday }.distinctUntilChanged(), repo.allMarks, repo.todos, repo.timetable,
    ) { m, marks, todos, slots -> LocalCal(m, marks.associateBy { it.date }, todos, slots) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    private val months = EventMonths { from, to -> c.calendar.eventsBetween(from, to) }
    private val deleting = MutableStateFlow<Set<Long>>(emptySet())
    val events: StateFlow<Map<LocalDate, List<AgendaItem>>> = combine(months.events, deleting) { all, gone ->
        if (gone.isEmpty()) all else all.mapValues { (_, l) -> l.filterNot { it.eventId in gone } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyMap())

    init {
        viewModelScope.launch {
            var seen: Any? = null
            combine(anchor.map { YearMonth.from(it) }.distinctUntilChanged(), calendarGranted, refresh, prefs.hiddenCalendars) { ym, g, r, h -> ym to Triple(g, r, h) }
                .collectLatest { (ym, source) ->
                    val changed = source != seen
                    seen = source
                    if (!source.first) months.clear() else if (changed) months.refresh(ym) else months.show(ym)
                }
        }
        viewModelScope.launch {
            while (true) {
                val now = clock()
                delay(Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMillis() + MIDNIGHT_SLACK_MS)
                rollOver()
            }
        }
    }

    /** Midnight passed (or the app came back on another day). A selection that sat on "today" moves along. */
    fun rollOver() {
        val now = clock().toLocalDate()
        val before = _today.value
        if (now == before) return
        if (anchor.value == before) anchor.value = now
        _today.value = now
    }

    fun setMode(m: CalMode) { mode.value = m; prefs.setMode(m.name) }
    fun select(d: LocalDate) { anchor.value = d }
    fun goToday() { rollOver(); anchor.value = _today.value }
    fun shift(delta: Int) { anchor.value = shiftPeriod(mode.value, anchor.value, delta) }
    fun setCompact(v: Boolean) = prefs.setCompact(v)

    fun onResume() { rollOver(); calendarGranted.value = c.calendar.canRead(); canWrite.value = c.calendar.canWrite(); refresh.value++ }
    fun onStop() { if (_undo.value is CalUndo.DeletedEvent) setUndo(null) }
    fun onPermissionResult(granted: Boolean) {
        calendarGranted.value = c.calendar.canRead(); canWrite.value = c.calendar.canWrite()
        if (!granted) permissionDenials.value++
    }

    fun setMark(d: LocalDate, color: Int?, note: String?, important: Boolean) = viewModelScope.launch { repo.setMark(d, color, note, important) }
    fun addTodo(text: String, d: LocalDate?, time: Int?, reminder: Int?) = viewModelScope.launch { repo.addTodo(text, d, time, reminder) }
    fun setDone(id: Long, done: Boolean) = viewModelScope.launch { repo.setDone(id, done) }
    fun saveTodo(t: Todo) = viewModelScope.launch { repo.updateTodo(t) }
    fun deleteTodo(t: Todo) { setUndo(CalUndo.DeletedTodo(t)); viewModelScope.launch { repo.deleteTodo(t.id) } }
    fun saveSlot(s: TimetableSlot) = viewModelScope.launch { repo.saveSlot(s) }
    fun deleteSlot(id: Long) = viewModelScope.launch { repo.deleteSlot(id) }

    /** An item was dropped on [to]. Landing where it started changes nothing. */
    fun move(item: DragItem, to: Landing) {
        when (item) {
            is DragItem.OfTodo -> {
                val after = moved(item.todo, to)
                if (after == item.todo) return
                setUndo(CalUndo.MovedTodo(item.todo, after)); saveTodo(after)
            }
            is DragItem.OfEvent -> {
                val after = moved(item, to)
                if (after == item.event) return
                setUndo(CalUndo.MovedEvent(item.event, after)); writeEvent(item.event, after)
            }
        }
    }

    /** Shows the event in its new place at once, then writes it; a refused write puts it back and says so. */
    private fun writeEvent(before: AgendaItem, after: AgendaItem, title: String? = null) {
        months.replace(before, after, zone)
        viewModelScope.launch {
            if (!c.calendar.updateEvent(after.eventId, after.begin, after.end, after.allDay, title, zone)) {
                message.value = R.string.cal_event_failed
                if ((_undo.value as? CalUndo.MovedEvent)?.after == after) _undo.value = null
            }
            months.refresh(YearMonth.from(anchor.value))
        }
    }

    fun editEvent(e: AgendaItem, title: String, day: LocalDate, start: Int?, duration: Int) {
        val begin = if (start == null) day.atStartOfDay(ZoneOffset.UTC) else day.atStartOfDay().plusMinutes(start.toLong()).atZone(zone)
        // An all-day event keeps its length in days; one that just became all-day covers its day.
        val end = if (start != null) begin.plusMinutes(duration.toLong())
        else if (e.allDay) begin.plus(Duration.ofMillis(e.end - e.begin)) else begin.plusDays(1)
        writeEvent(e, e.copy(title = title, begin = begin.toInstant().toEpochMilli(), end = end.toInstant().toEpochMilli(), allDay = start == null), title)
    }

    fun deleteEvent(e: AgendaItem) { setUndo(CalUndo.DeletedEvent(e)); deleting.update { it + e.eventId } }

    fun undoLast() {
        val u = _undo.value ?: return
        _undo.value = null
        when (u) {
            is CalUndo.DeletedTodo -> viewModelScope.launch { repo.restoreTodo(u.todo) }
            is CalUndo.MovedTodo -> saveTodo(u.before)
            is CalUndo.DeletedEvent -> deleting.update { it - u.event.eventId }
            is CalUndo.MovedEvent -> writeEvent(u.after, u.before)
        }
    }
    fun clearUndo() = setUndo(null)

    /** Replacing or dropping an undo makes a pending event deletion final. */
    private fun setUndo(next: CalUndo?) {
        val last = _undo.value
        _undo.value = next
        if (last is CalUndo.DeletedEvent) c.appScope.launch {
            if (!c.calendar.deleteEvent(last.event.eventId)) message.value = R.string.cal_event_failed
            months.refresh(YearMonth.from(anchor.value))
            deleting.update { it - last.event.eventId }
        }
    }

    override fun onCleared() = setUndo(null)

    suspend fun calendars(): List<CalendarInfo> = c.calendar.writableCalendars().filter { it.id !in prefs.hiddenCalendars.value || it.id == prefs.targetCalendar.value }
    fun eventUri(id: Long) = c.calendar.eventUri(id)
    fun targetCalendar(): Long? = prefs.targetCalendar.value
    fun clearMessage() { message.value = null }

    /** The "account chip" of the Lịch header: all calendars, which are shown, and which one receives new events. */
    val hiddenCalendars: StateFlow<Set<Long>> = prefs.hiddenCalendars
    val target: StateFlow<Long?> = prefs.targetCalendar
    suspend fun allCalendars(): List<CalendarInfo> = c.calendar.allCalendars()
    fun setShown(id: Long, shown: Boolean) = prefs.setCalendarShown(id, shown)
    fun setTarget(id: Long) = prefs.setTarget(id)

    fun addEvent(cal: Long, title: String, d: LocalDate, start: Int?, duration: Int, reminder: Int? = defaultReminder.value.takeIf { start != null }) = viewModelScope.launch {
        prefs.setTarget(cal)
        val id = c.calendar.addEvent(cal, title, d, start, duration, reminderMinutes = reminder)
        if (id == null) message.value = R.string.cal_event_failed
        refresh.value++
    }

    /**
     * Saves what the quick-add field understood: a timed or all-day entry becomes an event in the chosen Google calendar
     * (when there is one to write to), everything else a to-do; "quan trọng" also flags the day.
     */
    fun quickAdd(p: ParsedEntry, fallbackDay: LocalDate) = viewModelScope.launch {
        val day = p.date ?: fallbackDay
        val title = p.title.ifBlank { return@launch }
        val reminder = p.reminderMinutes ?: if (p.time != null) defaultReminder.value else null
        val writable = if (c.calendar.canWrite() && (p.time != null || p.allDay)) c.calendar.writableCalendars() else emptyList()
        val cal = c.calendar.pickTarget(writable, prefs.targetCalendar.value)
        if (cal != null) {
            val id = c.calendar.addEvent(cal.id, title, day, if (p.allDay) null else p.time, EVENT_MIN, reminderMinutes = reminder)
            if (id == null) message.value = R.string.cal_event_failed
            refresh.value++
        } else repo.addTodo(title, day, if (p.allDay) null else p.time, reminder)
        if (p.important) local.value?.marks?.get(day.toString()).let { repo.setMark(day, it?.color, it?.note, true) }
    }

    companion object {
        private const val STOP_MS = 5_000L
        private const val MIDNIGHT_SLACK_MS = 500L
        private const val EVENT_MIN = 60
        private const val DEFAULT_REMINDER = 10
        fun factory(c: AppContainer) = viewModelFactory { initializer { CalendarViewModel(c) } }
    }
}
