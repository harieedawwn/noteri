package vn.noteri.core.data.today

import kotlinx.coroutines.flow.Flow
import vn.noteri.core.data.db.AppDatabase
import java.time.LocalDate
import java.util.UUID

/** Room-backed Hôm nay data: day marks, to-dos, card layout. [onTodosChanged] re-plans reminders. */
class TodayRepository(private val db: AppDatabase, private val onTodosChanged: () -> Unit = {}) {
    val todos: Flow<List<Todo>> = db.todos().observeAll()
    val cards: Flow<List<TodayCard>> = db.todayCards().observeAll()
    fun marks(from: LocalDate, to: LocalDate): Flow<List<DayMark>> = db.dayMarks().observeRange(from.toString(), to.toString())

    /** Every mark: rows are user-made and few, and the calendar can be swiped to any year. */
    val allMarks: Flow<List<DayMark>> = db.dayMarks().observeRange("0000-01-01", "9999-12-31")

    val timetable: Flow<List<TimetableSlot>> = db.timetable().observeAll()

    suspend fun setMark(date: LocalDate, color: Int?, note: String?, important: Boolean) {
        val n = note?.trim()?.takeIf { it.isNotEmpty() }
        if (color == null && n == null && !important) db.dayMarks().delete(date.toString())
        else db.dayMarks().upsert(DayMark(date.toString(), color, n, important))
        onTodosChanged() // important days have their own 7:00 reminders
    }

    suspend fun saveSlot(s: TimetableSlot) { db.timetable().upsert(s) }
    suspend fun deleteSlot(id: Long) = db.timetable().delete(id)

    suspend fun addTodo(text: String, date: LocalDate?, time: Int?, reminderMinutes: Int?): Long? {
        val t = text.trim()
        if (t.isEmpty()) return null
        val id = db.todos().upsert(Todo(date = date?.toString(), time = time, reminderMinutes = if (time != null) reminderMinutes else null, text = t, sort = db.todos().maxSort() + 1))
        onTodosChanged()
        return id
    }

    suspend fun setDone(id: Long, done: Boolean) {
        db.todos().get(id)?.let { db.todos().upsert(it.copy(done = done)) }
        onTodosChanged()
    }

    suspend fun updateTodo(t: Todo) { db.todos().upsert(t); onTodosChanged() }
    suspend fun deleteTodo(id: Long) { db.todos().delete(id); onTodosChanged() }
    suspend fun restoreTodo(t: Todo) { db.todos().upsert(t); onTodosChanged() }

    /** First run: agenda, to-dos, quick note, recent notebook. */
    suspend fun ensureDefaultCards() {
        if (db.todayCards().count() > 0) return
        db.todayCards().upsertAll(
            listOf(CardType.AGENDA, CardType.TODO, CardType.QUICK_NOTE, CardType.RECENT).mapIndexed { i, t -> TodayCard(t.name.lowercase(), t.name, i.toLong()) },
        )
    }

    /** Adds a card at the end and returns its id. */
    suspend fun addCard(type: CardType, text: String = "", date: LocalDate? = null, after: List<TodayCard>): String {
        val id = if (type.unique) type.name.lowercase() else UUID.randomUUID().toString()
        db.todayCards().upsert(TodayCard(id, type.name, (after.maxOfOrNull { it.sort } ?: 0) + 1, text, date?.toString()))
        return id
    }

    suspend fun updateCard(c: TodayCard) = db.todayCards().upsert(c)
    suspend fun removeCard(id: String) = db.todayCards().delete(id)
    suspend fun saveOrder(ordered: List<TodayCard>) = db.todayCards().upsertAll(ordered.mapIndexed { i, c -> c.copy(sort = i.toLong()) })
}
