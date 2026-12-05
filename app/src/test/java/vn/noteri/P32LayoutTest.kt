package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.design.AdaptiveCells
import vn.noteri.core.design.CreateToneMath
import vn.noteri.core.design.Palettes
import vn.noteri.core.design.Tone
import vn.noteri.core.design.AccentPalette

class P32LayoutTest {
    @Test fun gridAddsColumnsOnlyWhenWide() {
        // px at density 1: portrait phone 357 wide → 2 columns, landscape 780 → 4, user's 3 stays the minimum.
        assertEquals(2, AdaptiveCells.columnsFor(357, 14, 172, 2))
        assertEquals(4, AdaptiveCells.columnsFor(780, 14, 172, 2))
        assertEquals(3, AdaptiveCells.columnsFor(357, 14, 120, 3))
        assertEquals(5, AdaptiveCells.columnsFor(780, 14, 120, 3))
    }

    @Test fun createTonesStayDistinctAndReadableInEveryLook() {
        for (tone in Tone.entries) for (p in 0 until 13) {
            val c = Palettes.look(tone, p, 150f, 0.6f).colors
            val t = CreateToneMath.tones(c)
            val list = listOf(t.page, t.audio, t.note, t.pdf, t.image, t.folder)
            for (i in list.indices) for (j in i + 1 until list.size) {
                val a = CreateToneMath.toOklab(list[i]); val b = CreateToneMath.toOklab(list[j])
                val d = Math.hypot((a[1] - b[1]).toDouble(), (a[2] - b[2]).toDouble())
                assertTrue("tone $tone palette $p kinds $i/$j too close ($d)", d > 0.05)
            }
            // The tile art stays visible on the sheet: tints differ from the surface.
            for (x in list) assertTrue("tone $tone palette $p", AccentPalette.contrast(x, c.surface) > 1.5f)
        }
    }
}
