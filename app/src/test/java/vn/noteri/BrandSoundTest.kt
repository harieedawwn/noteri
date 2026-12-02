package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.sound.SoundGate
import vn.noteri.core.sound.UiSound
import vn.noteri.feature.intro.IntroTimeline
import kotlin.random.Random

class BrandSoundTest {
    private var clock = 1_000L
    private fun gate() = SoundGate({ clock }, Random(1))

    @Test fun rateLimitIsPerSlot() {
        val g = gate()
        assertTrue(g.allow(UiSound.Tap))
        clock += 49
        assertFalse(g.allow(UiSound.Tap))
        assertTrue("other slots are independent", g.allow(UiSound.Page))
        clock += 1
        assertTrue(g.allow(UiSound.Tap))
    }

    @Test fun settingOffAndSilentRingerMute() {
        val g = gate()
        g.enabled = false
        assertFalse(g.allow(UiSound.Tap))
        g.enabled = true; g.ringerAudible = false
        assertTrue("silent phone still plays by default", g.allow(UiSound.Tap))
        clock += 100; g.muteInSilent = true
        assertFalse(g.allow(UiSound.Tap))
        g.ringerAudible = true
        assertTrue("a muted attempt must not eat the rate-limit window", g.allow(UiSound.Tap))
    }

    @Test fun pitchStaysWithinThreePercent() {
        val g = gate()
        repeat(500) { val r = g.rate(); assertTrue(r in 0.97f..1.03f) }
    }

    @Test fun nineSlots() = assertEquals(9, UiSound.entries.size)

    @Test fun introFitsBudgetAndSettles() {
        assertTrue(IntroTimeline.TOTAL_MS <= 1600)
        val end = IntroTimeline.TOTAL_MS
        assertEquals(1f, IntroTimeline.diskScale(end), 1e-3f)
        assertEquals(0f, IntroTimeline.bagDrop(end), 1e-3f)
        assertEquals(96f, IntroTimeline.paperRise(end), 1e-3f)
        assertEquals(1f, IntroTimeline.wordAlpha(end), 1e-3f)
        assertEquals(1f, IntroTimeline.lineGrow(end), 1e-3f)
        assertEquals(0f, IntroTimeline.paperRise(0), 1e-3f)
        assertEquals(0f, IntroTimeline.wordAlpha(0), 1e-3f)
        assertTrue(IntroTimeline.REVEAL_MS > 0)
    }
}
