package vn.noteri

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocFilter
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper
import vn.noteri.feature.library.FolderScreen
import vn.noteri.feature.library.LibraryActions
import vn.noteri.feature.library.LibraryData
import vn.noteri.feature.library.LibraryScreen
import vn.noteri.feature.library.Target

/** P37: folders and docs in the library are dragged with a finger; ids say what the screen asked for. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xhdpi")
class P37LibraryDragTest {
    @get:Rule val rule = createComposeRule()
    private val log = ArrayList<String>()
    private val folders = List(6) { Folder("f$it", null, "Môn $it", it, it.toLong(), 0, 0) } + List(3) { Folder("s$it", "f0", "Chương $it", it, 10L + it, 0, 0) }
    private fun doc(i: Int, folder: String?) = Doc("d$i", folder, DocKind.NOTEBOOK, "Trang $i", Paper(), 1, 0, i.toLong(), 1L, 1L, 0)
    private val actions = LibraryActions(
        onOpenDoc = { log += "open $it" }, onOpenFolder = { log += "openFolder $it" },
        onMenu = { log += "menu " + when (it) { is Target.OfDoc -> it.doc.id; is Target.OfFolder -> it.folder.id } },
        onReorder = { log += "docs $it" }, onMoveDoc = { d, f -> log += "$d into $f" }, onMoveUp = { log += "up $it" },
        onReorderFolders = { ids -> log += "folders $ids"; data = data.copy(folders = ids.mapIndexed { i, id -> data.folders.first { it.id == id }.copy(sort = i.toLong()) } + data.folders.filter { it.id !in ids }) },
        onMoveFolder = { a, b -> log += "$a into $b" }, onMoveFolderUp = { log += "folder up $it" },
    )
    private var data by mutableStateOf(LibraryData(folders, List(4) { doc(it, null) } + doc(9, "f0"), loaded = true))

    private fun home() = rule.setContent {
        NoteriTheme(dark = false) { LibraryScreen(data, data.docs.filter { it.folderId == null }, DocFilter.ALL, 2, {}, {}, {}, {}, actions, bottomPadding = 120.dp, showRecent = false) }
    }
    private fun folder() = rule.setContent { NoteriTheme(dark = false) { FolderScreen("f0", data, SortMode.MANUAL, 2, {}, {}, actions, bottomPadding = 120.dp) } }

    /** The title under the cover (the blank cover repeats it). */
    private fun at(text: String): Offset = rule.onAllNodesWithText(text, useUnmergedTree = true).onLast().fetchSemanticsNode().boundsInRoot.center
    /** Centre of the pocket whose name is [text]; the name sits in its lower half. */
    private fun pocket(text: String): Offset = rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.center
    private fun width(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.width

    private fun drag(from: Offset, to: Offset, hold: Long = 0) {
        rule.onNode(isRoot()).performTouchInput {
            down(from); advanceEventTime(700)
            for (i in 1..12) moveTo(from + (to - from) * (i / 12f), 16)
        }
        if (hold > 0) rule.mainClock.advanceTimeBy(hold)
        rule.onNode(isRoot()).performTouchInput { up() }
        rule.waitForIdle()
    }

    @Test fun aFolderMovesBesideAnotherOnTheShelf() {
        home()
        drag(pocket("Môn 0"), pocket("Môn 1") + Offset(width("Môn 1") * 0.4f, 0f))
        assertEquals(listOf("folders [f1, f0, f2, f3, f4, f5]"), log)
        assertTrue("it rests in its new place", pocket("Môn 0").x > pocket("Môn 1").x)
    }

    @Test fun theMiddleOfAFolderTakesAnotherFolderIn() {
        home()
        drag(pocket("Môn 0"), pocket("Môn 1"))
        assertEquals(listOf("f0 into f1"), log)
    }

    @Test fun aDocDropsOnAFolderOfTheShelf() {
        home()
        drag(at("Trang 0"), pocket("Môn 1"))
        assertEquals(listOf("d0 into f1"), log)
    }

    @Test fun theShelfScrollsWhileADocIsHeldAtItsEdge() {
        home()
        val y = pocket("Môn 1").y
        val right = rule.onNode(isRoot()).fetchSemanticsNode().size.width - 60f
        drag(at("Trang 0"), Offset(right, y), hold = 3_000)
        assertEquals(listOf("d0 into f5"), log)
    }

    @Test fun aLongPressPicksUpTheCellUnderTheFingerEvenAtItsBottom() {
        home()
        val title = at("Trang 0")
        rule.onNode(isRoot()).performTouchInput { down(title); advanceEventTime(700); up() }
        rule.waitForIdle()
        assertEquals("menu of the pressed page, and it did not open", listOf("menu d0"), log)
        rule.onNode(isRoot()).performTouchInput { down(pocket("Môn 1")); advanceEventTime(700); up() }
        rule.waitForIdle()
        assertEquals(listOf("menu d0", "menu f1"), log)
    }

    @Test fun insideAFolderPocketsReorderAndGoUp() {
        folder()
        drag(pocket("Chương 0"), pocket("Chương 1") + Offset(width("Chương 1") * 0.4f, 0f))
        assertEquals(listOf("folders [s1, s0, s2]"), log)
        log.clear()
        drag(pocket("Chương 2"), Offset(pocket("Chương 2").x, 10f))
        assertEquals("folder up s2", log.last())
    }
}
