package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Test
import vn.noteri.core.design.AdaptiveCells

class P32LayoutTest {
    @Test fun gridAddsColumnsOnlyWhenWide() {
        // px at density 1: portrait phone 357 wide → 2 columns, landscape 780 → 4, user's 3 stays the minimum.
        assertEquals(2, AdaptiveCells.columnsFor(357, 14, 172, 2))
        assertEquals(4, AdaptiveCells.columnsFor(780, 14, 172, 2))
        assertEquals(3, AdaptiveCells.columnsFor(357, 14, 120, 3))
        assertEquals(5, AdaptiveCells.columnsFor(780, 14, 120, 3))
    }
}
