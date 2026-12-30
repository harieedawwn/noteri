package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import vn.noteri.core.design.FolderIcons
import vn.noteri.core.design.IconGroup

/** v6: subject icons and their name hints. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class P40LibraryTest {
    private fun first(name: String) = FolderIcons.suggest(name, 1).firstOrNull()?.label

    @Test fun folderNamesFindTheirIcon() {
        assertEquals("Bình tam giác", first("Hoá 12"))
        assertEquals("Bình tam giác", first("HÓA HỌC"))
        assertEquals("Nguyên tử", first("Vật lí 11"))
        assertEquals("Phép tính", first("Toán thầy Nam"))
        assertEquals("Địa cầu", first("Địa lý"))
        assertEquals("Thành cổ", first("Lịch sử 12"))
        assertEquals("Dịch", first("IELTS"))
        assertEquals("Mã", first("Tin học"))
        assertEquals(null, first("Linh tinh"))
        assertEquals(null, first(""))
    }

    @Test fun everyIconIsDrawableAndStoredIndicesAreStable() {
        assertTrue(FolderIcons.choices.size >= 90)
        for (i in FolderIcons.choices) assertNotNull(i.label, FolderIcons.of(i.index))
        for (g in IconGroup.entries) assertTrue(g.name, FolderIcons.choices.count { it.group == g } >= 5)
        assertEquals("the first new icon stays at 25", 25, FolderIcons.choices.first().index)
        assertEquals("folders made before v6 keep their star", "star", FolderIcons.of(2)!!.name)
    }
}
