package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.ArrowObj
import vn.noteri.feature.editor.objects.ArrowStyle
import vn.noteri.feature.editor.objects.Crop
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.ImageObj
import vn.noteri.feature.editor.objects.MindMapLayout
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.ObjectCodec
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.SelTransform
import vn.noteri.feature.editor.objects.ShapeKind
import vn.noteri.feature.editor.objects.ShapeObj
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.select.Change
import vn.noteri.feature.editor.select.EditItems
import vn.noteri.feature.editor.select.Lasso
import vn.noteri.feature.editor.select.SelectionActions
import vn.noteri.feature.editor.select.SelectionGesture
import vn.noteri.feature.editor.select.SelectionModel
import vn.noteri.feature.editor.select.SnapLevel
import vn.noteri.feature.editor.select.Snapping
import vn.noteri.feature.editor.tools.ShapeRecognition
import vn.noteri.feature.editor.undo.UndoStack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** P07 "Done when": shape recognition, rotated hit tests, snapping, mind-map layout (+ selection edits and storage). Pure JVM. */
class ObjectsTest {
    private fun poly(vararg p: Float, holdMs: Float = 600f, step: Float = 3f): InkStroke {
        val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
        xs += p[0]; ys += p[1]
        for (i in 1 until p.size / 2) {
            val ax = p[i * 2 - 2]; val ay = p[i * 2 - 1]; val bx = p[i * 2]; val by = p[i * 2 + 1]
            val k = maxOf(1, (hypot(bx - ax, by - ay) / step).toInt())
            for (j in 1..k) { xs += ax + (bx - ax) * j / k; ys += ay + (by - ay) * j / k }
        }
        return timed(xs, ys, holdMs)
    }

    private fun timed(xs: List<Float>, ys: List<Float>, holdMs: Float): InkStroke {
        val tail = 6
        val n = xs.size + tail
        val pts = FloatArray(n * InkStroke.STRIDE)
        for (i in 0 until n) {
            val o = i * InkStroke.STRIDE
            val j = minOf(i, xs.size - 1)
            pts[o] = xs[j] + if (i >= xs.size) 0.3f * (i % 2) else 0f; pts[o + 1] = ys[j]
            pts[o + 2] = if (i < xs.size) i * 8f else xs.size * 8f + holdMs * (i - xs.size + 1) / tail
            pts[o + 3] = 0.5f; pts[o + 4] = -1f; pts[o + 5] = -1f
        }
        return InkStroke(1, InkTool.PEN, 0, 2f, pts)
    }

    private fun ellipse(cx: Float, cy: Float, a: Float, b: Float, wobble: Float = 0f): InkStroke {
        val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
        for (i in 0..60) {
            val t = 2 * PI.toFloat() * i / 60 * 1.02f
            val r = 1f + wobble * sin(t * 3)
            xs += cx + a * r * cos(t); ys += cy + b * r * sin(t)
        }
        return timed(xs, ys, 600f)
    }

    // ---- shape recognition ----
    private fun recognizedXY(s: InkStroke): Pair<List<Float>, List<Float>> {
        val r = ShapeRecognition.recognize(s)!!
        return (0 until r.count).map { r.x(it) } to (0 until r.count).map { r.y(it) }
    }

    @Test fun wobblyLineBecomesStraight() {
        val s = poly(10f, 10f, 100f, 14f, 200f, 9f, 300f, 12f)
        val r = ShapeRecognition.recognize(s)
        assertNotNull(r); assertEquals(s.id, r!!.id); assertEquals(s.argb, r.argb)
        val (xs, ys) = recognizedXY(s)
        // Straight: every point on the chord from the first to the last.
        for (i in xs.indices) assertTrue(abs((ys[i] - ys.first()) * (xs.last() - xs.first()) - (xs[i] - xs.first()) * (ys.last() - ys.first())) < 1e-2f * hypot(xs.last() - xs.first(), ys.last() - ys.first()) * 100)
    }

    @Test fun circleBecomesEllipse() {
        val (xs, ys) = recognizedXY(ellipse(200f, 200f, 80f, 80f, wobble = 0.03f))
        val rs = xs.indices.map { hypot(xs[it] - 200f, ys[it] - 200f) }
        assertTrue(rs.max() - rs.min() < 8f); assertTrue(abs(rs.average() - 80f) < 6f)
    }

    @Test fun roundedBoxBecomesRectangle() {
        val s = poly(100f, 100f, 300f, 102f, 298f, 220f, 101f, 218f, 100f, 104f)
        val (xs, ys) = recognizedXY(s)
        // Axis-aligned: every point lies on one of the four box edges.
        val l = xs.min(); val r = xs.max(); val t = ys.min(); val bt = ys.max()
        assertTrue(xs.indices.all { abs(xs[it] - l) < 0.01f || abs(xs[it] - r) < 0.01f || abs(ys[it] - t) < 0.01f || abs(ys[it] - bt) < 0.01f })
        assertTrue(abs((xs.max() - xs.min()) - 200f) < 8f && abs((ys.max() - ys.min()) - 118f) < 8f)
    }

    @Test fun threeCornersBecomeTriangle() {
        val s = poly(200f, 100f, 300f, 260f, 100f, 262f, 202f, 104f)
        val r = ShapeRecognition.recognize(s)
        assertNotNull(r)
        val simple = ShapeRecognition.simplify(FloatArray(r!!.count * 2) { if (it % 2 == 0) r.x(it / 2) else r.y(it / 2) }, r.count, 4f)
        assertEquals(4, simple.size / 2) // 3 corners + closing point
    }

    @Test fun shaftWithHeadBecomesArrow() {
        // A→B shaft, then wing out and back to the tip, then the other wing.
        val s = poly(50f, 200f, 250f, 200f, 232f, 188f, 250f, 200f, 232f, 212f)
        val (xs, ys) = recognizedXY(s)
        assertEquals(50f, xs.first(), 1f); assertEquals(200f, ys.first(), 1f)
        assertTrue(xs.max() > 245f)
        assertTrue(ys.any { it < 195f } && ys.any { it > 205f }) // both wings present
    }

    @Test fun scribbleStaysAScribble() {
        val xs = (0..40).map { 100f + it * 4f + (it % 3) * 9f }
        val ys = (0..40).map { 100f + sin(it * 1.3f) * 60f }
        assertNull(ShapeRecognition.recognize(timed(xs, ys, 600f)))
        assertNull(ShapeRecognition.recognize(poly(10f, 10f, 14f, 12f))) // too short
    }

    // ---- rotated hit tests ----
    @Test fun rotatedFrameHitTest() {
        val f = Frame(100f, 100f, 200f, 40f, (PI / 2).toFloat()) // vertical bar centred at (200, 120)
        assertTrue(f.contains(200f, 200f)); assertTrue(f.contains(200f, 40f))
        assertFalse(f.contains(290f, 120f)); assertFalse(f.contains(120f, 120f))
        assertTrue(f.contains(228f, 120f, pad = 10f)) // padding grows it
        val b = FloatArray(4); f.bounds(b)
        assertEquals(180f, b[0], 0.01f); assertEquals(20f, b[1], 0.01f); assertEquals(220f, b[2], 0.01f); assertEquals(220f, b[3], 0.01f)
    }

    @Test fun rotatedShapesAndArrowsHit() {
        val line = ShapeObj(1, ShapeKind.LINE, Frame(100f, 100f, 100f, 0f, (PI / 4).toFloat()), 0, 2f)
        assertTrue(line.hit(150f + 20f, 100f + 20f, 0f)); assertFalse(line.hit(150f + 40f, 100f - 40f + 60f, 0f))
        val rect = ShapeObj(2, ShapeKind.RECT, Frame(0f, 0f, 100f, 40f, (PI / 2).toFloat()), 0, 2f)
        assertTrue(rect.hit(50f, 70f, 0f))      // on the rotated top edge
        assertFalse(rect.hit(50f, 20f, 0f))     // inside, unfilled
        assertTrue(rect.copy(fillArgb = 1).hit(50f, 20f, 0f))
        val arrow = ArrowObj(3, floatArrayOf(0f, 0f, 100f, 100f), ArrowStyle.STRAIGHT, argb = 0)
        assertTrue(arrow.hit(50f, 53f, 0f)); assertFalse(arrow.hit(50f, 80f, 0f))
        val t = SelTransform().also { it.set(0f, 0f, 10f, 0f, 2f, 0f) }
        val moved = arrow.transformed(t)
        assertEquals(10f, moved.pts[0], 1e-4f); assertEquals(210f, moved.pts[2], 1e-4f)
    }

    // ---- snapping ----
    @Test fun snapping() {
        val e = SnapLevel.MEDIUM.angleTol
        assertEquals(0f, Snapping.snapAngle(e * 0.5f, SnapLevel.MEDIUM), 1e-6f)
        assertEquals((PI / 4).toFloat(), Snapping.snapAngle((PI / 4).toFloat() - e * 0.5f, SnapLevel.MEDIUM), 1e-6f)
        assertEquals(0.3f, Snapping.snapAngle(0.3f, SnapLevel.MEDIUM), 0f)
        assertEquals(0.3f, Snapping.snapAngle(0.3f, SnapLevel.OFF), 0f)
        // Strong also snaps to 15°.
        assertEquals((PI / 12).toFloat(), Snapping.snapAngle((PI / 12).toFloat() + 0.08f, SnapLevel.STRONG), 1e-6f)
        val out = FloatArray(2)
        Snapping.snapSquare(100f, -96f, SnapLevel.MEDIUM, out); assertEquals(98f, out[0], 1e-4f); assertEquals(-98f, out[1], 1e-4f)
        Snapping.snapSquare(100f, 60f, SnapLevel.MEDIUM, out); assertEquals(60f, out[1], 0f)
        val targets = floatArrayOf(0f, 297.5f, 595f)
        assertEquals(-2f, Snapping.snapSpan(2f, 102f, floatArrayOf(0f), 1, SnapLevel.MEDIUM), 1e-4f) // left edge → 0
        assertEquals(0f, Snapping.snapSpan(20f, 120f, targets, 3, SnapLevel.MEDIUM), 0f) // nothing in range
        assertEquals(-2.5f, Snapping.snapSpan(250f, 350f, targets, 3, SnapLevel.STRONG), 1e-4f) // centre 300 → page centre 297.5
        assertEquals(0f, Snapping.snapSpan(2f, 102f, floatArrayOf(0f), 1, SnapLevel.OFF), 0f)
    }

    @Test fun selectionGestureMoveScaleRotate() {
        val g = SelectionGesture()
        g.level = SnapLevel.OFF
        val obj = ShapeObj(1, ShapeKind.RECT, Frame(100f, 100f, 100f, 60f), 0)
        g.setItems(emptyList(), listOf(obj), allLocked = false)
        assertTrue(g.has)
        // Move: grab inside, drag by (30, −20).
        assertEquals(SelectionGesture.Mode.MOVE, g.grab(150f, 130f, 12f, 30f, emptyList(), 595f, 842f))
        g.drag(180f, 110f)
        assertEquals(30f, g.xf.dx, 1e-4f); assertEquals(-20f, g.xf.dy, 1e-4f)
        // Scale from the bottom-right corner: dragging it twice as far from the opposite corner doubles the size.
        g.setItems(emptyList(), listOf(obj), false)
        val cx = g.cornerX(2); val cy = g.cornerY(2); val ox = g.cornerX(0); val oy = g.cornerY(0)
        assertEquals(SelectionGesture.Mode.SCALE, g.grab(cx, cy, 12f, 30f, emptyList(), 595f, 842f))
        g.drag(ox + (cx - ox) * 2, oy + (cy - oy) * 2)
        assertEquals(2f, g.xf.s, 1e-3f)
        val scaled = obj.transformed(g.xf)
        assertEquals(200f, scaled.frame.w, 0.1f)
        assertEquals(scaled.frame.x + scaled.frame.w / 2, g.xf.mapX(obj.frame.cx, obj.frame.cy), 0.01f) // centre moved away from the fixed corner
        // Rotate by 90° from the knob.
        g.setItems(emptyList(), listOf(obj), false)
        val kx = g.knobX(30f); val ky = g.knobY(30f)
        assertEquals(SelectionGesture.Mode.ROTATE, g.grab(kx, ky, 12f, 30f, emptyList(), 595f, 842f))
        g.drag(g.cx + 100f, g.cy) // knob swung from straight up to straight right
        assertEquals((PI / 2).toFloat(), g.xf.a, 0.02f)
        // Locked-only selection can't be transformed.
        g.setItems(emptyList(), listOf(obj.withLocked(true)), allLocked = true)
        assertEquals(SelectionGesture.Mode.NONE, g.grab(150f, 130f, 12f, 30f, emptyList(), 595f, 842f))
    }

    @Test fun moveSnapsToPageEdge() {
        val g = SelectionGesture()
        g.level = SnapLevel.MEDIUM
        val obj = ShapeObj(1, ShapeKind.RECT, Frame(100f, 100f, 100f, 60f), 0)
        g.setItems(emptyList(), listOf(obj), false)
        g.grab(150f, 130f, 12f, 30f, emptyList(), 595f, 842f)
        g.drag(150f - 100f + 2f, 130f) // the object's left edge ends 2pt from the page edge
        assertEquals(-100f, g.xf.dx, 0.01f) // snapped flush to the page edge
    }

    // ---- mind map ----
    @Test fun mindMapTidyTree() {
        fun item(id: Long, parent: Long, x: Float, y: Float) = MindMapLayout.Item(id, parent, x, y, 80f, 30f)
        val items = listOf(
            item(1, 0, 100f, 400f), item(2, 1, 500f, 10f), item(3, 1, 190f, 900f), item(4, 1, 300f, 123f),
            item(5, 2, 0f, 0f), item(6, 2, 0f, 0f), item(7, 2, 0f, 0f),
        )
        val pos = MindMapLayout.layout(items)
        val byId = items.associateBy { it.id }
        fun cy(id: Long) = pos.getValue(id).y + byId.getValue(id).h / 2
        assertEquals(100f, pos.getValue(1).x, 0f); assertEquals(415f, cy(1), 0.01f) // root stays
        // Children sit right of the parent, in order of their old y.
        for (k in listOf(2L, 3L, 4L)) assertEquals(100f + 80f + MindMapLayout.H_GAP, pos.getValue(k).x, 0.01f)
        assertTrue(cy(2) < cy(4) && cy(4) < cy(3))
        // Parent centred on its children's span.
        assertEquals((cy(2) + cy(3).coerceAtLeast(cy(4))) / 2, cy(1), 60f)
        assertEquals((cy(5) + cy(7)) / 2, cy(2), 0.01f)
        // No two nodes in the same column overlap.
        for (a in items) for (b in items) if (a.id < b.id && pos.getValue(a.id).x == pos.getValue(b.id).x) {
            val ya = pos.getValue(a.id).y; val yb = pos.getValue(b.id).y
            assertTrue("$a overlaps $b", ya + 30f <= yb + 0.01f || yb + 30f <= ya + 0.01f)
        }
        // Idempotent.
        val again = MindMapLayout.layout(items.map { item(it.id, it.parentId, pos.getValue(it.id).x, pos.getValue(it.id).y) })
        for (i in items) assertEquals(pos.getValue(i.id).y, again.getValue(i.id).y, 0.01f)
    }

    @Test fun mindMapTwoTreesDoNotOverlap() {
        val items = listOf(
            MindMapLayout.Item(1, 0, 0f, 100f, 80f, 30f), MindMapLayout.Item(2, 1, 0f, 0f, 80f, 30f), MindMapLayout.Item(3, 1, 0f, 0f, 80f, 30f),
            MindMapLayout.Item(4, 1, 0f, 0f, 80f, 30f), MindMapLayout.Item(10, 0, 0f, 110f, 80f, 30f), MindMapLayout.Item(11, 10, 0f, 0f, 80f, 30f),
        )
        val pos = MindMapLayout.layout(items)
        val treeA = listOf(1L, 2L, 3L, 4L).map { pos.getValue(it).y }
        val treeB = listOf(10L, 11L).map { pos.getValue(it).y }
        assertTrue(treeB.min() >= treeA.max() + 30f - 0.01f)
    }

    // ---- selection + undo ----
    private fun docWith(): InkDocument {
        val s = InkStroke(1, InkTool.PEN, 0xFF000000.toInt(), 2f, FloatArray(InkStroke.STRIDE * 3) { if (it % InkStroke.STRIDE == 0) (it / InkStroke.STRIDE) * 10f + 50f else if (it % InkStroke.STRIDE == 1) 60f else 0f })
        return InkDocument(listOf(vn.noteri.core.model.PageInk(listOf(s))), initialObjects = listOf(listOf(ShapeObj(2, ShapeKind.RECT, Frame(200f, 200f, 100f, 50f), 0))))
    }

    @Test fun lassoSelectsMostlyInside() {
        val d = docWith()
        val loop = floatArrayOf(30f, 30f, 120f, 30f, 120f, 100f, 30f, 100f)
        val r = Lasso.select(d.strokes(0), d.objects(0), loop, 4)
        assertEquals(setOf(1L), r.strokes); assertTrue(r.objects.isEmpty())
        val both = Lasso.select(d.strokes(0), d.objects(0), floatArrayOf(0f, 0f, 400f, 0f, 400f, 400f, 0f, 400f), 4)
        assertEquals(setOf(1L), both.strokes); assertEquals(setOf(2L), both.objects)
        val tap = Lasso.pick(d.strokes(0), d.objects(0), 250f, 200f, 6f) // on the rect's top edge
        assertEquals(setOf(2L), tap.objects)
        assertTrue(Lasso.pick(d.strokes(0), d.objects(0), 500f, 500f, 6f).isEmpty)
    }

    @Test fun selectionEditsAreUndoable() {
        val d = docWith(); val u = UndoStack(d); val sel = SelectionModel()
        sel.set(0, setOf(1L), setOf(2L))
        // Move
        u.push(SelectionActions.transform(d, sel, SelTransform.move(10f, 5f))!!)
        assertEquals(60f, d.strokes(0)[0].x(0), 1e-4f); assertEquals(210f, (d.objects(0)[0] as ShapeObj).frame.x, 1e-4f)
        u.undo(); assertEquals(50f, d.strokes(0)[0].x(0), 1e-4f); assertEquals(200f, (d.objects(0)[0] as ShapeObj).frame.x, 1e-4f)
        u.redo(); assertEquals(60f, d.strokes(0)[0].x(0), 1e-4f)
        u.undo()
        // Duplicate: new ids, undo removes them.
        val dup = SelectionActions.duplicate(d, sel)!!
        u.push(dup.edit)
        assertEquals(2, d.strokes(0).size); assertEquals(2, d.objects(0).size)
        assertTrue(dup.objectIds.none { it == 2L } && dup.strokeIds.none { it == 1L })
        u.undo(); assertEquals(1, d.strokes(0).size); assertEquals(1, d.objects(0).size)
        // Recolour + lock + delete (order restored on undo).
        u.push(SelectionActions.recolor(d, sel, 0xFF2E7D5B.toInt())!!)
        assertEquals(0xFF2E7D5B.toInt(), d.strokes(0)[0].argb); assertEquals(0xFF2E7D5B.toInt(), (d.objects(0)[0] as ShapeObj).argb)
        u.push(SelectionActions.setLocked(d, sel, true)!!)
        assertTrue(d.objects(0)[0].locked)
        assertNull(SelectionActions.transform(d, SelectionModel().also { it.set(0, emptySet(), setOf(2L)) }, SelTransform.move(5f, 5f))) // locked: no move
        u.undo()
        u.push(SelectionActions.delete(d, sel)!!)
        assertTrue(d.strokes(0).isEmpty() && d.objects(0).isEmpty())
        u.undo(); assertEquals(1, d.strokes(0).size); assertEquals(1, d.objects(0).size)
        assertTrue(d.dirty.contains(0))
    }

    @Test fun heldItemsAreHiddenFromRendering() {
        val d = docWith()
        assertEquals(1, d.renderStrokes(0).size)
        d.hold(0, setOf(1L, 2L))
        assertTrue(d.renderStrokes(0).isEmpty()); assertTrue(d.renderObjects(0).isEmpty())
        assertEquals(1, d.strokes(0).size) // the document itself still has them
        d.hold(0, emptySet())
        assertEquals(1, d.renderStrokes(0).size)
    }

    @Test fun mindChildAddedWithLayoutIsOneStep() {
        val root = MindNode(1, Frame(100f, 100f, 80f, 30f), "Gốc", 0, 0)
        val kid = MindNode(2, Frame(300f, 300f, 80f, 30f), "Nhánh", 0, 1)
        val d = InkDocument(listOf(vn.noteri.core.model.PageInk()), initialObjects = listOf(listOf(root, kid)))
        val u = UndoStack(d)
        val node = MindNode(3, Frame(0f, 0f, 80f, 30f), "Mới", 0, 1)
        val tree = SelectionActions.mindMapOf(d, 0, listOf(root)) + node
        u.push(SelectionActions.addWithLayout(0, node, SelectionActions.autoLayout(d, 0, tree)))
        assertEquals(3, d.objects(0).size)
        val moved = d.objects(0).filterIsInstance<MindNode>().associateBy { it.id }
        assertTrue(abs(moved.getValue(2).frame.cy - moved.getValue(3).frame.cy) >= 30f) // no overlap
        u.undo()
        assertEquals(2, d.objects(0).size); assertEquals(300f, (d.objects(0)[1] as MindNode).frame.x, 0f)
    }

    // ---- storage + images ----
    @Test fun objectsRoundTripAndSurviveBadElements() {
        val list: List<PageObject> = listOf(
            TextBox(1, Frame(10f, 20f, 200f, 40f, 0.3f), "Tiếng Việt có dấu: ắ ằ ẳ ẵ ặ", 0xFF1E2433.toInt(), 20f, true),
            ImageObj(2, Frame(0f, 0f, 100f, 80f), "abc123", flipX = true, crop = Crop(0.1f, 0f, 0.9f, 1f), locked = true),
            ShapeObj(3, ShapeKind.TRIANGLE, Frame(5f, 5f, 50f, 50f), 7, 3f, fillArgb = 99),
            ArrowObj(4, floatArrayOf(0f, 0f, 50f, 20f, 100f, 0f), ArrowStyle.CURVE, argb = 5),
            MindNode(5, Frame(1f, 2f, 3f, 4f), "gốc", 9, 0),
        )
        val back = ObjectCodec.decode(ObjectCodec.encode(list))
        assertEquals(0, back.dropped); assertEquals(5, back.objects.size)
        assertEquals(list[0], back.objects[0]); assertEquals(list[1], back.objects[1]); assertEquals(list[2], back.objects[2]); assertEquals(list[4], back.objects[4])
        val arrow = back.objects[3] as ArrowObj
        assertTrue(arrow.pts.contentEquals((list[3] as ArrowObj).pts)); assertEquals(ArrowStyle.CURVE, arrow.style)
        val bad = """{"v":1,"objects":[{"t":"text","id":1,"frame":{"x":0,"y":0,"w":1,"h":1},"text":"a","argb":1},{"t":"future-thing","id":9},{"oops":true}]}"""
        val r = ObjectCodec.decode(bad.toByteArray())
        assertEquals(1, r.objects.size); assertEquals(2, r.dropped)
        assertTrue(ObjectCodec.decode("not json".toByteArray()).dropped > 0)
    }

    @Test fun cropKeepsVisiblePixelsInPlace() {
        val img = ImageObj(1, Frame(100f, 100f, 200f, 100f), "x")
        val c = img.cropped(Crop(0.25f, 0f, 1f, 1f))   // cut the left quarter
        assertEquals(150f, c.frame.w, 1e-3f); assertEquals(100f, c.frame.h, 1e-3f)
        assertEquals(150f, c.frame.x, 1e-3f)            // left edge moved right by 50
        assertEquals(300f, c.frame.x + c.frame.w, 1e-3f) // right edge unchanged
        val flipped = img.copy(flipX = true).cropped(Crop(0.25f, 0f, 1f, 1f))
        assertEquals(100f, flipped.frame.x, 1e-3f)      // mirrored image: the cut part was on the right
        val back = c.cropped(Crop())
        assertEquals(img.frame.x, back.frame.x, 1e-3f); assertEquals(img.frame.w, back.frame.w, 1e-3f)
        assertEquals(c, c.cropped(Crop(0.25f, 0f, 0.26f, 1f))) // refuses degenerate crops
    }
}
