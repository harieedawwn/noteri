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

/** What the user picks in Giao diện. Stored as [ThemeMode] + a "dim" flag (Dịu counts as Dark for older readers such as widgets). */
enum class AppMode { Light, Dim, Dark, System }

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
    /** 0 = default blue, 1..5 presets, [vn.noteri.core.design.AccentPalette.CUSTOM_INDEX] = [customAccent]. */
    val accentIndex: Int = 0,
    val customAccent: Int = 0xFF243BB2.toInt(),
    val keepScreenOn: Boolean = false,
    val noteTypingFirst: Boolean = true,
    /** "Mở lại" row at the top of the library; off keeps the library to folders and notes. */
    val showRecent: Boolean = false,
    val weekStartsMonday: Boolean = true,
    /** Minutes before an event/task that a new reminder fires; 0 = at the time. */
    val defaultReminderMin: Int = 10,
    val uiSounds: Boolean = true,
    val muteInSilent: Boolean = false,
    /** Dịu: soft grey surfaces, only meaningful while [theme] is Dark. */
    val dim: Boolean = false,
    /** 0..11 = the palettes of core/design/Palettes, 12 = pure hue ([hue] + [strength]). */
    val palette: Int = 0,
    val hue: Float = 220f,
    val strength: Float = 0.5f,
    /** Nền: [vn.noteri.core.design.DeskLevel] (0 plain, 1 soft, 2 strong ink wash). */
    val desk: Int = 1,
    /** Handwriting recognition (P25): [RecognizeChoice] stored as 0 = not asked yet, 1 = on, 2 = off. */
    val recognize: Int = 0,
    /** Weekly backup to a folder the user picked (SAF tree uri, permission persisted). */
    val autoBackupUri: String = "",
    val autoBackupLast: Long = 0,
    /** Last auto-backup outcome shown on the Sao lưu tile: "" none, "ok", or "fail". */
    val autoBackupResult: String = "",
    /** Time-only to-dos with no reminder get [defaultReminderMin]; important days notify at 7:00. */
    val smartReminders: Boolean = true,
    /** What a cold start opens: 0 = Thư viện, 1 = Lịch, 2 = the note opened last. */
    val startOn: Int = 0,
    /** The logo animation on a cold start. */
    val intro: Boolean = true,
    val haptics: Boolean = true,
    /** Page covers peeking out of folders. */
    val folderPages: Boolean = true,
    /** Tool dock: 0 small, 1 normal, 2 large. */
    val dockSize: Int = 1,
) {
    val mode: AppMode get() = when (theme) {
        ThemeMode.System -> AppMode.System; ThemeMode.Light -> AppMode.Light; ThemeMode.Dark -> if (dim) AppMode.Dim else AppMode.Dark
    }
}

/** DataStore-backed app settings. Writes are atomic (DataStore). */
class AppSettings(private val context: Context) {
    /** Newest value read so far: initial state for screens, so they never flash the defaults. */
    @Volatile var last: AppPrefs? = null
        private set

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
            accentIndex = (p[ACCENT] ?: 0).coerceIn(0, 6),
            customAccent = p[ACCENT_CUSTOM] ?: 0xFF243BB2.toInt(),
            keepScreenOn = p[KEEP_ON] ?: false,
            noteTypingFirst = p[NOTE_TYPING] ?: true,
            showRecent = p[SHOW_RECENT] ?: false,
            weekStartsMonday = p[WEEK_MON] ?: true,
            defaultReminderMin = p[REMIND_MIN] ?: 10,
            uiSounds = p[UI_SOUNDS] ?: true,
            muteInSilent = p[MUTE_IN_SILENT] ?: false,
            dim = p[DIM] ?: false,
            palette = (p[PALETTE] ?: 0).coerceIn(0, 12),
            hue = (p[HUE] ?: 220f).coerceIn(0f, 360f),
            strength = (p[STRENGTH] ?: 0.5f).coerceIn(0f, 1f),
            desk = (p[DESK] ?: 1).coerceIn(0, 2),
            recognize = (p[RECOGNIZE] ?: 0).coerceIn(0, 2),
            autoBackupUri = p[AUTO_URI] ?: "",
            autoBackupLast = p[AUTO_LAST] ?: 0,
            autoBackupResult = p[AUTO_RESULT] ?: "",
            smartReminders = p[SMART_REMIND] ?: true,
            startOn = (p[START_ON] ?: 0).coerceIn(0, 2), intro = p[INTRO] ?: true, haptics = p[HAPTICS] ?: true,
            folderPages = p[FOLDER_PAGES] ?: true, dockSize = (p[DOCK_SIZE] ?: 1).coerceIn(0, 2),
        ).also { last = it }
    }

    suspend fun current(): AppPrefs = flow.first()
    suspend fun setTheme(m: ThemeMode) = edit { it[THEME] = m.name }
    suspend fun setMode(m: AppMode) = edit {
        it[THEME] = when (m) { AppMode.Light -> ThemeMode.Light; AppMode.System -> ThemeMode.System; else -> ThemeMode.Dark }.name
        it[DIM] = m == AppMode.Dim
    }
    suspend fun setPalette(index: Int) = edit { it[PALETTE] = index.coerceIn(0, 12) }
    suspend fun setHue(h: Float, strength: Float) = edit { it[PALETTE] = 12; it[HUE] = h; it[STRENGTH] = strength }
    suspend fun setDesk(v: Int) = edit { it[DESK] = v.coerceIn(0, 2) }
    suspend fun setReduceEffects(v: Boolean) = edit { it[REDUCE] = v }
    suspend fun setOnboardingDone() = edit { it[ONBOARDED] = true }
    suspend fun snooze(code: Int, until: Long) = edit { it[SNOOZE_CODE] = code; it[SNOOZE_UNTIL] = until }
    suspend fun setLastCheck(now: Long, infoJson: String) = edit { it[LAST_CHECK] = now; it[LAST_INFO] = infoJson }
    suspend fun setLastSeen(code: Int) = edit { it[LAST_SEEN] = code }
    suspend fun setAccent(index: Int, custom: Int = 0) = edit { it[ACCENT] = index; if (index == 6) it[ACCENT_CUSTOM] = custom }
    suspend fun setKeepScreenOn(v: Boolean) = edit { it[KEEP_ON] = v }
    suspend fun setNoteTypingFirst(v: Boolean) = edit { it[NOTE_TYPING] = v }
    suspend fun setShowRecent(v: Boolean) = edit { it[SHOW_RECENT] = v }
    suspend fun setWeekStartsMonday(v: Boolean) = edit { it[WEEK_MON] = v }
    suspend fun setDefaultReminderMin(v: Int) = edit { it[REMIND_MIN] = v }

    suspend fun setRecognize(v: Int) = edit { it[RECOGNIZE] = v.coerceIn(0, 2) }
    suspend fun setAutoBackupFolder(uri: String) = edit { it[AUTO_URI] = uri }
    suspend fun setAutoBackupResult(at: Long, result: String) = edit { it[AUTO_LAST] = at; it[AUTO_RESULT] = result }
    suspend fun setSmartReminders(v: Boolean) = edit { it[SMART_REMIND] = v }

    suspend fun setStartOn(v: Int) = edit { it[START_ON] = v.coerceIn(0, 2) }
    suspend fun setIntro(v: Boolean) = edit { it[INTRO] = v }
    suspend fun setHaptics(v: Boolean) = edit { it[HAPTICS] = v }
    suspend fun setFolderPages(v: Boolean) = edit { it[FOLDER_PAGES] = v }
    suspend fun setDockSize(v: Int) = edit { it[DOCK_SIZE] = v.coerceIn(0, 2) }
    suspend fun setUiSounds(v: Boolean) = edit { it[UI_SOUNDS] = v }
    suspend fun setMuteInSilent(v: Boolean) = edit { it[MUTE_IN_SILENT] = v }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.store.edit { block(it) }
    }

    private companion object {
        val START_ON = intPreferencesKey("start_on")
        val INTRO = booleanPreferencesKey("intro")
        val HAPTICS = booleanPreferencesKey("haptics")
        val FOLDER_PAGES = booleanPreferencesKey("folder_pages")
        val DOCK_SIZE = intPreferencesKey("dock_size")
        val DESK = intPreferencesKey("desk")
        val DIM = booleanPreferencesKey("theme_dim")
        val PALETTE = intPreferencesKey("palette")
        val HUE = androidx.datastore.preferences.core.floatPreferencesKey("palette_hue")
        val STRENGTH = androidx.datastore.preferences.core.floatPreferencesKey("palette_strength")
        val THEME = stringPreferencesKey("theme")
        val REDUCE = booleanPreferencesKey("reduce_effects")
        val ONBOARDED = booleanPreferencesKey("onboarding_done")
        val SNOOZE_CODE = intPreferencesKey("snooze_code")
        val SNOOZE_UNTIL = longPreferencesKey("snooze_until")
        val LAST_CHECK = longPreferencesKey("last_check")
        val LAST_INFO = stringPreferencesKey("last_info")
        val LAST_SEEN = intPreferencesKey("last_seen")
        val ACCENT = intPreferencesKey("accent")
        val ACCENT_CUSTOM = intPreferencesKey("accent_custom")
        val KEEP_ON = booleanPreferencesKey("keep_screen_on")
        val NOTE_TYPING = booleanPreferencesKey("note_typing_first")
        val SHOW_RECENT = booleanPreferencesKey("show_reopen")
        val WEEK_MON = booleanPreferencesKey("week_monday")
        val UI_SOUNDS = booleanPreferencesKey("ui_sounds")
        val MUTE_IN_SILENT = booleanPreferencesKey("mute_in_silent")
        val REMIND_MIN = intPreferencesKey("default_reminder_min")
        val RECOGNIZE = intPreferencesKey("recognize")
        val AUTO_URI = stringPreferencesKey("auto_backup_uri")
        val AUTO_LAST = longPreferencesKey("auto_backup_last")
        val AUTO_RESULT = stringPreferencesKey("auto_backup_result")
        val SMART_REMIND = booleanPreferencesKey("smart_reminders")
    }
}
