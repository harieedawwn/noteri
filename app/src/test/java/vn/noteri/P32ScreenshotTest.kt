package vn.noteri

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.feature.settings.AppPrefs
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.feature.settings.ThemeMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Palettes
import vn.noteri.core.design.Tone
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.EditorContent
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.tools.PenTool
import vn.noteri.feature.editor.ui.BrushColors
import vn.noteri.feature.editor.ui.BrushPanel
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.PageInk
import vn.noteri.feature.library.CreateTiles
import vn.noteri.core.model.DocFilter
import vn.noteri.feature.library.LibraryActions
import vn.noteri.feature.library.LibraryData
import vn.noteri.feature.library.LibraryScreen
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.core.data.library.sortedBy
import vn.noteri.core.data.library.SortMode
import vn.noteri.feature.settings.SettingsActions
import vn.noteri.feature.settings.SettingsContent
import vn.noteri.feature.settings.SettingsModel
import vn.noteri.feature.settings.SettingsPage

/** P32: compact sizes and phone landscape (851×393) vs portrait (393×851). Budget: 10 shots. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class P32ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val titles = listOf("Giải tích 1 — Đạo hàm riêng và tích phân bội", "Ghi chú họp nhóm", "Đề cương ôn tập Triết học Mác – Lênin",
        "Vật lý đại cương: dao động và sóng cơ", "Hóa hữu cơ — phản ứng thế electrophin", "Nhật ký")
    private val folders = listOf("Đại học", "Sách và tài liệu tham khảo cho kỳ thi tốt nghiệp", "Du lịch")
        .mapIndexed { i, n -> Folder("f$i", null, n, i, i.toLong(), 0, 0) }
    private val docs = List(120) { i ->
        val kind = listOf(DocKind.NOTEBOOK, DocKind.PDF, DocKind.NOTE)[i % 3]
        Doc("d$i", null, kind, titles[i % titles.size],
            Paper(PaperStyle.entries[i % PaperStyle.entries.size], if (kind == DocKind.NOTE) PaperSize.SQUARE else PaperSize.A4, i % 6),
            pageCount = 1 + i % 30, lastPage = 0, sort = i.toLong(), createdAt = 1_760_000_000_000L + i * 86_400_000L,
            updatedAt = 1_760_000_000_000L + i * 3_600_000L, openedAt = 0)
    }

    private fun shot(name: String, tone: Tone = Tone.Light, palette: Int = 0, font: Float = 1f, after: () -> Unit = {}, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = true
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, font)) {
                NoteriTheme(dark = tone != Tone.Light, look = Palettes.look(tone, palette, 150f, 0.6f)) { content() }
            }
        }
        rule.mainClock.advanceTimeBy(1500)
        rule.waitForIdle()
        after()
        rule.waitForIdle()
        captureScreenRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Composable private fun library() {
        val data = LibraryData(folders, docs, loaded = true)
        LibraryScreen(data, docs.sortedBy(SortMode.RECENT_EDIT), DocFilter.ALL, 2, {}, {}, {}, {}, LibraryActions({}, {}, {}), bottomPadding = 120.dp)
    }

    @Composable private fun create() = NoteriSheet({}, "Thêm mới") { CreateTiles({}, {}, {}, {}, {}, {}) }

    private val noop = object : SurfaceCallbacks {
        override fun commit(page: Int, stroke: InkStroke) = Unit
        override fun eraseLive(page: Int, ids: Set<Long>) = Unit
        override fun eraseEnd() = Unit
        override fun undo() = Unit
        override fun redo() = Unit
        override fun visiblePage(page: Int) = Unit
        override fun stylusSeen() = Unit
    }

    @Composable private fun editor() {
        val ui = EditorUi(loading = false, title = "Dao động điều hoà và sóng cơ học — ôn tập chương 1", paper = Paper(PaperStyle.LINED, colorIndex = 1),
            pageCount = 3, toolId = "pen", dockCompact = false, ink = InkSettings())
        EditorContent(ui, InkDocument(listOf(PageInk(emptyList())), initialObjects = listOf(emptyList())), noop, "d1", {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w393dp-h851dp-port-xxhdpi") fun libraryPortrait() = shot("p32_library_port") { library() }
    @Test @Config(qualifiers = "w851dp-h393dp-land-xxhdpi") fun libraryLandscape() = shot("p32_library_land", Tone.Dark, font = 1.3f) { library() }
    @Test @Config(qualifiers = "w393dp-h851dp-port-xxhdpi") fun editorPortrait() = shot("p32_editor_port") { editor() }
    @Test @Config(qualifiers = "w851dp-h393dp-land-xxhdpi") fun editorLandscape() = shot("p32_editor_land", Tone.Dim, palette = 4) { editor() }
    @Test @Config(qualifiers = "w393dp-h851dp-port-xxhdpi") fun createLightPortrait() = shot("p32_create_light_port") { create() }
    @Test @Config(qualifiers = "w851dp-h393dp-land-xxhdpi") fun createDimLandscape() = shot("p32_create_dim_land", Tone.Dim, palette = 4) { create() }
    @Test @Config(qualifiers = "w851dp-h393dp-land-xxhdpi") fun createDarkLandscape() = shot("p32_create_dark_land", Tone.Dark, font = 1.3f) { create() }
    @Test @Config(qualifiers = "w393dp-h851dp-port-xxhdpi") fun createPalettePortrait() = shot("p32_create_palette_port", Tone.Light, palette = 7) { create() }
    @Test @Config(qualifiers = "w851dp-h393dp-land-xxhdpi") fun brushLandscape() = shot("p32_brush_land") {
        BrushPanel(PenTool, BrushPref(0, 4f), {}, BrushColors(recent = listOf(1, 2, 3)))
    }
    @Test @Config(qualifiers = "w851dp-h393dp-land-xxhdpi") fun settingsEndLandscape() = shot("p32_settings_end_land", Tone.Light, palette = 3,
        after = { repeat(4) { rule.onRoot().performTouchInput { swipeUp() } } }) {
        val m = SettingsModel(prefs = AppPrefs(theme = ThemeMode.Light, palette = 3, hue = 150f, strength = 0.6f), ink = InkSettings(),
            widgets = 3, weekColors = listOf(3, null, 9, null, null, 1, null), todayIndex = 2, calendarLinked = true, updateAvailable = true, version = "0.32.0")
        SettingsContent(m, SettingsActions(), onBack = {}, startPage = SettingsPage.Root)
    }
}
