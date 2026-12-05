package vn.noteri.feature.settings

import androidx.annotation.StringRes
import vn.noteri.R
import java.text.Normalizer

/** Row ids: the search jumps to a page and flashes the row with this id. */
object SettingsId {
    const val THEME = "theme"; const val PALETTE = "palette"; const val REDUCE = "reduce"; const val SORT = "sort"
    const val COLUMNS = "columns"; const val RECENT = "recent"; const val SMOOTH = "smooth"; const val CALIBRATE = "calibrate"
    const val SMOOTH_MODE = "smooth_mode"; const val HOLD_SHAPE = "hold_shape"; const val PALM = "palm"; const val FINGER = "finger"; const val KEEP_ON = "keep_on"; const val NOTE_TYPING = "note_typing"
    const val SNAP = "snap"; const val GESTURES = "gestures"; const val GCAL = "gcal"; const val REMIND = "remind"
    const val WEEK = "week"; const val UI_SOUNDS = "ui_sounds"; const val MUTE = "mute"; const val WIDGET = "widget"
    const val BACKUP = "backup"; const val RESTORE = "restore"; const val IMPORT_OLD = "import_old"; const val UPDATE = "update"
    const val RECOGNIZE = "recognize"; const val SMART_REMIND = "smart_remind"; const val AUTO_BACKUP = "auto_backup"
    const val PERMISSIONS = "permissions"; const val VERSION = "version"; const val REPORT = "report"
}

/** A searchable row; [more] rows live under "Thêm" and are unfolded when the search lands on them. */
data class SettingsEntry(val id: String, val page: SettingsPage, @StringRes val title: Int, val more: Boolean = false)

object SettingsIndex {
    val all: List<SettingsEntry> = listOf(
        SettingsEntry(SettingsId.THEME, SettingsPage.Look, R.string.settings_theme),
        SettingsEntry(SettingsId.PALETTE, SettingsPage.Look, R.string.settings_palette),
        SettingsEntry(SettingsId.REDUCE, SettingsPage.Look, R.string.settings_reduce_effects, more = true),
        SettingsEntry(SettingsId.SORT, SettingsPage.Look, R.string.settings_sort, more = true),
        SettingsEntry(SettingsId.COLUMNS, SettingsPage.Look, R.string.settings_columns, more = true),
        SettingsEntry(SettingsId.RECENT, SettingsPage.Look, R.string.settings_show_recent, more = true),
        SettingsEntry(SettingsId.SMOOTH, SettingsPage.Write, R.string.settings_smoothing),
        SettingsEntry(SettingsId.CALIBRATE, SettingsPage.Write, R.string.settings_calibrate),
        SettingsEntry(SettingsId.PALM, SettingsPage.Write, R.string.settings_palm),
        SettingsEntry(SettingsId.SMOOTH_MODE, SettingsPage.Write, R.string.settings_smooth_mode),
        SettingsEntry(SettingsId.HOLD_SHAPE, SettingsPage.Write, R.string.settings_hold_shape),
        SettingsEntry(SettingsId.FINGER, SettingsPage.Write, R.string.settings_finger),
        SettingsEntry(SettingsId.KEEP_ON, SettingsPage.Write, R.string.settings_keep_on, more = true),
        SettingsEntry(SettingsId.NOTE_TYPING, SettingsPage.Write, R.string.settings_note_typing, more = true),
        SettingsEntry(SettingsId.SNAP, SettingsPage.Write, R.string.snap_label, more = true),
        SettingsEntry(SettingsId.RECOGNIZE, SettingsPage.Write, R.string.recog_setting),
        SettingsEntry(SettingsId.SMART_REMIND, SettingsPage.Today, R.string.smart_remind),
        SettingsEntry(SettingsId.AUTO_BACKUP, SettingsPage.Backup, R.string.auto_backup),
        SettingsEntry(SettingsId.GESTURES, SettingsPage.Gestures, R.string.gestures_pad),
        SettingsEntry(SettingsId.GCAL, SettingsPage.Today, R.string.settings_google_calendar),
        SettingsEntry(SettingsId.REMIND, SettingsPage.Today, R.string.settings_default_reminder),
        SettingsEntry(SettingsId.WEEK, SettingsPage.Today, R.string.settings_week_start),
        SettingsEntry(SettingsId.UI_SOUNDS, SettingsPage.Sound, R.string.settings_ui_sounds),
        SettingsEntry(SettingsId.MUTE, SettingsPage.Sound, R.string.settings_mute_silent),
        SettingsEntry(SettingsId.WIDGET, SettingsPage.Widget, R.string.settings_widget_style),
        SettingsEntry(SettingsId.BACKUP, SettingsPage.Backup, R.string.backup_all),
        SettingsEntry(SettingsId.RESTORE, SettingsPage.Backup, R.string.backup_restore),
        SettingsEntry(SettingsId.IMPORT_OLD, SettingsPage.Backup, R.string.backup_import_old),
        SettingsEntry(SettingsId.UPDATE, SettingsPage.App, R.string.settings_check_update),
        SettingsEntry(SettingsId.PERMISSIONS, SettingsPage.App, R.string.settings_permissions),
        SettingsEntry(SettingsId.VERSION, SettingsPage.App, R.string.settings_version),
        SettingsEntry(SettingsId.REPORT, SettingsPage.App, R.string.settings_report),
    )

    /** Lower-case without diacritics, so "mau nen" finds "Màu nền". */
    fun fold(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd')

    /** Entries whose title (or page name) contains every word of [query]. */
    fun search(query: String, title: (SettingsEntry) -> String, pageTitle: (SettingsPage) -> String): List<SettingsEntry> {
        val words = fold(query).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return all.filter { e ->
            val hay = fold(title(e) + " " + pageTitle(e.page))
            words.all { it in hay }
        }
    }
}
