package vn.noteri

import android.graphics.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.feature.library.DragState
import vn.noteri.feature.library.thumbs.ThumbCache

/** P36: covers come from memory under the disk freshness rule, and a dropped order never jumps back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class P36SmoothTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun doc(id: String, updatedAt: Long = 1L) =
        Doc(id, null, DocKind.NOTEBOOK, id, Paper(), pageCount = 1, lastPage = 0, sort = 0, createdAt = 1L, updatedAt = updatedAt, openedAt = 1L)

    @Test fun coverIsFreshUntilTheDocChanges() {
        val f = tmp.newFile("a.webp").apply { setLastModified(10_000L) }
        ThumbCache.put("a", Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888), f)
        assertNotNull(ThumbCache.fresh(doc("a", updatedAt = 10_000L)))
        assertNull(ThumbCache.fresh(doc("a", updatedAt = 10_001L)))
        assertNotNull("an old cover still shows while the new one loads", ThumbCache.any("a"))
        ThumbCache.remove("a")
        assertNull(ThumbCache.any("a"))
    }

    @Test fun droppedOrderHoldsUntilTheDatabaseReportsIt() {
        val d = DragState()
        val docs = listOf(doc("a"), doc("b"), doc("c"))
        d.hold(listOf("c", "a", "b"))
        assertEquals(listOf("c", "a", "b"), d.order(docs).map { it.id })
        assertEquals("a new doc is never hidden by a held order", 4, d.order(docs + doc("d")).size)
        d.settle()
        assertEquals(listOf("a", "b", "c"), d.order(docs).map { it.id })
    }
}
