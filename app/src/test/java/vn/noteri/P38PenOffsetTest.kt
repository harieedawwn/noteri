package vn.noteri

import android.graphics.Matrix
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import vn.noteri.core.model.Lean
import vn.noteri.core.model.LeanSample
import vn.noteri.core.model.OffsetSample
import vn.noteri.core.model.PenGrip
import vn.noteri.core.model.PenGrips
import vn.noteri.core.model.PenOffset
import vn.noteri.core.model.PenOffsetFit
import vn.noteri.core.model.TiltFit
import vn.noteri.core.model.TiltFollower
import vn.noteri.core.model.TiltTerm
import vn.noteri.feature.calibrate.LeanSession
import vn.noteri.feature.editor.input.InkInput
import vn.noteri.feature.editor.input.TiltAim
import vn.noteri.feature.editor.ui.QuickAimMath
import java.util.Random
import kotlin.math.hypot

/** P38: pen offset v2 (docs/spec/v5/pen-offset.md): tilt fit, no-jump rule, grips per rotation, v1 when off. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class P38PenOffsetTest {
    private val mm = 420f / 25.4f
    private val rad = (Math.PI / 180).toFloat()

    /** A pen whose reported point is off by a constant plus ka·h + kb·h⊥ (px), with [noise] mm (per axis, 1 sd) in each tap. */
    private inner class FakePen(val ka: Float, val kb: Float, val noise: Float, val rnd: Random) {
        fun errX(hx: Float, hy: Float) = 0.8f * mm + ka * hx - kb * hy
        fun errY(hx: Float, hy: Float) = -1.1f * mm + ka * hy + kb * hx
        fun tap(x: Float, y: Float, tilt: Float, az: Float): LeanSample {
            val hx = Lean.x(tilt * rad, az * rad); val hy = Lean.y(tilt * rad, az * rad)
            fun n() = rnd.nextGaussian().toFloat() * noise * mm
            return LeanSample(OffsetSample(x - errX(hx, hy) + n(), y - errY(hx, hy) + n(), x, y), hx, hy)
        }
    }

    private val targets = listOf(200f to 700f, 880f to 700f, 540f to 950f, 200f to 1250f, 880f to 1250f)

    private fun usual(pen: FakePen) = targets.map { (x, y) -> pen.tap(x, y, 38f + pen.rnd.nextFloat() * 4, 300f + pen.rnd.nextFloat() * 10) }

    private fun calibrate(pen: FakePen): PenOffset {
        val five = usual(pen)
        val leans = listOf(40f to 90f, 40f to 270f, 40f to 0f, 5f to 0f).map { (t, a) -> pen.tap(540f, 950f, t, a) }
        val base = PenOffsetFit.fit(five.map { it.tap })
        return base.copy(tilt = TiltFit.fit(base, five + leans, five.map { it.hx }.average().toFloat(), five.map { it.hy }.average().toFloat(), mm))
    }

    /** Mean error in mm over tilts 0–55°, all azimuths and the calibrated area. */
    private fun meanError(pen: FakePen, o: PenOffset): Float {
        var sum = 0f; var n = 0
        for (t in 0..55 step 5) for (a in 0 until 360 step 15) for ((x, y) in targets) {
            val hx = Lean.x(t * rad, a * rad); val hy = Lean.y(t * rad, a * rad)
            val rx = x - pen.errX(hx, hy); val ry = y - pen.errY(hx, hy)
            val k = o.activeTilt
            sum += hypot(o.mapX(rx, ry) + (k?.dx(hx, hy) ?: 0f) - x, o.mapY(rx, ry) + (k?.dy(hx, hy) ?: 0f) - y) / mm; n++
        }
        return sum / n
    }

    @Test fun tiltCalibrationBringsTheErrorDown() {
        var v1 = 0f; var v2 = 0f; val runs = 200
        repeat(runs) { i ->
            val pen = FakePen(1.4f * mm, -0.7f * mm, 0.3f, Random(i.toLong()))
            val o = calibrate(pen)
            v2 += meanError(pen, o) / runs; v1 += meanError(pen, o.copy(tilt = null)) / runs
        }
        println("P38 mean error over $runs calibrations: v1 %.3f mm, v2 %.3f mm".format(v1, v2))
        assertTrue("v2 $v2 mm (v1 $v1 mm)", v2 < 0.35f)
        assertTrue(v1 > 2 * v2)
    }

    @Test fun noTiltSpreadIsExactlyV1() {
        val pen = FakePen(1.4f * mm, -0.7f * mm, 0.3f, Random(3))
        val same = targets.map { (x, y) -> pen.tap(x, y, 40f, 300f) }
        val v1 = PenOffsetFit.fit(same.map { it.tap })
        assertNull(TiltFit.fit(v1, same + pen.tap(540f, 950f, 40f, 300f), same[0].hx, same[0].hy, mm))
        // A finger or rubber tip: always upright.
        val finger = targets.map { (x, y) -> pen.tap(x, y, 0f, 0f) }
        assertNull(TiltFit.fit(v1, finger, 0f, 0f, mm))
    }

    @Test fun aPenWithoutTiltErrorKeepsV1MostOfTheTime() {
        // Leaving one out must not find tilt in pure noise by much: what is found stays small.
        repeat(50) { i ->
            val pen = FakePen(0f, 0f, 0.1f, Random(i.toLong()))
            val t = calibrate(pen).tilt ?: return@repeat
            assertTrue("run $i: $t", hypot(t.ka, t.kb) < 0.4f * mm)
        }
    }

    @Test fun coefficientsAreClampedToThreeMillimetres() {
        val t = calibrate(FakePen(9f * mm, -9f * mm, 0f, Random(1))).tilt!!
        assertEquals(3f * mm, t.ka, 0.01f); assertEquals(-3f * mm, t.kb, 0.01f)
    }

    private val worst = TiltTerm(3f * mm, 3f * mm, 0f, 0f, mm)

    @Test fun correctionNeverJumpsInsideAStroke() {
        for (hz in listOf(60, 120, 240)) for (from in listOf(0f, 20f, 35f)) for (az in listOf(0f, 90f, 215f)) {
            val f = TiltFollower()
            fun h(tilt: Float) = Lean.x(tilt * rad, az * rad) to Lean.y(tilt * rad, az * rad)
            h(from).let { f.begin(worst, it.first, it.second, 0) }
            assertEquals("starts on the DOWN sample's own lean", worst.dx(h(from).first, h(from).second), f.dx, 1e-3f)
            var x = f.dx; var y = f.dy
            var t = 0L
            while (t < 400) {
                t += 1000L / hz
                h(from + 20f * (t / 200f).coerceAtMost(1f)).let { f.step(worst, it.first, it.second, t) }
                val moved = hypot(f.dx - x, f.dy - y) / mm
                assertTrue("$hz Hz from $from°: $moved mm", moved < 0.1f)
                x = f.dx; y = f.dy
            }
        }
    }

    private fun stylus(action: Int, t: Long, tilt: Float, az: Float) = MotionEvent.obtain(0L, t, action, 1,
        arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_STYLUS }),
        arrayOf(MotionEvent.PointerCoords().apply { x = 10f; y = 10f; orientation = az * rad; setAxisValue(MotionEvent.AXIS_TILT, tilt * rad) }),
        0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_STYLUS, 0)

    @Test fun switchOffGivesTheV1MatrixItself() {
        val on = PenOffset(1.01f, 0.02f, 5f, -0.01f, 0.99f, -7f, true, worst)
        val off = on.copy(tilt = worst.copy(on = false)); val v1 = on.copy(tilt = null)
        val m = InkInput.matrixOf(off, Matrix())!!
        assertEquals(InkInput.matrixOf(v1, Matrix()), m)
        val aim = TiltAim()
        assertSame(m, aim.begin(m, off.activeTilt, stylus(MotionEvent.ACTION_DOWN, 0, 40f, 90f), 0))
        assertSame(m, aim.next(stylus(MotionEvent.ACTION_MOVE, 16, 10f, 90f), 0))
        // On: same matrix, other translation only.
        val a = FloatArray(9); val b = FloatArray(9)
        aim.begin(m, on.activeTilt, stylus(MotionEvent.ACTION_DOWN, 0, 45f, 90f), 0)!!.getValues(a); m.getValues(b)
        for (i in listOf(0, 1, 3, 4, 6, 7, 8)) assertEquals(b[i], a[i], 0f)
        assertEquals(b[2] + 3f * mm, a[2], 0.05f); assertEquals(b[5] + 3f * mm, a[5], 0.05f)
    }

    @Test fun gripsAndRotationsAreSeparate() {
        val port = PenOffset(1.01f, 0f, 3f, 0f, 1f, -6f, true, worst.copy(on = false))
        val g = PenGrips().with(0, port).renamed(1, "Tựa|tay/ 2=")
        assertEquals(g, PenGrips.parse(g.encode()))
        assertNull(PenGrips.parse(null)); assertNull(PenGrips.parse("junk"))
        assertNotNull(g.own(0)); assertNull(g.own(1))
        // An empty grip starts from the calibrated one.
        assertEquals(port, g.use(1).offsetFor(0, 1080f, 2400f))
        // Another rotation gets the plain translation only, turned: right 3, up 6 → in the next frame up 3 … left 6.
        val plain = PenGrips(0, listOf(PenGrip(byRotation = mapOf(0 to PenOffset().nudged(3f, -6f))), PenGrip(), PenGrip()))
        assertEquals(PenOffset(c = -6f, f = -3f, enabled = true), plain.offsetFor(1, 2400f, 1080f))
        assertEquals(PenOffset(c = -3f, f = 6f, enabled = true), plain.offsetFor(2, 1080f, 2400f))
        assertEquals(PenOffset(c = 6f, f = 3f, enabled = true), plain.offsetFor(3, 2400f, 1080f))
        // Reset to 0 is a choice of its own, not "no calibration".
        assertTrue(plain.with(1, PenOffset.Identity).offsetFor(1, 2400f, 1080f).isIdentity)
    }

    @Test fun leanStepCountsOnlyTheAskedPose() {
        val pen = FakePen(1.4f * mm, 0f, 0f, Random(1))
        val five = usual(pen)
        val s = LeanSession(PenOffsetFit.fit(five.map { it.tap }), five, mm)
        assertTrue(LeanSession.reportsTilt(five)); assertFalse(LeanSession.reportsTilt(listOf(pen.tap(1f, 1f, 0f, 0f))))
        // AXIS_ORIENTATION is where the tip points: body leaning left = tip pointing right (90°).
        assertFalse("upright is not a left lean", s.tap(pen.tap(540f, 950f, 3f, 90f)))
        assertFalse(s.tap(pen.tap(540f, 950f, 40f, 270f)))
        for ((t, a) in listOf(40f to 90f, 40f to 270f, 40f to 0f, 5f to 0f)) assertTrue("$t° $a°", s.tap(pen.tap(540f, 950f, t, a)))
        assertTrue(s.done); assertEquals(1.4f * mm, s.fit()!!.ka, 0.05f * mm)
    }

    @Test fun quickAimMovesOnlyTheTranslation() {
        val o = PenOffset(1.01f, 0f, 5f, 0f, 0.99f, -7f, true, TiltTerm(10f, 5f, 0f, 0f, mm))
        val taps = List(3) { LeanSample(OffsetSample(500f, 900f, 520f, 880f), 0.5f, 0.2f) }
        val n = QuickAimMath.moved(o, taps)
        assertEquals(o.copy(c = n.c, f = n.f), n)
        assertEquals(520f, n.mapX(500f, 900f) + n.tilt!!.dx(0.5f, 0.2f), 0.01f); assertEquals(880f, n.mapY(500f, 900f) + n.tilt!!.dy(0.5f, 0.2f), 0.01f)
        val fresh = QuickAimMath.moved(PenOffset.Identity, taps)
        assertEquals(PenOffset(c = 20f, f = -20f, enabled = true), fresh)
    }

    @Test fun oldSavedOffsetBecomesGripOneOfTheRotationInUse() = kotlinx.coroutines.runBlocking {
        val m = vn.noteri.core.data.settings.GripMigration(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        val old = androidx.datastore.preferences.core.mutablePreferencesOf(
            androidx.datastore.preferences.core.stringPreferencesKey("pen_offset_stylus") to "1.01,0.0,3.5,0.0,0.99,-6.0",
            androidx.datastore.preferences.core.booleanPreferencesKey("pen_offset_stylus_on") to true)
        assertTrue(m.shouldMigrate(old))
        val new = m.migrate(old)
        val g = PenGrips.parse(new[vn.noteri.core.data.settings.GripMigration.key(true)])!!
        assertEquals(PenOffset(1.01f, 0f, 3.5f, 0f, 0.99f, -6f, true), g.own(0)); assertEquals(0, g.active)
        assertNull("no finger offset was saved", new[vn.noteri.core.data.settings.GripMigration.key(false)])
        assertFalse(m.shouldMigrate(new))
    }
}
