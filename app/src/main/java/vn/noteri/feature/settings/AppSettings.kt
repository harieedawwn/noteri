package vn.noteri.feature.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

enum class ThemeMode { System, Light, Dark }

/** Immutable snapshot of everything the app shell reads. */
data class AppPrefs(
    val theme: ThemeMode = ThemeMode.System,
    val reduceEffects: Boolean = false,
    val onboardingDone: Boolean = false,
    val snoozedCode: Int = 0,
    val snoozedUntil: Long = 0,
    val lastCheck: Long = 0,
    val lastInfoJson: String = "",
    val lastSeenCode: Int = 0,
)

/** DataStore-backed app settings. Writes are atomic (DataStore). */
class AppSettings(private val context: Context) {
    val flow: Flow<AppPrefs> = context.store.data.map { p ->
        AppPrefs(
            theme = p[THEME]?.let { n -> ThemeMode.entries.firstOrNull { it.name == n } } ?: ThemeMode.System,
            reduceEffects = p[REDUCE] ?: false,
            onboardingDone = p[ONBOARDED] ?: false,
            snoozedCode = p[SNOOZE_CODE] ?: 0,
            snoozedUntil = p[SNOOZE_UNTIL] ?: 0,
            lastCheck = p[LAST_CHECK] ?: 0,
            lastInfoJson = p[LAST_INFO] ?: "",
            lastSeenCode = p[LAST_SEEN] ?: 0,
        )
    }

    suspend fun current(): AppPrefs = flow.first()
    suspend fun setTheme(m: ThemeMode) = edit { it[THEME] = m.name }
    suspend fun setReduceEffects(v: Boolean) = edit { it[REDUCE] = v }
    suspend fun setOnboardingDone() = edit { it[ONBOARDED] = true }
    suspend fun snooze(code: Int, until: Long) = edit { it[SNOOZE_CODE] = code; it[SNOOZE_UNTIL] = until }
    suspend fun setLastCheck(now: Long, infoJson: String) = edit { it[LAST_CHECK] = now; it[LAST_INFO] = infoJson }
    suspend fun setLastSeen(code: Int) = edit { it[LAST_SEEN] = code }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.store.edit { block(it) }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val REDUCE = booleanPreferencesKey("reduce_effects")
        val ONBOARDED = booleanPreferencesKey("onboarding_done")
        val SNOOZE_CODE = intPreferencesKey("snooze_code")
        val SNOOZE_UNTIL = longPreferencesKey("snooze_until")
        val LAST_CHECK = longPreferencesKey("last_check")
        val LAST_INFO = stringPreferencesKey("last_info")
        val LAST_SEEN = intPreferencesKey("last_seen")
    }
}
