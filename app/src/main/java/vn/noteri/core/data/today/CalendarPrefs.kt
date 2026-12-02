package vn.noteri.core.data.today

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small remembered choices of the Lịch tab (month style, last view, calendar events are written to). */
class CalendarPrefs(context: Context) {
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

    fun setCompact(v: Boolean) { sp.edit().putBoolean(COMPACT, v).apply(); _compact.value = v }
    fun setMode(v: String) { sp.edit().putString(MODE, v).apply(); _mode.value = v }
    fun setTarget(id: Long) { sp.edit().putLong(TARGET, id).apply(); _target.value = id }

    private companion object { const val COMPACT = "compact"; const val MODE = "mode"; const val TARGET = "target" }
}
