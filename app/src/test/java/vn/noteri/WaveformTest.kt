package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.feature.audio.AudioFiles
import vn.noteri.feature.audio.Waveform

class WaveformTest {
    @Test fun normalizeScalesToBars() {
        val b = Waveform.normalize(listOf(0f, 50f, 100f))
        assertEquals(10, b[0]); assertEquals(100, b[2]); assertTrue(b[1] in 11..99)
    }
    @Test fun reduceTakesPeaks() = assertEquals(listOf(3f, 9f), Waveform.reduce(listOf(1f, 3f, 2f, 9f), 2))
    @Test fun emptyLevelsGiveFlatBars() = assertEquals(List(AudioFiles.BARS) { 14 }, Waveform.fromLevels(emptyList()))
    @Test fun clockAndSeek() {
        assertEquals("01:05", Waveform.clock(65_000)); assertEquals("1:01:01", Waveform.clock(3_661_000))
        assertEquals(0.5f, Waveform.fractionAt(50f, 100f), 0f); assertEquals(1f, Waveform.fractionAt(500f, 100f), 0f)
    }
}
