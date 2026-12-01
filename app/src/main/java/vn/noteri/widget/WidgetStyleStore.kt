package vn.noteri.widget

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.widgetStore by preferencesDataStore("widgets")

/** Style and month offset per appWidgetId. */
class WidgetStyleStore(private val context: Context) {
    private fun key(id: Int) = stringPreferencesKey("style_$id")
    private fun monthKey(id: Int) = intPreferencesKey("month_$id")

    fun flow(id: Int): Flow<WidgetStyle> = context.widgetStore.data.map { WidgetStyle.decode(it[key(id)]) }
    suspend fun get(id: Int): WidgetStyle = flow(id).first()
    suspend fun has(id: Int): Boolean = context.widgetStore.data.first().contains(key(id))
    suspend fun set(id: Int, s: WidgetStyle) { context.widgetStore.edit { it[key(id)] = WidgetStyle.encode(s) } }

    /** Months shown away from the current one by the month widget's ‹ › buttons. */
    suspend fun monthOffset(id: Int): Int = context.widgetStore.data.first()[monthKey(id)] ?: 0
    suspend fun setMonthOffset(id: Int, v: Int) { context.widgetStore.edit { it[monthKey(id)] = v.coerceIn(-120, 120) } }

    /** Content picked before the widget exists ("Ghim ra màn hình chính"): applied by the config screen of the next widget of [kind]. */
    suspend fun setPending(kind: String, contentId: String, page: Int = 0) { context.widgetStore.edit { it[stringPreferencesKey("pending_$kind")] = "$page|$contentId" } }
    suspend fun takePending(kind: String): Pair<String, Int>? {
        val k = stringPreferencesKey("pending_$kind")
        val v = context.widgetStore.data.first()[k] ?: return null
        context.widgetStore.edit { it.remove(k) }
        val i = v.indexOf('|')
        return if (i < 0) null else v.substring(i + 1) to (v.substring(0, i).toIntOrNull() ?: 0)
    }

    suspend fun delete(id: Int) { context.widgetStore.edit { it.remove(key(id)); it.remove(monthKey(id)) } }
}
