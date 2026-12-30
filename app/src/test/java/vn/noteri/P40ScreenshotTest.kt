package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.FolderIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocFilter
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.library.LibraryActions
import vn.noteri.feature.library.LibraryData
import vn.noteri.feature.library.LibraryLook
import vn.noteri.feature.library.LibraryScreen
import vn.noteri.feature.library.NewFolderBody

/** v6 look: library with subject icons, list view, folded sections, icon chooser. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P40ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun icon(name: String) = FolderIcons.suggest(name, 1).firstOrNull()?.index ?: 0
    private val folders = listOf("Toán 12", "Vật lý", "Hoá học", "Tiếng Anh IELTS", "Ngữ văn").mapIndexed { i, n -> Folder("f$i", null, n, i, i.toLong(), 0, 0, icon = icon(n)) }
    private val docs = listOf("Tích phân từng phần", "Dao động điều hoà", "Este và lipit", "Writing Task 2: education", "Tây Tiến", "Sóng cơ và giao thoa").mapIndexed { i, t ->
        Doc("d$i", if (i < 4) "f$i" else null, if (i == 3) DocKind.PDF else DocKind.NOTEBOOK, t, Paper(PaperStyle.entries[i % PaperStyle.entries.size], PaperSize.A4, i % 6),
            1 + i * 3, 0, i.toLong(), 1_760_000_000_000L, 1_760_000_000_000L + i * 3_600_000L, 0)
    }
    private val data = LibraryData(folders, docs, loaded = true)

    private fun shot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent { NoteriTheme(dark = dark) { content() } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p40_$name.png")
    }
    @Composable private fun Library(look: LibraryLook) = LibraryScreen(data, docs, DocFilter.ALL, 2, {}, {}, {}, {}, LibraryActions({}, {}, {}), bottomPadding = 120.dp, look = look)

    @Test fun library() = shot("1_library", false) { Library(LibraryLook()) }
    @Test fun libraryDark() = shot("2_library_dark", true) { Library(LibraryLook()) }
    @Test fun list() = shot("3_list_dark", true) { Library(LibraryLook(list = true)) }
    @Test fun folded() = shot("4_folded", false) { Library(LibraryLook(folded = setOf("folders"), list = true)) }
    private fun papers(name: String, g: vn.noteri.core.model.PaperGroup) {
        rule.setContent { NoteriTheme(dark = false) {
            androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().background(NoteriTheme.colors.bg).padding(12.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                for (st in PaperStyle.entries.filter { it.group == g }) vn.noteri.core.design.components.PaperPreview(Paper(st), Modifier.weight(1f))
            }
        } }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p40_$name.png")
    }
    @Test @Config(qualifiers = "w1500dp-h460dp-xhdpi") fun papersSchool() = papers("6_papers_school", vn.noteri.core.model.PaperGroup.SCHOOL)
    @Test @Config(qualifiers = "w1500dp-h740dp-xhdpi") fun papersExam() = papers("7_papers_exam", vn.noteri.core.model.PaperGroup.EXAM)
    @Test @Config(qualifiers = "w1500dp-h740dp-xhdpi") fun papersIelts() = papers("8_papers_ielts", vn.noteri.core.model.PaperGroup.IELTS)
    @Test fun paperPicker() = shot("9_paper_picker", false) {
        Box(Modifier.fillMaxSize().background(NoteriTheme.colors.surface).padding(20.dp)) { vn.noteri.feature.library.PaperPicker(Paper(PaperStyle.CORNELL), {}, showSize = true) }
    }

    /** The user's own look: Dịu with an olive palette. */
    private fun settings(name: String, page: vn.noteri.feature.settings.SettingsPage) {
        val prefs = vn.noteri.feature.settings.AppPrefs(theme = vn.noteri.feature.settings.ThemeMode.Dark, dim = true, palette = 6)
        rule.setContent { NoteriTheme(look = vn.noteri.core.data.settings.ThemeRepository.look(prefs, true), dark = true) {
            vn.noteri.feature.settings.SettingsContent(vn.noteri.feature.settings.SettingsModel(prefs = prefs), vn.noteri.feature.settings.SettingsActions(), {}, page)
        } }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p40_$name.png")
    }
    @Test @Config(qualifiers = "w360dp-h1200dp-xhdpi") fun settingsHome() = settings("10_settings", vn.noteri.feature.settings.SettingsPage.Root)
    @Test @Config(qualifiers = "w360dp-h1200dp-xhdpi") fun settingsLibrary() = settings("11_settings_library", vn.noteri.feature.settings.SettingsPage.Library)
    @Test @Config(qualifiers = "w360dp-h700dp-xhdpi") fun settingsSearch() {
        rule.setContent { NoteriTheme(dark = false) { androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().background(NoteriTheme.colors.bg).padding(20.dp)) {
            vn.noteri.feature.settings.SettingsSearch("lệch bút", {}, autoFocus = false) {}
        } } }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/p40_12_settings_search.png")
    }

    @Test fun newFolder() = shot("5_new_folder", false) {
        Box(Modifier.fillMaxSize().background(NoteriTheme.colors.surface).padding(20.dp)) { NewFolderBody(2, { _, _, _ -> }, initialName = "Sinh học 12") }
    }
}
