package vn.noteri

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.library.sortedBy
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocFilter
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.library.FolderScreen
import vn.noteri.feature.library.LibraryActions
import vn.noteri.feature.library.LibraryData
import vn.noteri.feature.library.LibraryScreen
import vn.noteri.feature.library.PaperPicker

/** Messy data: 40 docs with long Vietnamese titles, mixed paper/kinds, 5 folders (one with a 60-char name). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P03ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val titles = listOf(
        "Giải tích 1 — Đạo hàm riêng và tích phân bội", "Ghi chú họp nhóm", "Nguyễn Thị Ánh – bài tập về nhà tuần 12",
        "Đề cương ôn tập Triết học Mác – Lênin", "Sổ tay lập trình Kotlin", "Vật lý đại cương: dao động và sóng cơ",
        "Kế hoạch ôn thi học kỳ", "Nhật ký", "Hóa hữu cơ — phản ứng thế electrophin",
    )
    private val kinds = listOf(DocKind.NOTEBOOK, DocKind.NOTEBOOK, DocKind.PDF, DocKind.NOTE)
    private val styles = PaperStyle.entries
    private val sizes = listOf(PaperSize.A4, PaperSize.A5, PaperSize.SQUARE, PaperSize.A4, PaperSize.LETTER)

    private val folders = listOf(
        "Đại học", "Dự án cá nhân", "Công việc", "Sách và tài liệu tham khảo cho kỳ thi tốt nghiệp quan trọng năm cuối", "Du lịch",
    ).mapIndexed { i, n -> Folder("f$i", null, n, i, i.toLong(), 0, 0) }

    private val docs = List(40) { i ->
        val kind = kinds[i % kinds.size]
        Doc("d$i", folders.getOrNull(i % 7)?.id, kind, titles[i % titles.size],
            Paper(styles[i % styles.size], if (kind == DocKind.NOTE) PaperSize.SQUARE else sizes[i % sizes.size], i % 6),
            pageCount = 1 + i % 30, lastPage = 0, sort = i.toLong(), createdAt = 1_760_000_000_000L + i * 86_400_000L,
            updatedAt = 1_760_000_000_000L + i * 3_600_000L, openedAt = 0)
    }
    private val data = LibraryData(folders, docs, loaded = true)
    private val actions = LibraryActions({}, {}, {})

    private fun shot(name: String, dark: Boolean, fontScale: Float = 1f, content: @Composable () -> Unit) {
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) { NoteriTheme(dark = dark) { content() } }
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test fun library360Light() = shot("p03_library_360_light", false) {
        LibraryScreen(data, docs.sortedBy(SortMode.RECENT_EDIT), DocFilter.ALL, 2, {}, {}, {}, {}, actions, bottomPadding = 120.dp)
    }

    @Test fun library360DarkFont13() = shot("p03_library_360_dark_font13", true, 1.3f) {
        LibraryScreen(data, docs.sortedBy(SortMode.RECENT_EDIT), DocFilter.ALL, 2, {}, {}, {}, {}, actions, bottomPadding = 120.dp)
    }

    @Test fun folder360Light() = shot("p03_folder_360_light", false) {
        val f = folders[3]
        val data = data.copy(folders = folders + Folder("sub", f.id, "Giáo trình", 1, 9, 0, 0))
        FolderScreen(f.id, data, SortMode.RECENT_EDIT, 2, {}, {}, actions, bottomPadding = 120.dp)
    }

    @Test fun paperPicker360Dark() = shot("p03_paper_picker_360_dark", true) {
        Box(Modifier.fillMaxSize().background(NoteriTheme.colors.surface).padding(20.dp)) {
            PaperPicker(Paper(PaperStyle.LINED, PaperSize.A4, 1), {}, showSize = true)
        }
    }
}
