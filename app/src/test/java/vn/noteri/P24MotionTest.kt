package vn.noteri

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.editor.ui.EditorTopBar
import vn.noteri.feature.intro.IntroTimeline
import vn.noteri.feature.library.DocMotion
import vn.noteri.nav.rememberSystemBack

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class P24MotionTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    /** The editor's top-bar arrow and the system back gesture/button land in the same back callback. */
    @Test fun topBarBackAndSystemBackShareOneCallback() {
        val calls = mutableIntStateOf(0)
        rule.setContent {
            NoteriTheme(dark = false) {
                BackHandler { calls.intValue++ }
                EditorTopBar("Ghi chú", 0, 1, false, false, rememberSystemBack(), {}, {}, {}, {})
            }
        }
        rule.onNodeWithContentDescription(rule.activity.getString(R.string.back)).performClick()
        rule.waitForIdle()
        assertEquals(1, calls.intValue)
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(2, calls.intValue)
    }

    /** Frame 0 is the static splash icon on blue: nothing moved, nothing contracted. */
    @Test fun introFrameZeroMatchesSplash() {
        val t = 0f
        assertEquals(0f, IntroTimeline.bagLift(t), 1e-4f)
        assertEquals(1f, IntroTimeline.bagSx(t), 1e-4f)
        assertEquals(1f, IntroTimeline.bagSy(t), 1e-4f)
        assertEquals(0f, IntroTimeline.paperSink(t), 1e-4f)
        assertEquals(0f, IntroTimeline.contract(t), 1e-4f)
        assertEquals(1f, IntroTimeline.tileAlpha(t), 1e-4f)
        assertEquals(1f, IntroTimeline.tileScale(t), 1e-4f)
        assertEquals(0f, IntroTimeline.wordAlpha(t), 1e-4f)
        // Still holding at 120 ms.
        assertEquals(0f, IntroTimeline.bagLift(IntroTimeline.HOLD_END.toFloat()), 1e-4f)
    }

    @Test fun introBeatsFollowSpec() {
        assertEquals(1680, IntroTimeline.TOTAL_MS)
        assertEquals(IntroTimeline.HOP_DP, IntroTimeline.bagLift(IntroTimeline.HOP_PEAK.toFloat()), 1e-3f)
        assertEquals(0.92f, IntroTimeline.bagSx(240f), 1e-3f)
        assertEquals(1.06f, IntroTimeline.bagSy(240f), 1e-3f)
        assertEquals(1.05f, IntroTimeline.bagSx(560f), 1e-3f)
        assertEquals(0.95f, IntroTimeline.bagSy(560f), 1e-3f)
        val end = IntroTimeline.TOTAL_MS.toFloat()
        assertEquals(0f, IntroTimeline.bagLift(end), 1e-4f)
        assertEquals(1f, IntroTimeline.bagSx(end), 1e-4f)
        assertEquals(0f, IntroTimeline.paperSink(end), 1e-3f)
        assertEquals(1f, IntroTimeline.wordAlpha(end), 1e-4f)
        assertEquals(1f, IntroTimeline.lineGrow(end), 1e-4f)
        assertEquals(1f, IntroTimeline.contract(end), 1e-4f)
        assertEquals(1f, IntroTimeline.reveal(end), 1e-4f)
        assertEquals(0f, IntroTimeline.tileAlpha(end), 1e-4f)
        assertEquals(IntroTimeline.END_SCALE, IntroTimeline.tileScale(end), 1e-4f)
        // Tap skips straight into the hand-over, never backwards.
        assertEquals(IntroTimeline.CONTRACT_START.toFloat(), IntroTimeline.skipTarget(300f), 0f)
        assertEquals(1400f, IntroTimeline.skipTarget(1400f), 0f)
        assertTrue(IntroTimeline.REDUCED_FADE_MS == 250)
    }

    @Test fun containerTransformCorners() {
        assertEquals(12f, DocMotion.corner(12f, 0f), 1e-4f)
        assertEquals(0f, DocMotion.corner(12f, 1f), 1e-4f)
        assertEquals(6f, DocMotion.corner(12f, 0.5f), 1e-4f)
        assertEquals(0.9f, DocMotion.DAMPING, 0f)
        assertEquals(380f, DocMotion.STIFFNESS, 0f)
    }
}
