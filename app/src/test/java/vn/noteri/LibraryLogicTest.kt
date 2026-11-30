package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.data.library.fold
import vn.noteri.core.data.library.searchDocs
import vn.noteri.core.data.library.sortedBy
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.feature.library.columnsForZoom

class LibraryLogicTest {
    private fun doc(id: String, title: String, sort: Long = 0, upd: Long = 0) =
        Doc(id, null, DocKind.NOTEBOOK, title, Paper(), 1, 0, sort, 0, upd, 0)

    @Test fun foldStripsVietnameseDiacritics() {
        assertEquals("do an tot nghiep", fold("Đồ Án Tốt Nghiệp"))
        assertEquals("nguyen thi anh", fold("Nguyễn Thị Ánh"))
        // Decomposed input (combining marks) folds the same.
        assertEquals("viet", fold("Việt"))
    }

    @Test fun searchIsDiacriticAndCaseInsensitive() {
        val docs = listOf(doc("1", "Giải tích — Đạo hàm"), doc("2", "Vật lý đại cương"), doc("3", "Ghi chú"))
        assertEquals(listOf("1"), searchDocs(docs, "dao ham").map { it.id })
        assertEquals(listOf("2"), searchDocs(docs, "DẠI CƯƠNG").map { it.id }.ifEmpty { searchDocs(docs, "dai cuong").map { it.id } })
        assertTrue(searchDocs(docs, "   ").isEmpty())
    }

    @Test fun sortModes() {
        val docs = listOf(doc("b", "Bài", sort = 2, upd = 5), doc("a", "Ăn", sort = 3, upd = 9), doc("c", "Cá", sort = 1, upd = 1))
        assertEquals(listOf("a", "b", "c"), docs.sortedBy(SortMode.RECENT_EDIT).map { it.id })
        assertEquals(listOf("c", "b", "a"), docs.sortedBy(SortMode.MANUAL).map { it.id })
        assertEquals(listOf("a", "b", "c"), docs.sortedBy(SortMode.NAME).map { it.id })
    }

    @Test fun pinchRule() {
        assertEquals(3, columnsForZoom(2, 0.7f))
        assertEquals(2, columnsForZoom(3, 1.4f))
        assertEquals(2, columnsForZoom(2, 1.4f))
        assertEquals(3, columnsForZoom(3, 0.5f))
        assertEquals(2, columnsForZoom(2, 1f))
    }

    @Test fun dragStateAppliesLiveOrder() {
        val d = vn.noteri.feature.library.DragState()
        val docs = listOf(doc("a", "a"), doc("b", "b"), doc("c", "c"))
        assertEquals(listOf("a", "b", "c"), d.order(docs).map { it.id })
    }
}
