package vn.noteri

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.data.files.DocFiles
import vn.noteri.core.data.files.PageStore
import vn.noteri.core.data.files.StrokeCodec
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.OffsetSample
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.PenOffset
import vn.noteri.core.model.PenOffsetFit
import vn.noteri.feature.calibrate.CalibrationSession
import vn.noteri.feature.editor.canvas.StrokeMeshCache
import vn.noteri.feature.editor.canvas.ViewTransform
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.input.MultiTapDetector
import vn.noteri.feature.editor.input.PalmFilter
import vn.noteri.feature.editor.tools.EraserHit
import vn.noteri.feature.editor.tools.HoldToShape
import vn.noteri.feature.editor.undo.AddPage
import vn.noteri.feature.editor.undo.AddStrokes
import vn.noteri.feature.editor.undo.DeletePage
import vn.noteri.feature.editor.undo.EraseStrokes
import vn.noteri.feature.editor.undo.UndoStack
import java.io.IOException
import java.nio.file.Files
import kotlin.random.Random

/** P04 "Done when": offset fit, transforms, undo stack, serialization, plus input rules. Pure JVM. */
class InkEngineTest {

    // ---- pen offset ----
    @Test fun fitRecoversKnownAffineFromNoisySamples() {
        val truth = PenOffset(1.02f, 0.01f, -4f, -0.015f, 0.98f, 7.5f, enabled = true)
        val rnd = Random(4)
        val targets = listOf(150f to 300f, 930f to 300f, 540f to 1200f, 150f to 2100f, 930f to 2100f)
        // The user aims at the target; the pen reports p with truth(p) = target. Invert truth per point numerically.
        val samples = targets.map { (tx, ty) ->
            var x = tx; var y = ty
            repeat(50) { x += tx - truth.mapX(x, y); y += ty - truth.mapY(x, y) }
            OffsetSample(x + rnd.nextFloat() * 0.6f - 0.3f, y + rnd.nextFloat() * 0.6f - 0.3f, tx, ty)
        }
        val fit = PenOffsetFit.fit(samples)
        for ((tx, ty) in targets + (540f to 1700f)) {
            var x = tx; var y = ty
            repeat(50) { x += tx - truth.mapX(x, y); y += ty - truth.mapY(x, y) }
            assertEquals(tx, fit.mapX(x, y), 1.0f)
            assertEquals(ty, fit.mapY(x, y), 1.0f)
        }
    }

    @Test fun fewOrCollinearSamplesFallBackToTranslation() {
        val two = listOf(OffsetSample(100f, 100f, 103f, 94f), OffsetSample(500f, 900f, 505f, 896f))
        val t = PenOffsetFit.fit(two)
        assertEquals(1f, t.a, 0f); assertEquals(0f, t.b, 0f); assertEquals(4f, t.c, 1e-4f); assertEquals(-5f, t.f, 1e-4f)
        val line = listOf(OffsetSample(0f, 0f, 2f, 2f), OffsetSample(100f, 100f, 102f, 102f), OffsetSample(200f, 200f, 202f, 202f))
        val l = PenOffsetFit.fit(line)
        assertEquals(1f, l.a, 0f); assertEquals(2f, l.c, 1e-4f); assertEquals(2f, l.f, 1e-4f)
    }

    @Test fun disabledOffsetIsIdentity() {
        val o = PenOffset(1.1f, 0f, 30f, 0f, 1f, -9f, enabled = false)
        assertEquals(42f, o.mapX(42f, 7f), 0f); assertEquals(7f, o.mapY(42f, 7f), 0f); assertTrue(o.isIdentity)
        assertEquals(3.5f, PenOffset.Identity.nudged(3.5f, -6f).shiftX(10f, 10f), 1e-5f)
        assertEquals("+3,5", CalibrationSession.signed(3.5f))
        assertEquals("−6,0", CalibrationSession.signed(-6f))
    }

    @Test fun calibrationAveragesADoubleTapAndAdvances() {
        val s = CalibrationSession(listOf(0f to 0f, 100f to 0f, 50f to 50f), nearPx = 40f)
        s.tap(2f, 4f, 0); s.tap(4f, 6f, 300)
        assertEquals(1, s.active)
        s.tap(103f, 1f, 5_000); s.tap(52f, 49f, 10_000)
        assertTrue(s.done)
        assertEquals(3f, s.samples()[0].rawX, 1e-5f)
    }

    // ---- view transform ----
    @Test fun zoomKeepsFocusPointAndClamps() {
        val t = ViewTransform(2f, 30f, -400f)
        val wx = t.toWorldX(500f); val wy = t.toWorldY(800f)
        t.zoomAround(500f, 800f, 1.7f, 1f, 6f)
        assertEquals(3.4f, t.scale, 1e-5f)
        assertEquals(500f, t.toScreenX(wx), 1e-3f); assertEquals(800f, t.toScreenY(wy), 1e-3f)
        t.zoomAround(0f, 0f, 100f, 1f, 6f); assertEquals(6f, t.scale, 0f)
        val b = FloatArray(4)
        val s = ViewTransform(1f, 500f, 300f)
        s.bounds(600f, 3000f, 1000f, 2000f, 10f, 20f, b)
        assertEquals(200f, b[0], 0f); assertEquals(200f, b[1], 0f) // narrower than the view: centred
        assertEquals(-1010f, b[2], 0f); assertEquals(20f, b[3], 0f)
        assertEquals(280f, s.overscrollY(b), 0f)
        s.clampTo(b); assertEquals(200f, s.tx, 0f); assertEquals(20f, s.ty, 0f)
        assertEquals(1.5f, ViewTransform.bucketFor(1.2f), 0f); assertEquals(4f, ViewTransform.bucketFor(5.5f), 0f)
        assertTrue(ViewTransform.rubber(500f, 1000f) < 500f)
    }

    // ---- undo stack ----
    @Test fun undoRedoAcrossStrokesErasePagesAndCap() {
        val d = InkDocument(listOf(PageInk(listOf(stroke(1), stroke(2), stroke(3)))))
        val u = UndoStack(d)
        u.push(AddStrokes(0, listOf(stroke(4))))
        assertEquals(4, d.strokes(0).size)
        // Eraser removes 2 then 4 live, recorded as one step.
        val b1 = d.remove(0, setOf(2L)); val b2 = d.remove(0, setOf(4L))
        u.record(EraseStrokes(0, listOf(b1, b2)))
        assertEquals(listOf(1L, 3L), d.strokes(0).map { it.id })
        assertEquals(0, u.undo()); assertEquals(listOf(1L, 2L, 3L, 4L), d.strokes(0).map { it.id })
        assertEquals(0, u.redo()); assertEquals(listOf(1L, 3L), d.strokes(0).map { it.id })
        u.push(AddPage(1)); assertEquals(2, d.pageCount)
        u.push(AddStrokes(1, listOf(stroke(9))))
        u.push(DeletePage(0)); assertEquals(1, d.pageCount); assertEquals(9L, d.strokes(0)[0].id)
        u.undo(); assertEquals(listOf(1L, 3L), d.strokes(0).map { it.id }); assertEquals(9L, d.strokes(1)[0].id)
        assertTrue(0 in d.erased && 1 in d.erased)
        // A new push drops the redo branch; history is capped.
        u.undo(); assertTrue(u.canRedo); u.push(AddStrokes(0, listOf(stroke(10)))); assertFalse(u.canRedo)
        repeat(250) { u.push(AddStrokes(0, listOf(stroke(100L + it)))) }
        assertEquals(UndoStack.MAX_STEPS, u.size)
        assertNull(UndoStack(InkDocument(emptyList())).undo())
    }

    // ---- storage ----
    @Test fun strokeSerializationRoundTrip() {
        val rnd = Random(7)
        val page = PageInk(List(300) { i ->
            InkStroke(i.toLong() + 1, InkTool.entries[i % 3], rnd.nextInt(), 0.5f + i % 9, FloatArray(InkStroke.STRIDE * (1 + i % 40)) { rnd.nextFloat() * 600f }, i % 2 == 0)
        })
        val back = StrokeCodec.decode(StrokeCodec.encode(page))
        assertEquals(page.strokes, back.strokes)
        assertTrue(StrokeCodec.decode(ByteArray(0)).isEmpty)
        val bad = runCatching { StrokeCodec.decode(byteArrayOf(1, 2, 3, 4, 5, 6)) }.exceptionOrNull()
        assertTrue(bad is IOException)
    }

    @Test fun neverReplacesInkWithAnEmptyPageUnlessErased() = runBlocking {
        val root = Files.createTempDirectory("ink").toFile()
        val store = PageStore(DocFiles(root))
        store.write("d", 0, PageInk(listOf(stroke(1))), erased = false)
        store.write("d", 0, PageInk(), erased = false)
        assertEquals(1, store.read("d", 0).strokes.size)
        store.write("d", 0, PageInk(), erased = true)
        assertTrue(store.read("d", 0).isEmpty)
        store.writePages("d", mapOf(0 to PageInk(listOf(stroke(2))), 1 to PageInk(listOf(stroke(3)))), emptySet(), 2)
        store.writePages("d", emptyMap(), emptySet(), 1)
        assertEquals(1, store.readAll("d", 2).count { !it.isEmpty })
        assertFalse(java.io.File(root, "docs/d/pages/0.ink.tmp").exists())
    }

    // ---- caches and input rules ----
    @Test fun meshCacheTessellatesEachStrokeOnce() {
        val cache = StrokeMeshCache { it.id * 2 }
        val strokes = List(2000) { stroke(it.toLong()) }
        repeat(3) { strokes.forEach { s -> cache.get(s) } }
        assertEquals(2000L, cache.builds)
        val edited = strokes[5].translated(1f, 1f)
        cache.get(edited); assertEquals(2001L, cache.builds)
    }

    @Test fun eraserHitsOnlyNearbyStrokes() {
        val s = InkStroke(1, InkTool.PEN, 0, 2f, pts(0f to 0f, 100f to 0f))
        assertTrue(EraserHit.hits(s, 50f, -5f, 50f, 5f, 1f))     // crosses
        assertTrue(EraserHit.hits(s, 50f, 3f, 60f, 3f, 2.5f))    // within radius + half width
        assertFalse(EraserHit.hits(s, 50f, 10f, 60f, 10f, 2f))
        val out = HashSet<Long>()
        EraserHit.collect(listOf(s, InkStroke(2, InkTool.PEN, 0, 2f, pts(0f to 50f, 100f to 50f))), 10f, -2f, 10f, 2f, 1f, out)
        assertEquals(setOf(1L), out)
    }

    @Test fun palmRejectionAndMultiFingerTaps() {
        val p = PalmFilter()
        assertEquals(PalmFilter.Route.GESTURE, p.route(false, 0, 20f))
        assertEquals(PalmFilter.Route.INK, p.route(true, 1_000, 0f))
        assertEquals(PalmFilter.Route.IGNORE, p.route(false, 1_100, 20f)) // stylus still down
        p.stylusEvent(1_200, false)
        assertEquals(PalmFilter.Route.IGNORE, p.route(false, 1_400, 20f)) // ≤ 300ms after stylus
        assertEquals(PalmFilter.Route.GESTURE, p.route(false, 1_600, 20f))
        assertEquals(PalmFilter.Route.IGNORE, p.route(false, 2_000, 90f)) // palm-sized contact
        p.drawWithFinger = true
        assertEquals(PalmFilter.Route.INK, p.route(false, 3_000, 20f))
        assertTrue(p.cancelsFingerStroke(3_000, 3_120)); assertFalse(p.cancelsFingerStroke(3_000, 3_400))

        val t = MultiTapDetector(slop = 10f)
        t.down(0, 0, 100f, 100f, 1); t.down(20, 1, 200f, 100f, 2); t.move(1, 203f, 101f)
        assertEquals(2, t.up(180))
        t.down(1_000, 0, 0f, 0f, 1); t.down(1_010, 1, 50f, 0f, 2); t.down(1_020, 2, 90f, 0f, 3)
        assertEquals(3, t.up(1_200))
        t.down(2_000, 0, 0f, 0f, 1); t.down(2_010, 1, 50f, 0f, 2); t.move(1, 120f, 0f)
        assertEquals(0, t.up(2_100))
    }

    @Test fun holdStillDetection() {
        val moving = InkStroke(1, InkTool.PEN, 0, 2f, timed(0f to 0f to 0f, 50f to 0f to 300f, 100f to 0f to 900f))
        assertFalse(HoldToShape.heldStill(moving))
        val held = InkStroke(2, InkTool.PEN, 0, 2f, timed(0f to 0f to 0f, 100f to 0f to 200f, 100.5f to 0.5f to 500f, 100f to 1f to 800f))
        assertTrue(HoldToShape.heldStill(held))
        assertTrue(HoldToShape.apply(held) === held) // no recognizer until P07
    }

    private fun stroke(id: Long) = InkStroke(id, InkTool.PEN, -0x1000000, 2f, pts(id.toFloat() to 0f, id + 10f to 5f))

    private fun pts(vararg p: Pair<Float, Float>) = timed(*p.mapIndexed { i, (x, y) -> x to y to i * 10f }.toTypedArray())

    private fun timed(vararg p: Pair<Pair<Float, Float>, Float>): FloatArray {
        val out = FloatArray(p.size * InkStroke.STRIDE)
        p.forEachIndexed { i, (xy, t) ->
            val o = i * InkStroke.STRIDE
            out[o] = xy.first; out[o + 1] = xy.second; out[o + 2] = t; out[o + 3] = 0.5f; out[o + 4] = -1f; out[o + 5] = -1f
        }
        return out
    }
}
