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

    private val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    private fun ids(q: String) = vn.noteri.feature.settings.SettingsIndex.search(q, { ctx.getString(it.title) }, { ctx.getString(it.title) }).map { it.id }

    @Test fun settingsAreFoundByEverydayWords() {
        assertEquals("calibrate", ids("lệch bút").first())
        assertEquals("theme", ids("nền tối").first())
        assertEquals("dock_size", ids("toolbar").first())
        assertTrue("smooth_mode" in ids("lag"))
        assertEquals("a typo still lands", "gestures", ids("hoan tca").first())
        assertTrue(ids("xyzxyz").isEmpty())
        val near = vn.noteri.feature.settings.SettingsIndex.nearest("rung bàn cờ", { ctx.getString(it.title) }, { ctx.getString(it.title) })
        assertTrue(near.map { it.id }.toString(), near.any { it.id == "haptics" })
    }

    @Test fun everySettingsPageSuggestsRowsFromElsewhere() {
        for (p in vn.noteri.feature.settings.SettingsPage.entries) if (p != vn.noteri.feature.settings.SettingsPage.Root) {
            val r = vn.noteri.feature.settings.SettingsIndex.related(p)
            assertTrue(p.name, r.size == 3 && r.none { it.page == p })
        }
    }

    @Test fun formsBringTheirOwnSizeAndRowsStayOnOneRhythm() {
        val small = vn.noteri.core.model.Paper(size = vn.noteri.core.model.PaperSize.A5, density = vn.noteri.core.model.PaperDensity.TIGHT)
        val exam = small.with(vn.noteri.core.model.PaperStyle.EXAM_THPT)
        assertEquals(vn.noteri.core.model.PaperSize.A4, exam.size); assertEquals(vn.noteri.core.model.PaperDensity.NORMAL, exam.density)
        assertEquals("a plain pattern keeps the page", vn.noteri.core.model.PaperSize.A5, small.with(vn.noteri.core.model.PaperStyle.OLY).size)
        assertEquals("stored names never move", listOf("BLANK", "LINED", "GRID", "DOTS"), vn.noteri.core.model.PaperStyle.entries.take(4).map { it.name })
    }
}
