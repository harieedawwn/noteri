package vn.noteri.feature.audio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import vn.noteri.feature.audio.RecGesture.Outcome
import vn.noteri.feature.audio.RecGesture.Zone

class RecGestureTest {
    @Test fun zonesUse56dp() {
        assertEquals(Zone.None, RecGesture.zone(55.9f))
        assertEquals(Zone.None, RecGesture.zone(-55.9f))
        assertEquals(Zone.Lock, RecGesture.zone(56f))
        assertEquals(Zone.Cancel, RecGesture.zone(-56f))
    }
    @Test fun releaseRules() {
        assertEquals(Outcome.Cancel, RecGesture.release(Zone.Cancel, 5_000))
        assertEquals(Outcome.Cancel, RecGesture.release(Zone.Cancel, 100))
        assertEquals(Outcome.Lock, RecGesture.release(Zone.Lock, 5_000))
        assertEquals(Outcome.Lock, RecGesture.release(Zone.None, 319))
        assertEquals(Outcome.Save, RecGesture.release(Zone.None, 320))
    }
    @Test fun thresholds() {
        assertEquals(140L, RecGesture.HOLD_DELAY_MS)
        assertEquals(320L, RecGesture.QUICK_TAP_MS)
    }
    @Test fun tileShiftClamped() {
        assertEquals(40f, RecGesture.tileShiftDp(400f), 0f)
        assertEquals(-40f, RecGesture.tileShiftDp(-400f), 0f)
        assertEquals(10f, RecGesture.tileShiftDp(20f), 0f)
    }
    @Test fun defaultName() {
        val c = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 2, 14, 9, 0) }
        assertEquals("Ghi âm 2/12, 14:09", RecGesture.defaultName(c))
    }
}
