package vn.noteri

import org.junit.Assert.assertEquals
import vn.noteri.nav.home.pagerPosition
import vn.noteri.nav.home.tabProximity
import org.junit.Test

class TabMathTest {
    @Test fun positionFollowsOffsetAndClamps() {
        assertEquals(0.4f, pagerPosition(0, 0.4f, 2), 1e-6f)
        assertEquals(1f, pagerPosition(1, 0.3f, 2), 1e-6f)
        assertEquals(0f, pagerPosition(0, -0.3f, 2), 1e-6f)
    }

    @Test fun proximityIsContinuous() {
        assertEquals(1f, tabProximity(0f, 0), 1e-6f)
        assertEquals(0.5f, tabProximity(0.5f, 0), 1e-6f)
        assertEquals(0.5f, tabProximity(0.5f, 1), 1e-6f)
        assertEquals(0f, tabProximity(0f, 1), 1e-6f)
    }
}
