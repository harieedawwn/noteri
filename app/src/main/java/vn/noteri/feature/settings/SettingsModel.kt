package vn.noteri.feature.settings

import androidx.annotation.StringRes
import vn.noteri.R
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.settings.InkSettings

/** The pages of settings: [Root] is the live bento, the rest open from its tiles (docs/spec/v3/settings-themes.md). */
enum class SettingsPage(@StringRes val title: Int) {
    Root(R.string.settings), Look(R.string.settings_appearance), Library(R.string.settings_library), Write(R.string.settings_write), Gestures(R.string.settings_gestures),
    Today(R.string.settings_today), Sound(R.string.settings_sound), Widget(R.string.settings_widget),
    Backup(R.string.settings_backup), App(R.string.settings_app),
}

/** Everything the pages read, as one immutable snapshot so the screens stay stateless and screenshot-testable. */
data class SettingsModel(
    val prefs: AppPrefs = AppPrefs(),
    val ink: InkSettings = InkSettings(),
    val sort: SortMode = SortMode.RECENT_EDIT,
    val columns: Int = 2,
    val list: Boolean = false,
    val paper: vn.noteri.core.model.Paper = vn.noteri.core.model.Paper(),
    val widgets: Int = 0,
    /** [vn.noteri.core.design.DayColors] index of each day of this week (Monday first), null = uncoloured. */
    val weekColors: List<Int?> = List(7) { null },
    /** Index 0..6 of today within [weekColors]. */
    val todayIndex: Int = 0,
    val calendarLinked: Boolean = false,
    val calendars: List<vn.noteri.core.data.today.CalendarInfo> = emptyList(),
    val hiddenCalendars: Set<Long> = emptySet(),
    val targetCalendar: Long? = null,
    val updateAvailable: Boolean = false,
    val version: String = "",
    val recognizeState: vn.noteri.feature.recognize.RecognizeState = vn.noteri.feature.recognize.RecognizeState.IDLE,
    /** Auto-backup folder shown by name ("" = none picked). */
    val autoBackupFolder: String = "",
)

/** Plain callbacks so the pages stay stateless. */
data class SettingsActions(
    val setMode: (AppMode) -> Unit = {}, val setPalette: (Int) -> Unit = {}, val setHue: (Float, Float) -> Unit = { _, _ -> },
    val setDesk: (Int) -> Unit = {},
    val setReduce: (Boolean) -> Unit = {},
    val setSort: (SortMode) -> Unit = {}, val setColumns: (Int) -> Unit = {}, val setShowRecent: (Boolean) -> Unit = {},
    val setList: (Boolean) -> Unit = {}, val setPaper: (vn.noteri.core.model.Paper) -> Unit = {}, val setFolderPages: (Boolean) -> Unit = {},
    val setStartOn: (Int) -> Unit = {}, val setIntro: (Boolean) -> Unit = {}, val setHaptics: (Boolean) -> Unit = {}, val setDockSize: (Int) -> Unit = {},
    val setPalm: (Boolean) -> Unit = {}, val setFinger: (Boolean) -> Unit = {}, val setSmoothing: (Float) -> Unit = {},
    val setSmoothMode: (Boolean) -> Unit = {}, val setHoldShape: (Boolean) -> Unit = {}, val setKeepOn: (Boolean) -> Unit = {}, val setNoteTyping: (Boolean) -> Unit = {}, val setSnap: (Int) -> Unit = {},
    val setGestureMap: (String) -> Unit = {},
    val setWeekMonday: (Boolean) -> Unit = {}, val setReminder: (Int) -> Unit = {},
    val setUiSounds: (Boolean) -> Unit = {}, val setMuteInSilent: (Boolean) -> Unit = {},
    val onPermissions: () -> Unit = {}, val onCalibrate: () -> Unit = {},
    val setRecognize: (Boolean) -> Unit = {}, val retryRecognize: () -> Unit = {},
    val setSmartReminders: (Boolean) -> Unit = {},
    val setCalendarShown: (Long, Boolean) -> Unit = { _, _ -> }, val setCalendarTarget: (Long) -> Unit = {},
    val pickAutoBackup: () -> Unit = {}, val stopAutoBackup: () -> Unit = {},
)
