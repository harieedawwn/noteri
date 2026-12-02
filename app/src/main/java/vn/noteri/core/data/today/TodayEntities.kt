package vn.noteri.core.data.today

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** A user-coloured day with an optional note. [date] is ISO yyyy-MM-dd. [color] indexes DayColors. [important] adds a countdown. */
@Entity(tableName = "day_marks")
data class DayMark(
    @PrimaryKey val date: String,
    val color: Int?,
    val note: String?,
    @ColumnInfo(defaultValue = "0") val important: Boolean = false,
)

/** One weekly timetable block (Thời khoá biểu). [weekday] is 1 = Monday … 7 = Sunday; [start]/[end] are minutes since midnight. */
@Entity(tableName = "timetable_slots")
data class TimetableSlot(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val weekday: Int,
    val start: Int,
    val end: Int,
    val subject: String,
    val room: String?,
    val colorIndex: Int,
)

/** A to-do. [time] = minutes since midnight, [reminderMinutes] = how long before [time] to notify (0 = at time). */
@Entity(tableName = "todos")
data class Todo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String?,
    val time: Int?,
    val reminderMinutes: Int?,
    val text: String,
    val done: Boolean = false,
    val sort: Long = 0,
)

/** One Hôm nay card. [type] is a [CardType] name; [text]/[date] hold per-card config (quick note, countdown). */
@Entity(tableName = "today_cards")
data class TodayCard(
    @PrimaryKey val id: String,
    val type: String,
    val sort: Long,
    val text: String = "",
    val date: String? = null,
    /** Handwritten quick note: id of the NOTE doc holding the ink (null until first opened). */
    val docId: String? = null,
)

enum class CardType(val fullWidth: Boolean, val unique: Boolean) {
    AGENDA(true, true), TODO(true, true), MONTH(true, true),
    QUICK_NOTE(false, false), COUNTDOWN(false, false), RECENT(false, true),
}

fun TodayCard.cardType(): CardType? = CardType.entries.firstOrNull { it.name == type }
