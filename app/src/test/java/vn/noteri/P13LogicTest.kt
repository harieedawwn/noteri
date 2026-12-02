package vn.noteri

import android.graphics.Matrix
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.down
import androidx.compose.ui.test.up
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.data.settings.InkPrefs
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.PenOffset
import vn.noteri.feature.calibrate.CalibrateContent
import vn.noteri.feature.calibrate.CalibrationSession
import vn.noteri.feature.calibrate.CalibrationStatus
import vn.noteri.feature.editor.input.InkInput
import vn.noteri.feature.library.FolderUi
import vn.noteri.feature.library.LibraryData
import vn.noteri.feature.library.folderUis
import vn.noteri.feature.settings.SmoothingPreview
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper

/** P13: calibration is saved at once and read live by the editor; folder pockets show subfolders + newest docs; smoothing preview. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P13LogicTest {
    @get:Rule val rule = createComposeRule()

    private val centre = Offset(540f, 1200f)

    @Test fun statusPrefersStylusThenFinger() {
        val on = PenOffset().nudged(3.5f, -6f)
        assertNull(CalibrationStatus.of(PenOffset.Identity, PenOffset.Identity, centre))
        val s = CalibrationStatus.of(on, PenOffset().nudged(1f, 1f), centre)!!
        assertFalse(s.finger); assertEquals(3.5f, s.dx, 0.01f); assertEquals(-6f, s.dy, 0.01f)
        val f = CalibrationStatus.of(PenOffset.Identity, on, centre)!!
        assertTrue(f.finger)
        assertEquals("+3,5", CalibrationSession.signed(s.dx)); assertEquals("−6,0", CalibrationSession.signed(s.dy))
    }

    @Test fun smootherSettingMeansSmootherStroke() {
        val r = listOf(0f, 0.5f, 1f).map { SmoothingPreview.roughness(SmoothingPreview.points(it)) }
        assertTrue("roughness should fall: $r", r[0] > r[1] && r[1] > r[2])
    }

    @Test fun savedOffsetReachesEditorInputWithoutRestart() = runBlocking {
        val prefs = InkPrefs(ApplicationProvider.getApplicationContext())
        assertNull(InkInput.matrixOf(prefs.flow.first().stylusOffset, Matrix()))
        prefs.setOffset(true, PenOffset().nudged(3.5f, -6f))
        // The editor collects this same flow (EditorViewModel), so the next emission already carries the offset.
        val m = InkInput.matrixOf(prefs.flow.first().stylusOffset, Matrix())
        assertNotNull(m)
        val pts = floatArrayOf(100f, 100f); m!!.mapPoints(pts)
        assertEquals(103.5f, pts[0], 0.01f); assertEquals(94f, pts[1], 0.01f)
        prefs.setOffset(true, PenOffset.Identity)
        assertNull(InkInput.matrixOf(prefs.flow.first().stylusOffset, Matrix()))
    }

    @Test fun nudgeThenDoneSavesImmediately() {
        val saved = mutableListOf<Pair<Boolean, PenOffset>>()
        var back = 0
        rule.setContent { NoteriTheme(dark = false) { CalibrateContent(PenOffset().nudged(0f, 0f), PenOffset.Identity, { back++ }, { s, o -> saved += s to o }, startStep = 1) } }
        rule.onNodeWithContentDescription("Dời phải").performTouchInput { down(center); up() }
        rule.onNodeWithText("Xong").performClick()
        rule.waitForIdle()
        assertTrue("nothing saved", saved.isNotEmpty())
        val (stylus, o) = saved.last()
        assertFalse("finger tab is the default", stylus); assertTrue(o.enabled); assertEquals(0.5f, o.c, 0.001f)
    }

    @Test fun folderUiCountsSubfoldersPagesAndPicksNewestDocs() {
        val folders = listOf(
            Folder("a", null, "Toán", 0, 0, 0, 0), Folder("b", "a", "Đại số", 1, 0, 0, 0), Folder("c", "a", "Hình", 2, 1, 0, 0),
            Folder("d", "b", "Sâu", 3, 0, 0, 0), Folder("e", null, "Trống", 4, 1, 0, 0),
        )
        fun doc(id: String, f: String, pages: Int, at: Long) = Doc(id, f, DocKind.NOTEBOOK, id, Paper(), pages, 0, 0, 0, at, 0)
        val data = LibraryData(folders, listOf(doc("x", "a", 3, 10), doc("y", "d", 4, 30), doc("z", "c", 5, 20)), loaded = true)
        val ui = folderUis(data, null)
        val toan = ui.first { it.folder.id == "a" }
        assertEquals(listOf(1, 2), toan.subColors); assertEquals(2, toan.subCount); assertEquals(12, toan.pageTotal)
        assertEquals(listOf("y", "z"), toan.peekDocs.map { it.id })
        val empty: FolderUi = ui.first { it.folder.id == "e" }
        assertEquals(0, empty.subCount); assertEquals(0, empty.pageTotal); assertTrue(empty.peekDocs.isEmpty())
    }
}
