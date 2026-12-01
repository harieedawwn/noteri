package vn.noteri.feature.today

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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import vn.noteri.AppContainer
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.CalendarInfo
import vn.noteri.core.data.today.CardType
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.TodayCard
import vn.noteri.core.data.today.Todo
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import java.time.LocalDate

/** Deleted to-do the user can still bring back. */
data class DeletedTodo(val todo: Todo)

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(private val c: AppContainer) : ViewModel() {
    private val repo = c.today
    val today: LocalDate get() = LocalDate.now()

    val selected = MutableStateFlow(LocalDate.now())
    val editing = MutableStateFlow(false)
    val undo = MutableStateFlow<DeletedTodo?>(null)
    val calendarGranted = MutableStateFlow(c.calendar.canRead())
    val permissionDenials = MutableStateFlow(0)
    private val refresh = MutableStateFlow(0)

    val cards: StateFlow<List<TodayCard>> = repo.cards.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())
    val todos: StateFlow<List<Todo>> = repo.todos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())
    val marks: StateFlow<Map<String, DayMark>> =
        repo.marks(LocalDate.now().minusDays(RANGE_DAYS), LocalDate.now().plusDays(RANGE_DAYS)).map { l -> l.associateBy { it.date } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyMap())
    val agenda: StateFlow<List<AgendaItem>> = combine(selected, calendarGranted, refresh) { d, g, _ -> d to g }
        .flatMapLatest { (d, g) -> kotlinx.coroutines.flow.flow { emit(if (g) c.calendar.eventsOn(d) else emptyList()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())
    val weekMonday: StateFlow<Boolean> = c.settings.flow.map { it.weekStartsMonday }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), true)
    val defaultReminder: StateFlow<Int> = c.settings.flow.map { it.defaultReminderMin }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), 10)
    val docs: StateFlow<List<Doc>> = c.library.docs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), emptyList())

    init { viewModelScope.launch { repo.ensureDefaultCards() } }

    fun select(d: LocalDate) { selected.value = d }
    fun onResume() { calendarGranted.value = c.calendar.canRead(); refresh.value++ }
    fun onPermissionResult(granted: Boolean) {
        calendarGranted.value = c.calendar.canRead()
        if (!granted) permissionDenials.value++
    }

    fun setMark(d: LocalDate, color: Int?, note: String?) = viewModelScope.launch { repo.setMark(d, color, note) }
    fun addTodo(text: String, d: LocalDate?, time: Int?, reminder: Int?) = viewModelScope.launch { repo.addTodo(text, d, time, reminder) }
    fun setDone(id: Long, done: Boolean) = viewModelScope.launch { repo.setDone(id, done) }
    fun deleteTodo(t: Todo) { undo.value = DeletedTodo(t); viewModelScope.launch { repo.deleteTodo(t.id) } }
    fun undoDelete() { undo.value?.let { u -> viewModelScope.launch { repo.restoreTodo(u.todo) } }; undo.value = null }
    fun clearUndo() { undo.value = null }

    fun addCard(t: CardType) = viewModelScope.launch {
        val date = if (t == CardType.COUNTDOWN) LocalDate.now().plusDays(DEFAULT_COUNTDOWN_DAYS) else null
        repo.addCard(t, date = date, after = cards.value)
    }
    fun updateCard(card: TodayCard) = viewModelScope.launch { repo.updateCard(card) }
    fun removeCard(id: String) = viewModelScope.launch { repo.removeCard(id) }
    fun moveCard(id: String, dir: Int) = viewModelScope.launch { repo.saveOrder(moveCard(cards.value, id, dir)) }
    fun moveCardBy(id: String, steps: Int) { if (steps != 0) viewModelScope.launch { repo.saveOrder(moveCardBy(cards.value, id, steps)) } }

    /** Opens (creating on first use) the handwritten NOTE doc behind a quick-note card. */
    fun openHandwriting(card: TodayCard, open: (String) -> Unit) = viewModelScope.launch {
        val existing = card.docId?.let { c.library.getDoc(it) }
        val id = existing?.id ?: c.library.createDoc(DocKind.NOTE, "", Paper(size = PaperSize.SQUARE, colorIndex = NOTE_COLOR)).id
        if (existing == null) repo.updateCard(card.copy(docId = id))
        open(id)
    }

    suspend fun calendars(): List<CalendarInfo> = c.calendar.writableCalendars()
    fun addEvent(cal: Long, title: String, d: LocalDate, start: Int?, duration: Int) = viewModelScope.launch {
        c.calendar.addEvent(cal, title, d, start, duration); refresh.value++
    }
    fun eventUri(id: Long) = c.calendar.eventUri(id)

    companion object {
        private const val NOTE_COLOR = 5 // same pale-yellow paper as notes made from the library
        private const val STOP_MS = 5_000L
        private const val RANGE_DAYS = 800L
        private const val DEFAULT_COUNTDOWN_DAYS = 30L
        fun factory(c: AppContainer) = viewModelFactory { initializer { TodayViewModel(c) } }
    }
}
