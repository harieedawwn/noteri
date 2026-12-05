package vn.noteri.core.data.today

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small remembered choices of the Lịch tab (month style, last view, calendar events are written to). */
class CalendarPrefs private constructor(context: Context) {
    private val sp = context.getSharedPreferences("calendar_prefs", Context.MODE_PRIVATE)
    private val _compact = MutableStateFlow(sp.getBoolean(COMPACT, false))
    private val _mode = MutableStateFlow(sp.getString(MODE, "MONTH") ?: "MONTH")
    private val _target = MutableStateFlow(sp.getLong(TARGET, -1L).takeIf { it >= 0 })

    /** Month style: false = "Đủ" (full grid), true = "Gọn" (dots + agenda). */
    val compactMonth: StateFlow<Boolean> = _compact.asStateFlow()
    /** Last used view name (DAY / WEEK / MONTH). */
    val mode: StateFlow<String> = _mode.asStateFlow()
    /** Device calendar id new events go to (null = first writable). */
    val targetCalendar: StateFlow<Long?> = _target.asStateFlow()

    private val _hidden = MutableStateFlow(sp.getStringSet(HIDDEN, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet())
    /** Device calendar ids the user switched off in Cài đặt → Lịch (new calendars show by default). */
    val hiddenCalendars: StateFlow<Set<Long>> = _hidden.asStateFlow()

    fun setCalendarShown(id: Long, shown: Boolean) {
        val next = if (shown) _hidden.value - id else _hidden.value + id
        sp.edit().putStringSet(HIDDEN, next.map { it.toString() }.toSet()).apply(); _hidden.value = next
    }

    fun setCompact(v: Boolean) { sp.edit().putBoolean(COMPACT, v).apply(); _compact.value = v }
    fun setMode(v: String) { sp.edit().putString(MODE, v).apply(); _mode.value = v }
    fun setTarget(id: Long) { sp.edit().putLong(TARGET, id).apply(); _target.value = id }

    companion object {
        private const val COMPACT = "compact"; private const val MODE = "mode"; private const val TARGET = "target"; private const val HIDDEN = "hidden"
        @Volatile private var instance: CalendarPrefs? = null
        /** One shared instance per process, so Settings and the Lịch tab see each other's changes at once. */
        fun of(context: Context): CalendarPrefs = instance ?: synchronized(this) { instance ?: CalendarPrefs(context.applicationContext).also { instance = it } }
    }
}
