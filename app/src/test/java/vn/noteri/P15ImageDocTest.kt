package vn.noteri

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.EditorContent
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.pdf.ImageBackdrop
import vn.noteri.feature.pdf.ImageGeom
import vn.noteri.feature.pdf.PageGeom

/** Photo documents: page geometry from the photo, "image:<id>" backgrounds, and the editor showing the photo. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class P15ImageDocTest {
    @get:Rule val rule = createComposeRule()

    @Test fun pageSizeFollowsPhotoAspectAtA4Width() {
        val (w, h) = ImageGeom.pageSize(4000, 3000)
        assertEquals(595f, w, 0.01f); assertEquals(446.25f, h, 0.01f)
        val (pw, ph) = ImageGeom.pageSize(1200, 2400)
        assertEquals(595f, pw, 0.01f); assertEquals(1190f, ph, 0.01f)
        assertEquals(595f * 297f / 210f, ImageGeom.pageSize(0, 0).second, 0.01f)
    }

    @Test fun backgroundRoundTrip() {
        val g = PageGeom.fromBackground(595f, 446f, "image:abc123", 0)
        assertEquals("abc123", g.image); assertFalse(g.blank)
        assertEquals("image:abc123", g.background())
        // Legacy import: extension-less file id.
        assertEquals("image:main", PageGeom.fromBackground(595f, 446f, "image:main", 0).background())
        // A blank page inserted after a photo page is plain paper, not a second photo.
        assertEquals("paper", g.copy(src = -1).background())
        assertEquals("pdf:3", PageGeom.fromBackground(612f, 792f, "pdf:3", 3).background())
    }

    @Test fun backdropDrawsPhotoAndSkipsBlankPages() {
        val photo = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888).also { it.eraseColor(0xFF2E7D32.toInt()) }
        val geom = listOf(PageGeom(595f, 446f, 0, "p"), PageGeom(595f, 446f, -1, "p"))
        val b = ImageBackdrop(geom, CoroutineScope(Dispatchers.Main.immediate), { photo })
        val out = Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        assertTrue(b.draw(c, 0, 0f, 0f, 80f, 60f))      // starts the load, paper only for now
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        Thread.sleep(200); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(b.draw(c, 0, 0f, 0f, 80f, 60f))
        assertEquals(0xFF2E7D32.toInt(), out.getPixel(40, 30))
        assertFalse(b.draw(c, 1, 0f, 0f, 80f, 60f))     // inserted blank page
        assertFalse(b.draw(c, 5, 0f, 0f, 80f, 60f))
        b.close()
    }

    private val noop = object : SurfaceCallbacks {
        override fun commit(page: Int, stroke: InkStroke) = Unit
        override fun eraseLive(page: Int, ids: Set<Long>) = Unit
        override fun eraseEnd() = Unit
        override fun undo() = Unit
        override fun redo() = Unit
        override fun visiblePage(page: Int) = Unit
        override fun stylusSeen() = Unit
        override fun drawing(active: Boolean) = Unit
    }

    /** A fake photo of a whiteboard-ish scene so the page background is easy to recognise. */
    private fun photo(): Bitmap {
        val bmp = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(0xFFDCE6D5.toInt())
        p.color = 0xFF6B8F71.toInt(); c.drawRect(0f, 600f, 1200f, 900f, p)
        p.color = 0xFFF4F1E8.toInt(); c.drawRect(160f, 120f, 1040f, 560f, p)
        p.color = 0xFF2B3A55.toInt(); p.textSize = 64f; p.isFakeBoldText = true
        c.drawText("Bảng giải bài tập Vật lý", 220f, 260f, p)
        p.isFakeBoldText = false; p.textSize = 44f
        c.drawText("v = v₀ + at  ·  s = v₀t + ½at²", 220f, 360f, p)
        return bmp
    }

    @Test fun photoEditorLight() = photoEditor(false, "p15_photo_editor_light")
    @Test fun photoEditorDark() = photoEditor(true, "p15_photo_editor_dark")

    private fun photoEditor(dark: Boolean, name: String) {
        val (w, h) = ImageGeom.pageSize(1200, 900)
        val doc = InkDocument(listOf(PageInk(emptyList())), listOf(PageGeom(w, h, 0, "p")))
        val shot = photo()
        val decoded = java.util.concurrent.atomic.AtomicBoolean(false)
        val backdrop = ImageBackdrop(doc.geom!!, CoroutineScope(Dispatchers.Main.immediate), { decoded.set(true); shot }, decodeContext = Dispatchers.Main.immediate)
        val ui = EditorUi(loading = false, title = "Ảnh bảng — lớp 12A3, thầy Nguyễn Thị Hồng Ánh", paper = Paper(), pageCount = 1, page = 0, pdf = true)
        rule.setContent {
            NoteriTheme(dark = dark) {
                EditorContent(ui, doc, noop, "d1", {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, backdrop)
            }
        }
        var tries = 0
        while (!decoded.get() && tries++ < 100) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            rule.waitForIdle(); Thread.sleep(50)
        }
        // postInvalidateOnAnimation needs the Choreographer clock to move, or the capture shows the pre-load frame.
        repeat(10) { org.robolectric.shadows.ShadowLooper.idleMainLooper(40, java.util.concurrent.TimeUnit.MILLISECONDS); rule.waitForIdle(); Thread.sleep(30) }
        val probe = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { backdrop.draw(Canvas(probe), 0, 0f, 0f, 40f, 30f); backdrop.onChange() }
        repeat(5) { org.robolectric.shadows.ShadowLooper.idleMainLooper(40, java.util.concurrent.TimeUnit.MILLISECONDS); rule.waitForIdle(); Thread.sleep(30) }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        org.junit.Assert.assertTrue("photo was never decoded", decoded.get())
        // The backdrop itself must have the photo by now (paper is white, the photo is not).
        org.junit.Assert.assertNotEquals("backdrop still draws plain paper; error=${backdrop.error} cause=${backdrop.error?.stackTraceToString()?.take(600)}", android.graphics.Color.WHITE, probe.getPixel(20, 15))
    }
}
