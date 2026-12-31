package vn.noteri.feature.settings

import androidx.annotation.StringRes
import vn.noteri.R
import java.text.Normalizer

/** Row ids: the search jumps to a page and flashes the row with this id. */
object SettingsId {
    const val THEME = "theme"; const val PALETTE = "palette"; const val DESK = "desk"; const val REDUCE = "reduce"; const val SORT = "sort"
    const val COLUMNS = "columns"; const val RECENT = "recent"; const val SMOOTH = "smooth"; const val CALIBRATE = "calibrate"
    const val SMOOTH_MODE = "smooth_mode"; const val HOLD_SHAPE = "hold_shape"; const val PALM = "palm"; const val FINGER = "finger"; const val KEEP_ON = "keep_on"; const val NOTE_TYPING = "note_typing"
    const val SNAP = "snap"; const val GESTURES = "gestures"; const val GCAL = "gcal"; const val REMIND = "remind"
    const val WEEK = "week"; const val UI_SOUNDS = "ui_sounds"; const val MUTE = "mute"; const val WIDGET = "widget"
    const val BACKUP = "backup"; const val RESTORE = "restore"; const val IMPORT_OLD = "import_old"; const val UPDATE = "update"
    const val RECOGNIZE = "recognize"; const val SMART_REMIND = "smart_remind"; const val AUTO_BACKUP = "auto_backup"
    const val PERMISSIONS = "permissions"; const val VERSION = "version"; const val REPORT = "report"
    const val START = "start"; const val INTRO = "intro"; const val HAPTICS = "haptics"; const val DOCK_SIZE = "dock_size"
    const val VIEW = "view"; const val FOLDER_PAGES = "folder_pages"; const val PAPER = "paper"; const val PAGE_FLOW = "page_flow"
}

/**
 * A searchable row. [keys] = other words people use for it, folded (no diacritics), comma separated.
 * [more] rows live under "Thêm" and are unfolded when the search lands on them.
 */
data class SettingsEntry(val id: String, val page: SettingsPage, @StringRes val title: Int, val keys: String = "", val more: Boolean = false)

object SettingsIndex {
    val all: List<SettingsEntry> = listOf(
        SettingsEntry(SettingsId.THEME, SettingsPage.Look, R.string.settings_theme, "nen toi,ban dem,dark mode,sang toi,doi giao dien,choi mat,diu mat"),
        SettingsEntry(SettingsId.PALETTE, SettingsPage.Look, R.string.settings_palette, "doi mau,mau nen,mau sac,theme,chu de"),
        SettingsEntry(SettingsId.DESK, SettingsPage.Look, R.string.settings_desk, "hinh nen,vet muc,muc loang,nen phang,nen tron,background,wallpaper,phong nen"),
        SettingsEntry(SettingsId.REDUCE, SettingsPage.Look, R.string.settings_reduce_effects, "chuyen dong,hoat anh,animation,chong mat,lag,giat", more = true),
        SettingsEntry(SettingsId.VIEW, SettingsPage.Library, R.string.settings_view, "luoi,danh sach,thu gon,compact,kieu xem"),
        SettingsEntry(SettingsId.COLUMNS, SettingsPage.Library, R.string.settings_columns, "luoi,to nho,co bia"),
        SettingsEntry(SettingsId.SORT, SettingsPage.Library, R.string.settings_sort, "thu tu,moi nhat,ten"),
        SettingsEntry(SettingsId.RECENT, SettingsPage.Library, R.string.settings_show_recent, "gan day,an gan day,mo lai,lon xon"),
        SettingsEntry(SettingsId.FOLDER_PAGES, SettingsPage.Library, R.string.settings_folder_pages, "bia thu muc,giay lo ra,folder"),
        SettingsEntry(SettingsId.PAPER, SettingsPage.Library, R.string.settings_paper, "giay,ke ngang,o ly,mau giay,giay thi,trang vo"),
        SettingsEntry(SettingsId.PAGE_FLOW, SettingsPage.Library, R.string.settings_page_flow, "noi trang,vo tan,vo han,trang dai,tu them trang,cuon,giong pdf,het trang,endless"),
        SettingsEntry(SettingsId.START, SettingsPage.Library, R.string.settings_start, "khoi dong,mo dau,trang chu,viet tiep,mo app"),
        SettingsEntry(SettingsId.INTRO, SettingsPage.Library, R.string.settings_intro, "logo,khoi dong,mo nhanh,gioi thieu,animation"),
        SettingsEntry(SettingsId.SMOOTH, SettingsPage.Write, R.string.settings_smoothing, "net run,min,lam min,net chu"),
        SettingsEntry(SettingsId.CALIBRATE, SettingsPage.Write, R.string.settings_calibrate, "lech but,offset,canh but,vi tri but,nghieng"),
        SettingsEntry(SettingsId.DOCK_SIZE, SettingsPage.Write, R.string.settings_dock_size, "toolbar,thanh but,to nho,co nut"),
        SettingsEntry(SettingsId.PALM, SettingsPage.Write, R.string.settings_palm, "long ban tay,cham nham,ti tay"),
        SettingsEntry(SettingsId.FINGER, SettingsPage.Write, R.string.settings_finger, "ngon tay,khong co but,cam ung"),
        SettingsEntry(SettingsId.HOLD_SHAPE, SettingsPage.Write, R.string.settings_hold_shape, "duong thang,hinh tron,tu nan"),
        SettingsEntry(SettingsId.SMOOTH_MODE, SettingsPage.Write, R.string.settings_smooth_mode, "lag,giat,may yeu,hieu nang,nhanh hon"),
        SettingsEntry(SettingsId.RECOGNIZE, SettingsPage.Write, R.string.recog_setting, "doc chu viet,tim chu viet tay,ocr"),
        SettingsEntry(SettingsId.KEEP_ON, SettingsPage.Write, R.string.settings_keep_on, "tat may,ngu,sleep", more = true),
        SettingsEntry(SettingsId.NOTE_TYPING, SettingsPage.Write, R.string.settings_note_typing, "ban phim,go chu,giay note,ghi nhanh", more = true),
        SettingsEntry(SettingsId.SNAP, SettingsPage.Write, R.string.snap_label, "thang hang,can chinh,hit can chinh", more = true),
        SettingsEntry(SettingsId.GESTURES, SettingsPage.Gestures, R.string.gestures_pad, "hoan tac,undo,redo,hai ngon,ba ngon,cu chi"),
        SettingsEntry(SettingsId.GCAL, SettingsPage.Today, R.string.settings_google_calendar, "google,dong bo,su kien"),
        SettingsEntry(SettingsId.REMIND, SettingsPage.Today, R.string.settings_default_reminder, "bao truoc,thong bao,phut"),
        SettingsEntry(SettingsId.SMART_REMIND, SettingsPage.Today, R.string.smart_remind, "thong bao,tu dong nhac"),
        SettingsEntry(SettingsId.WEEK, SettingsPage.Today, R.string.settings_week_start, "chu nhat,thu hai,dau tuan"),
        SettingsEntry(SettingsId.UI_SOUNDS, SettingsPage.Sound, R.string.settings_ui_sounds, "tieng,tat tieng,am"),
        SettingsEntry(SettingsId.MUTE, SettingsPage.Sound, R.string.settings_mute_silent, "tat tieng,che do im"),
        SettingsEntry(SettingsId.HAPTICS, SettingsPage.Sound, R.string.settings_haptics, "rung,tat rung,haptic"),
        SettingsEntry(SettingsId.WIDGET, SettingsPage.Widget, R.string.settings_widget_style, "tien ich,ghi nhanh,giay note"),
        SettingsEntry(SettingsId.BACKUP, SettingsPage.Backup, R.string.backup_all, "luu tru,doi may,xuat du lieu,mat du lieu"),
        SettingsEntry(SettingsId.AUTO_BACKUP, SettingsPage.Backup, R.string.auto_backup, "tu dong luu,drive,hang tuan"),
        SettingsEntry(SettingsId.RESTORE, SettingsPage.Backup, R.string.backup_restore, "lay lai,phuc hoi,nhap du lieu"),
        SettingsEntry(SettingsId.IMPORT_OLD, SettingsPage.Backup, R.string.backup_import_old, "ban cu,web"),
        SettingsEntry(SettingsId.UPDATE, SettingsPage.App, R.string.settings_check_update, "phien ban moi,nang cap"),
        SettingsEntry(SettingsId.PERMISSIONS, SettingsPage.App, R.string.settings_permissions, "cho phep,thong bao,micro,lich"),
        SettingsEntry(SettingsId.VERSION, SettingsPage.App, R.string.settings_version, "ban may"),
        SettingsEntry(SettingsId.REPORT, SettingsPage.App, R.string.settings_report, "bug,loi,gop y"),
    )

    /** Shown before anything is typed: what people look for most. */
    val common: List<SettingsEntry> = listOf(SettingsId.THEME, SettingsId.CALIBRATE, SettingsId.DOCK_SIZE, SettingsId.GESTURES, SettingsId.RECENT, SettingsId.BACKUP).map(::byId)

    /** "Bạn đang tìm?" under each page: rows elsewhere that people expect to find here. */
    private val related: Map<SettingsPage, List<String>> = mapOf(
        SettingsPage.Look to listOf(SettingsId.VIEW, SettingsId.WIDGET, SettingsId.UI_SOUNDS),
        SettingsPage.Library to listOf(SettingsId.PALETTE, SettingsId.REDUCE, SettingsId.BACKUP),
        SettingsPage.Write to listOf(SettingsId.GESTURES, SettingsId.PAPER, SettingsId.HAPTICS),
        SettingsPage.Gestures to listOf(SettingsId.FINGER, SettingsId.PALM, SettingsId.DOCK_SIZE),
        SettingsPage.Today to listOf(SettingsId.WIDGET, SettingsId.PERMISSIONS, SettingsId.START),
        SettingsPage.Sound to listOf(SettingsId.REDUCE, SettingsId.REMIND, SettingsId.KEEP_ON),
        SettingsPage.Widget to listOf(SettingsId.GCAL, SettingsId.THEME, SettingsId.START),
        SettingsPage.Backup to listOf(SettingsId.UPDATE, SettingsId.PERMISSIONS, SettingsId.REPORT),
        SettingsPage.App to listOf(SettingsId.SMOOTH_MODE, SettingsId.AUTO_BACKUP, SettingsId.INTRO),
    )
    fun related(page: SettingsPage): List<SettingsEntry> = related[page].orEmpty().map(::byId)
    fun byId(id: String): SettingsEntry = all.first { it.id == id }

    /** Lower-case without diacritics, so "mau nen" finds "Màu nền". */
    fun fold(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(MARKS, "").replace('đ', 'd')

    /** Entries that match every word of [query], best first. A word may match the title, another name for it, or the page. */
    fun search(query: String, title: (SettingsEntry) -> String, pageTitle: (SettingsPage) -> String): List<SettingsEntry> =
        ranked(query, title, pageTitle) { scores -> if (scores.any { it == 0 }) 0 else scores.sum() }

    /** For a query without a full match: the nearest rows, for "Bạn đang tìm?". */
    fun nearest(query: String, title: (SettingsEntry) -> String, pageTitle: (SettingsPage) -> String, max: Int = 4): List<SettingsEntry> =
        ranked(query, title, pageTitle) { it.max() * BEST + it.sum() }.take(max)

    private fun ranked(query: String, title: (SettingsEntry) -> String, pageTitle: (SettingsPage) -> String, total: (List<Int>) -> Int): List<SettingsEntry> {
        val q = fold(query).trim()
        val words = q.split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        return all.map { e ->
            val t = fold(title(e)); val p = fold(pageTitle(e.page))
            val phrase = if (words.size > 1 && (q in t || e.keys.split(',').any { q in it })) PHRASE else 0
            val s = total(words.map { w -> maxOf(hit(w, t) * TITLE, hit(w, e.keys) * KEYS, hit(w, p)) })
            e to if (s == 0) 0 else s + phrase
        }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }

    /** 4 = a whole word, 3 = the start of one, 2 = inside, 1 = one letter off (only for words long enough to be sure). */
    private fun hit(w: String, text: String): Int {
        var best = 0
        for (t in text.split(' ', ',', '“', '”', '(', ')')) {
            val s = when { t == w -> 4; t.startsWith(w) -> 3; w.length >= 3 && w in t -> 2; (w.length >= 4 || w.length == 3 && t.length == 3 && w[0] == t[0]) && oneOff(w, t) -> 1; else -> 0 }
            if (s > best) best = s
        }
        return best
    }

    /** Same length with one letter changed or two swapped, or one letter more or less. */
    internal fun oneOff(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        val i = a.commonPrefixWith(b).length
        val ra = a.drop(i); val rb = b.drop(i)
        return ra.drop(1) == rb.drop(1) || ra.drop(1) == rb || ra == rb.drop(1) ||
            (ra.length >= 2 && rb.length >= 2 && ra[0] == rb[1] && ra[1] == rb[0] && ra.drop(2) == rb.drop(2))
    }

    private const val TITLE = 3
    /** One sure word beats several half ones. */
    private const val BEST = 10
    private const val KEYS = 2
    private const val PHRASE = 20
    private val MARKS = Regex("\\p{Mn}+")
}
