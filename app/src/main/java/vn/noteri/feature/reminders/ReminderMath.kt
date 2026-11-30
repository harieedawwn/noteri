package vn.noteri.feature.reminders

import vn.noteri.core.data.today.Todo
import java.time.LocalDate
import java.time.ZoneId

/** Pure scheduling math for to-do reminders. */
object ReminderMath {
    const val SNOOZE_MINUTES = 10

    /** Epoch millis when [t] should notify, or null when it has no date/time/reminder or is done. */
    fun triggerAt(t: Todo, zone: ZoneId): Long? {
        val date = t.date ?: return null
        val time = t.time ?: return null
        val offset = t.reminderMinutes ?: return null
        if (t.done) return null
        val day = runCatching { LocalDate.parse(date) }.getOrNull() ?: return null
        return day.atStartOfDay(zone).plusMinutes((time - offset).toLong()).toInstant().toEpochMilli()
    }

    /** Alarms still in the future, soonest first. */
    fun pending(todos: List<Todo>, now: Long, zone: ZoneId): List<Pair<Todo, Long>> =
        todos.mapNotNull { t -> triggerAt(t, zone)?.takeIf { it > now }?.let { t to it } }.sortedBy { it.second }

    fun snoozeAt(now: Long) = now + SNOOZE_MINUTES * 60_000L
}
