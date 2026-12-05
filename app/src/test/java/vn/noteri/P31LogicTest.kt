package vn.noteri

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.PageInk
import vn.noteri.feature.calibrate.CalibrationSession
import vn.noteri.feature.capture.CaptureSession
import vn.noteri.feature.recognize.LineGrouper
import vn.noteri.feature.update.ApkVerifier
import java.util.concurrent.atomic.AtomicInteger

/** P31 pure-logic fixes: quick capture saves, line grouping with Vietnamese marks, update signer check, calibration scroll. */
class P31LogicTest {
    private fun box(id: Long, l: Float, t: Float, r: Float, b: Float): InkStroke {
        val p = FloatArray(2 * InkStroke.STRIDE) { InkStroke.NONE }
        p[0] = l; p[1] = t; p[InkStroke.STRIDE] = r; p[InkStroke.STRIDE + 1] = b
        p[2] = 0f; p[InkStroke.STRIDE + 2] = 10f
        return InkStroke(id, vn.noteri.core.model.InkTool.PEN, 0xFF000000.toInt(), 0f, p)
    }

    @Test fun captureTwoSavesAtOnceCreateOneNotebook() = runBlocking {
        val created = AtomicInteger()
        val session = CaptureSession(save = { existing, _ -> delay(50); existing ?: "doc${created.incrementAndGet()}" }, scope = this)
        session.commit(0, box(1, 0f, 0f, 10f, 10f))
        val a = async { session.saveNow() }
        val b = async { session.saveNow() }     // "Xong" and onStop both save
        a.await(); b.await()
        assertEquals(1, created.get())
    }

    @Test fun captureUndoStateFollowsStrokes() = runBlocking {
        val session = CaptureSession(save = { e, _ -> e ?: "d" }, scope = this)
        assertFalse(session.canUndo)
        session.commit(0, box(1, 0f, 0f, 10f, 10f))
        assertTrue(session.canUndo)
        session.undo()
        assertFalse(session.canUndo); assertTrue(session.canRedo)
        session.saveNow()
        assertTrue(true)
    }

    @Test fun toneMarksStayOnTheirLine() {
        // Line 1: three letters 30 tall, an ascender 45 tall, plus tone marks (7 tall) above two letters. Line 2 further down.
        val strokes = listOf(
            box(1, 10f, 100f, 30f, 130f), box(2, 40f, 85f, 55f, 130f), box(3, 65f, 100f, 90f, 130f), box(4, 100f, 100f, 120f, 130f),
            box(5, 14f, 88f, 26f, 95f),   // dấu sắc over letter 1 (sits between lines' bands)
            box(6, 70f, 86f, 82f, 94f),   // dấu mũ over letter 3
            box(7, 108f, 134f, 114f, 141f), // dấu nặng below letter 4
            box(8, 10f, 260f, 30f, 290f), box(9, 40f, 260f, 62f, 290f), box(10, 14f, 248f, 26f, 255f),
        )
        val lines = LineGrouper.group(strokes)
        assertEquals(2, lines.size)
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L, 6L, 7L), lines[0].strokes.map { it.id }.toSet())
        assertEquals(setOf(8L, 9L, 10L), lines[1].strokes.map { it.id }.toSet())
        assertTrue("line box covers the marks", lines[0].top <= 86f && lines[0].bottom >= 141f)
    }

    @Test fun aLoneDotFarFromAnyLineIsKeptAsItsOwnLine() {
        val lines = LineGrouper.group(listOf(box(1, 10f, 100f, 40f, 130f), box(2, 60f, 100f, 90f, 130f), box(3, 500f, 600f, 504f, 604f)))
        assertEquals(2, lines.size)
        assertEquals(listOf(3L), lines[1].strokes.map { it.id })
    }

    @Test fun signersCompareBySha256() {
        val a = listOf(byteArrayOf(1, 2, 3)); val b = listOf(byteArrayOf(1, 2, 3))
        assertTrue(ApkVerifier.sameSigners(a, b))
        assertFalse(ApkVerifier.sameSigners(a, listOf(byteArrayOf(1, 2, 4))))
        assertFalse(ApkVerifier.sameSigners(emptyList(), emptyList()))
        // "Aa" and "BB" have the same String.hashCode; byte arrays with the same contentHashCode must still differ here.
        assertFalse(ApkVerifier.sameSigners(listOf("Aa".toByteArray()), listOf("BB".toByteArray())))
    }

    @Test fun calibrationKeepsTapsWhenTheBoardScrolls() {
        val targets = listOf(10f to 10f, 90f to 10f)
        val s = CalibrationSession(targets, 20f)
        s.tap(12f, 13f, 1000)          // board at window y=300 ...
        s.tap(95f, 14f, 3000)          // ... scrolled to y=250 before the second tap: the session did not restart
        assertTrue(s.done)
        val fitted = s.samples(0f, 250f)
        assertEquals(2, fitted.size)
        assertEquals(targets[0].second + 250f, fitted[0].y, 0f)
        assertEquals(13f + 250f, fitted[0].rawY, 0.001f)
    }
}
