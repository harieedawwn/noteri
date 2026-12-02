package vn.noteri.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.noteri.AppContainer
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.CalendarInfo
import vn.noteri.core.data.today.CalendarPrefs
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.data.today.Todo
import java.time.LocalDate
import java.time.YearMonth

/** Deleted to-do the user can still bring back. */
data class DeletedTodo(val todo: Todo)

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(private val c: AppContainer) : ViewModel() {
    private val repo = c.today
    private val prefs = CalendarPrefs(c.context)
    val today: LocalDate get() = LocalDate.now()

    val mode = MutableStateFlow(CalMode.entries.firstOrNull { it.name == prefs.mode.value } ?: CalMode.MONTH)
    val anchor = MutableStateFlow(LocalDate.now())
    val compact: StateFlow<Boolean> = prefs.compactMonth
    val undo = MutableStateFlow<DeletedTodo?>(null)
    val calendarGranted = MutableStateFlow(c.calendar.canRead())
    val permissionDenials = MutableStateFlow(0)
    private val refresh = MutableStateFlow(0)

    val monday: StateFlow<Boolean> = c.settings.flow.map { it.weekStartsMonday }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), true)
    val defaultReminder: StateFlow<Int> = c.settings.flow.map { it.defaultReminderMin }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), 10)
    val todos: StateFlow<List<Todo>> = repo.todos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())
    val timetable: StateFlow<List<TimetableSlot>> = repo.timetable.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())
    val marks: StateFlow<Map<String, DayMark>> =
        repo.marks(LocalDate.now().minusDays(RANGE_DAYS), LocalDate.now().plusDays(RANGE_DAYS)).map { l -> l.associateBy { it.date } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyMap())

    /** Events for the month of [anchor] plus one month either side, so swiping to a neighbour period is instant. */
    val events: StateFlow<Map<LocalDate, List<AgendaItem>>> =
        combine(anchor.map { YearMonth.from(it) }.distinctUntilChanged(), calendarGranted, refresh) { ym, g, _ -> ym to g }
            .flatMapLatest { (ym, g) ->
                flow { emit(if (g) c.calendar.eventsBetween(ym.minusMonths(1).atDay(1), ym.plusMonths(1).atEndOfMonth()) else emptyMap()) }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyMap())

    fun setMode(m: CalMode) { mode.value = m; prefs.setMode(m.name) }
    fun select(d: LocalDate) { anchor.value = d }
    fun goToday() { anchor.value = LocalDate.now() }
    fun shift(delta: Int) { anchor.value = shiftPeriod(mode.value, anchor.value, delta) }
    fun setCompact(v: Boolean) = prefs.setCompact(v)

    fun onResume() { calendarGranted.value = c.calendar.canRead(); refresh.value++ }
    fun onPermissionResult(granted: Boolean) {
        calendarGranted.value = c.calendar.canRead()
        if (!granted) permissionDenials.value++
    }

    fun setMark(d: LocalDate, color: Int?, note: String?, important: Boolean) = viewModelScope.launch { repo.setMark(d, color, note, important) }
    fun addTodo(text: String, d: LocalDate?, time: Int?, reminder: Int?) = viewModelScope.launch { repo.addTodo(text, d, time, reminder) }
    fun setDone(id: Long, done: Boolean) = viewModelScope.launch { repo.setDone(id, done) }
    fun deleteTodo(t: Todo) { undo.value = DeletedTodo(t); viewModelScope.launch { repo.deleteTodo(t.id) } }
    fun undoDelete() { undo.value?.let { u -> viewModelScope.launch { repo.restoreTodo(u.todo) } }; undo.value = null }
    fun clearUndo() { undo.value = null }
    fun saveSlot(s: TimetableSlot) = viewModelScope.launch { repo.saveSlot(s) }
    fun deleteSlot(id: Long) = viewModelScope.launch { repo.deleteSlot(id) }

    suspend fun calendars(): List<CalendarInfo> = c.calendar.writableCalendars()
    fun eventUri(id: Long) = c.calendar.eventUri(id)
    fun targetCalendar(): Long? = prefs.targetCalendar.value

    fun addEvent(cal: Long, title: String, d: LocalDate, start: Int?, duration: Int, reminder: Int? = null) = viewModelScope.launch {
        prefs.setTarget(cal)
        c.calendar.addEvent(cal, title, d, start, duration, reminderMinutes = reminder); refresh.value++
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
        val cal = writable.firstOrNull { it.id == prefs.targetCalendar.value } ?: writable.firstOrNull()
        if (cal != null) {
            c.calendar.addEvent(cal.id, title, day, if (p.allDay) null else p.time, EVENT_MIN, reminderMinutes = reminder)
            refresh.value++
        } else repo.addTodo(title, day, if (p.allDay) null else p.time, reminder)
        if (p.important) repo.setMark(day, marks.value[day.toString()]?.color, marks.value[day.toString()]?.note, true)
    }

    companion object {
        private const val STOP_MS = 5_000L
        private const val RANGE_DAYS = 800L
        private const val EVENT_MIN = 60
        fun factory(c: AppContainer) = viewModelFactory { initializer { CalendarViewModel(c) } }
    }
}
