package vn.noteri

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.settings.ThemeRepository
import vn.noteri.core.design.FolderIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Tone
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocFilter
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.calendar.CalMode
import vn.noteri.feature.calendar.CalendarScreen
import vn.noteri.feature.library.FolderScreen
import vn.noteri.feature.library.LibraryActions
import vn.noteri.feature.library.LibraryData
import vn.noteri.feature.library.LibraryLook
import vn.noteri.feature.library.LibraryScreen
import vn.noteri.feature.settings.AppPrefs
import vn.noteri.feature.settings.SettingsActions
import vn.noteri.feature.settings.SettingsContent
import vn.noteri.feature.settings.SettingsModel
import vn.noteri.feature.settings.SettingsPage
import vn.noteri.feature.settings.ThemeMode
import vn.noteri.nav.home.HomeScreen

/** v6 look: the shell screens on the ink wash, in the three tones, two strengths and the user's olive look. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class P42LookScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun icon(name: String) = FolderIcons.suggest(name, 1).firstOrNull()?.index ?: 0
    private val folders = listOf("Toán 12", "Vật lý", "Hoá học", "Tiếng Anh IELTS", "Ngữ văn").mapIndexed { i, n -> Folder("f$i", null, n, i, i.toLong(), 0, 0, icon = icon(n)) } +
        Folder("s0", "f0", "Đề thi thử", 4, 9, 0, 0, icon = icon("Đề thi"))
    private val docs = listOf("Tích phân từng phần", "Dao động điều hoà", "Este và lipit", "Writing Task 2: education", "Tây Tiến", "Sóng cơ và giao thoa", "Nguyên hàm", "Số phức").mapIndexed { i, t ->
        Doc("d$i", if (i > 5 || i == 0) "f0" else if (i < 4) "f$i" else null, if (i == 3) DocKind.PDF else DocKind.NOTEBOOK, t, Paper(PaperStyle.entries[i % 4], PaperSize.A4, i % 6),
            1 + i * 3, 0, i.toLong(), 1_760_000_000_000L, 1_760_000_000_000L + i * 3_600_000L, 0)
    }
    private val data = LibraryData(folders, docs, loaded = true)
    private val none = LibraryActions({}, {}, {})

    private fun prefs(tone: Tone, desk: Int, palette: Int = 0) =
        AppPrefs(theme = if (tone == Tone.Light) ThemeMode.Light else ThemeMode.Dark, dim = tone == Tone.Dim, palette = palette, desk = desk)

    private fun shot(name: String, p: AppPrefs, before: () -> Unit = {}, content: @Composable () -> Unit) {
        val look = ThemeRepository.look(p, false)
        rule.setContent { NoteriTheme(dark = look.colors.isDark, look = look) { Box(Modifier.fillMaxSize()) { content() } } }
        repeat(3) { rule.waitForIdle(); Thread.sleep(80) }
        before(); rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p42look_$name.png")
    }
    @Composable private fun Home() = HomeScreen({}, {}, library = {
        LibraryScreen(data, docs, DocFilter.ALL, 2, {}, {}, {}, {}, none, bottomPadding = 120.dp, look = LibraryLook())
    }, today = {})

    @Test fun lightSoft() = shot("01_light_nhe", prefs(Tone.Light, 1)) { Home() }
    @Test fun lightStrong() = shot("02_light_ro", prefs(Tone.Light, 2)) { Home() }
    @Test fun dimSoft() = shot("03_dim_nhe", prefs(Tone.Dim, 1)) { Home() }
    @Test fun dimStrong() = shot("04_dim_ro", prefs(Tone.Dim, 2)) { Home() }
    @Test fun darkSoft() = shot("05_dark_nhe", prefs(Tone.Dark, 1)) { Home() }
    @Test fun darkStrong() = shot("06_dark_ro", prefs(Tone.Dark, 2)) { Home() }
    @Test fun oliveSoft() = shot("07_olive_dim_nhe", prefs(Tone.Dim, 1, palette = 6)) { Home() }
    @Test fun oliveStrong() = shot("08_olive_dim_ro", prefs(Tone.Dim, 2, palette = 6)) { Home() }

    /** The bar over scrolled content must be the same piece of desk: no visible seam. */
    @Test fun scrolled() = shot("09_light_scrolled", prefs(Tone.Light, 2), { rule.onRoot().performTouchInput { swipeUp(centerY * 1.4f, centerY * 0.7f) } }) { Home() }
    /** Half way to Lịch with a collapsed bar: the desk stays still, the bar's piece of it too. */
    @Test fun swiping() = shot("19_light_swiping", prefs(Tone.Light, 2), {
        rule.onRoot().performTouchInput { swipeUp(centerY * 1.4f, centerY * 0.7f) }
        rule.waitForIdle()
        rule.onRoot().performTouchInput { down(center); repeat(8) { moveBy(androidx.compose.ui.geometry.Offset(-width * 0.05f, 0f)) } }
    }) { Home() }
    @Test fun folder() = shot("10_folder", prefs(Tone.Light, 1)) { FolderScreen("f0", data, SortMode.RECENT_EDIT, 2, {}, {}, none, bottomPadding = 100.dp) }

    @Test fun calendarMonth() = calendar("11_cal_month", CalMode.MONTH, Tone.Light, 1)
    @Test fun calendarWeek() = calendar("12_cal_week", CalMode.WEEK, Tone.Dark, 1)
    @Test fun calendarDay() = calendar("13_cal_day_ro", CalMode.DAY, Tone.Light, 2)
    private fun calendar(name: String, mode: CalMode, tone: Tone, desk: Int) {
        val vm = p37ViewModel(mode, false)
        val e = EditableCalendarProvider.events; e.clear()
        listOf("Giải tích 1", "Thực hành Vật lý", "Họp nhóm đồ án").forEachIndexed { i, t ->
            e += FakeEvent(1L + i, t, millis(P37_TODAY.plusDays(i.toLong()), 8 + i), millis(P37_TODAY.plusDays(i.toLong()), 10 + i), color = 0xFF3E8E8A.toInt(), rrule = "FREQ=WEEKLY")
        }
        shot(name, prefs(tone, desk)) { CalendarScreen(vm, {}) }
    }

    private fun settings(name: String, page: SettingsPage, p: AppPrefs) = shot(name, p) { SettingsContent(SettingsModel(prefs = p), SettingsActions(), {}, page) }
    @Test @Config(qualifiers = "w360dp-h1300dp-port-xhdpi") fun lookPage() = settings("14_look_page", SettingsPage.Look, prefs(Tone.Light, 1))
    @Test @Config(qualifiers = "w360dp-h1300dp-port-xhdpi") fun lookPageOlive() = settings("15_look_page_olive", SettingsPage.Look, prefs(Tone.Dim, 1, palette = 6))
    @Test fun settingsHome() = settings("16_settings", SettingsPage.Root, prefs(Tone.Light, 1))
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun landscape() = shot("17_landscape", prefs(Tone.Light, 1)) { Home() }
    @Test @Config(qualifiers = "w800dp-h1280dp-port-hdpi") fun tablet() = shot("18_tablet", prefs(Tone.Dark, 1)) { Home() }
}
