package vn.noteri

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.design.paper.AnswerLayout
import vn.noteri.core.design.paper.AnswerLayouts
import vn.noteri.core.design.paper.Bubble
import vn.noteri.core.design.paper.MarkPainter
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperGroup
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.editor.canvas.InkSurfaceView
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.canvas.SheetTaps
import vn.noteri.feature.editor.canvas.SurfaceCallbacks
import vn.noteri.feature.editor.canvas.SurfaceConfig
import vn.noteri.feature.editor.canvas.ViewTransform
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.input.InputRouter
import vn.noteri.feature.editor.input.ZoomPan
import vn.noteri.feature.editor.objects.Answers
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.ObjectCodec
import vn.noteri.feature.editor.objects.PagePaper
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.TapeObj
import vn.noteri.feature.editor.select.Lasso
import vn.noteri.feature.editor.tools.ToolKind
import vn.noteri.feature.editor.undo.AddPage
import vn.noteri.feature.editor.undo.Command
import vn.noteri.feature.editor.undo.DeletePage
import vn.noteri.feature.editor.undo.UndoStack
import vn.noteri.feature.export.ExportOptions
import vn.noteri.feature.export.ExportScope
import vn.noteri.feature.export.ExportSource
import vn.noteri.feature.export.PageExporter
import vn.noteri.feature.pdf.PageGeom
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Answer sheets that can be filled in, and pages that bring their own paper. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class P42SheetsTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val mm = SheetTaps.MM
    private val all get() = AnswerLayouts.styles.associateWith { AnswerLayouts.of(it)!! }
    private fun AnswerLayout.bubble(key: String, value: Int) = bubbles.single { it.group == groupOf(key) && it.value == value }

    // ---- layout ----
    @Test fun everyFormatHasItsQuestions() {
        val expect = mapOf(PaperStyle.ANSWERS_THPT to listOf(40, 8, 6, 8), PaperStyle.ANSWERS_18 to listOf(18, 4, 6, 6), PaperStyle.ANSWERS_12 to listOf(12, 4, 6, 6),
            PaperStyle.ANSWERS_HSG to listOf(40, 16, 12, 8), PaperStyle.ANSWERS_50 to listOf(50, 0, 0, 6))
        assertEquals(expect.keys, all.keys)
        for ((style, n) in expect) {
            val a = all.getValue(style); val (one, two, three, sbd) = n
            assertTrue("$style is an exam form", style.form && style.group == PaperGroup.EXAM)
            assertEquals("$style", (sbd + 4) * 10 + one * 4 + two * 8 + three * 43, a.bubbles.size)
            assertEquals("$style: unique keys", a.groups.size, a.groups.map { it.key }.toSet().size)
            assertEquals("$style", (sbd + 4) + three * 4, a.cells.size)
            assertEquals("$style: no choice twice", a.bubbles.size, a.bubbles.map { it.group to it.value }.toSet().size)
        }
        assertNull(AnswerLayouts.of(PaperStyle.LINED))
    }

    @Test fun nothingOverlapsAndAllStaysOnThePage() {
        for ((style, a) in all) {
            for (b in a.bubbles) assertTrue("$style ${b.label} ${b.x},${b.y}", b.x - b.r >= 14f && b.x + b.r <= 196f && b.y - b.r >= 8f && b.y + b.r <= 289f)
            for (i in a.bubbles.indices) for (j in 0 until i) {
                val p = a.bubbles[i]; val q = a.bubbles[j]
                assertTrue("$style: bubbles ${p.x},${p.y} and ${q.x},${q.y}", hypot(p.x - q.x, p.y - q.y) > p.r + q.r + 0.4f)
            }
            for (i in a.boxes.indices) for (j in 0 until i) {
                val p = a.boxes[i]; val q = a.boxes[j]
                assertTrue("$style: boxes", p.x + p.w <= q.x || q.x + q.w <= p.x || p.y + p.h <= q.y || q.y + q.h <= p.y)
            }
            for (b in a.bubbles) assertTrue("$style: every bubble lies in a box", a.boxes.any { b.x - b.r >= it.x && b.x + b.r <= it.x + it.w && b.y - b.r >= it.y && b.y + b.r <= it.y + it.h })
            for (b in a.bubbles) assertTrue("$style: bubbles are large enough", b.r >= 1.85f)
        }
    }

    @Test fun everyBubbleAnswersToATapOnAndBesideItsCentre() {
        val taps = SheetTaps(NoCache)
        for ((style, a) in all) for (b in a.bubbles) {
            fun hit(x: Float, y: Float, pen: Boolean) = taps.find(Paper(style), x * mm, y * mm, x * mm, y * mm, pen, tap = true)
            assertSame(b, hit(b.x, b.y, true))
            for (k in 0 until 8) {
                val dx = cos(k * Math.PI / 4).toFloat() * b.r * 0.95f; val dy = sin(k * Math.PI / 4).toFloat() * b.r * 0.95f
                assertSame("$style ${a.groups[b.group].key}=${b.value} dir $k", b, hit(b.x + dx, b.y + dy, false)); assertSame(b, hit(b.x + dx, b.y + dy, true))
            }
        }
        // Empty paper is not a bubble.
        assertNull(taps.find(Paper(PaperStyle.ANSWERS_THPT), 40f * mm, 47f * mm, 40f * mm, 47f * mm, false, true))
        assertNull(taps.find(Paper(PaperStyle.LINED), 300f, 400f, 300f, 400f, false, true))
    }

    @Test fun strokesThatLeaveTheBubbleAreWriting() {
        val a = all.getValue(PaperStyle.ANSWERS_18); val b = a.bubble("1.7", 2); val taps = SheetTaps(NoCache); val p = Paper(PaperStyle.ANSWERS_18)
        fun span(half: Float, pen: Boolean, tap: Boolean = false) = taps.find(p, (b.x - half) * mm, (b.y - half) * mm, (b.x + half) * mm, (b.y + half) * mm, pen, tap)
        assertSame("a scribble inside fills it", b, span(b.r * 0.9f, true)); assertNull("a letter over it is ink", span(b.r * 1.6f, true)); assertNull(span(b.r * 1.6f, false))
        assertNull("starts there, goes on", taps.find(p, b.x * mm, b.y * mm, (b.x + 30f) * mm, (b.y + 1f) * mm, true, false))
    }

    // ---- choosing ----
    @Test fun oneAnswerPerGroupAndASecondTapClears() {
        val a = all.getValue(PaperStyle.ANSWERS_THPT)
        var m = a.choose(emptyMap(), a.bubble("1.12", 1)); assertEquals(mapOf("1.12" to 1), m)
        m = a.choose(m, a.bubble("1.12", 3)); assertEquals("the answer moves", mapOf("1.12" to 3), m)
        assertEquals("a scribble on a filled one leaves it", m, a.choose(m, a.bubble("1.12", 3), keep = true))
        m = a.choose(m, a.bubble("2.3b", 1)); m = a.choose(m, a.bubble("2.3b", 0)); assertEquals(0, m["2.3b"])
        m = a.choose(m, a.bubble("1.12", 3)); assertEquals(mapOf("2.3b" to 0), m)
        for (b in a.bubbles) assertEquals(1, a.choose(emptyMap(), b).size)
    }

    @Test fun shortAnswersHoldASignOneCommaAndDigits() {
        val a = all.getValue(PaperStyle.ANSWERS_12); var m = emptyMap<String, Int>()
        for ((c, v) in listOf(1 to AnswerLayout.MINUS, 2 to 3, 3 to AnswerLayout.COMMA, 4 to 5)) m = a.choose(m, a.bubble("3.2.$c", v))
        assertEquals("−3,5", (1..4).joinToString("") { AnswerLayout.symbol(m.getValue("3.2.$it")) })
        m = a.choose(m, a.bubble("3.2.2", AnswerLayout.COMMA))
        assertEquals("the comma moves", mapOf("3.2.1" to 10, "3.2.2" to 11, "3.2.4" to 5), m)
        m = a.choose(m, a.bubble("3.5.3", AnswerLayout.COMMA)); assertEquals("another question keeps its own", 11, m["3.2.2"])
    }

    @Test fun talliesCountWholeQuestions() {
        val a = all.getValue(PaperStyle.ANSWERS_18)
        val s = Answers(1, PaperStyle.ANSWERS_18, mapOf("1.1" to 0, "1.18" to 2, "2.1a" to 1, "2.1b" to 0, "2.1c" to 1, "2.1d" to 1, "2.2a" to 1, "3.6.4" to 7, "s0" to 1))
        assertEquals(listOf("2/18", "1/4", "1/6"), s.tally); assertEquals(3, a.parts.size)
        assertEquals(listOf("0/50"), Answers(1, PaperStyle.ANSWERS_50).tally)
    }

    // ---- objects ----
    @Test fun savedReadAndUndone() {
        val doc = InkDocument(listOf(PageInk(emptyList()))); val undo = UndoStack(doc); val a = all.getValue(PaperStyle.ANSWERS_50)
        fun tick(k: String, v: Int) = undo.push(Answers.edit(doc, 0, PaperStyle.ANSWERS_50, a.bubble(k, v))!!)
        tick("1.1", 0); tick("1.2", 1); tick("1.1", 3)
        assertEquals("one object", 1, doc.objects(0).size); assertEquals(mapOf("1.1" to 3, "1.2" to 1), Answers.on(doc.objects(0))!!.marks)
        val saved = doc.objects(0) + PagePaper.of(9, Paper(PaperStyle.CORNELL, PaperSize.A5, 2))
        val back = ObjectCodec.decode(ObjectCodec.encode(saved)); assertEquals(0, back.dropped); assertEquals(saved, back.objects)
        assertEquals("2/50", (back.objects[0] as Answers).tally[0]); assertEquals(Paper(PaperStyle.CORNELL, PaperSize.A5, 2), PagePaper.own(back.objects))
        undo.undo(); assertEquals(mapOf("1.1" to 0, "1.2" to 1), Answers.on(doc.objects(0))!!.marks)
        undo.undo(); undo.undo(); assertTrue(doc.objects(0).isEmpty()); undo.redo(); assertEquals(mapOf("1.1" to 0), Answers.on(doc.objects(0))!!.marks)
        tick("1.1", 0); assertTrue("the last one cleared takes the object along", doc.objects(0).isEmpty())
    }

    @Test fun nothingSelectsThem() {
        val objs = listOf<PageObject>(PagePaper.of(1, Paper(PaperStyle.ANSWERS_50)), Answers(2, PaperStyle.ANSWERS_50, mapOf("1.1" to 0)))
        val poly = floatArrayOf(-50f, -50f, 700f, -50f, 700f, 900f, -50f, 900f)
        assertTrue(Lasso.select(emptyList(), objs, poly, 4).isEmpty); assertNull(Lasso.top(objs, 1f, 1f, 50f)); assertTrue(objs.all { it.ofPage })
    }

    @Test fun aPageWithItsOwnPaperTravelsAndUndoes() {
        val own = PagePaper.of(5, Paper(PaperStyle.ANSWERS_18)); val w = PageLayout.PAGE_W
        val doc = InkDocument(List(3) { PageInk(emptyList()) }); val undo = UndoStack(doc); val layout = PageLayout(Paper(size = PaperSize.SQUARE), 3)
        fun sync() = layout.setCount(doc.pageCount, doc.worldHeights(w))
        undo.push(AddPage(1, PageGeom(595f, 842f, -1), listOf(own))); sync()
        assertEquals(PaperStyle.ANSWERS_18, doc.ownPaper(1)!!.style); assertEquals(listOf(w, w * 297 / 210, w, w), (0..3).map { layout.height(it) })
        undo.push(AddPage(0)); sync(); assertNull(doc.ownPaper(1)); assertEquals(w * 297 / 210, layout.height(2), 0.01f)
        undo.push(DeletePage(2)); sync(); assertTrue((0 until doc.pageCount).all { doc.ownPaper(it) == null }); assertEquals(w, layout.height(2), 0f)
        undo.undo(); sync(); assertEquals(own, doc.objects(2).single()); undo.undo(); undo.undo(); sync(); assertEquals(3, doc.pageCount); assertEquals(w, layout.height(1), 0f)
        // In a PDF the page is a blank one with its own height.
        val pdf = InkDocument(List(2) { PageInk(emptyList()) }, List(2) { PageGeom(800f, 450f, it) })
        UndoStack(pdf).push(AddPage(1, PageGeom(595f, 595f * 297 / 210, -1), listOf(own)))
        assertTrue(pdf.geom!![1].blank); assertEquals(w * 297 / 210, pdf.worldHeights(w)!![1], 0.01f); assertEquals(1, pdf.geom!![2].src)
    }

    @Test fun exportsPrintTheOwnPaperAndTheMarks() {
        val a = all.getValue(PaperStyle.ANSWERS_18); val b = a.bubble("1.3", 2); val marks = Answers(6, PaperStyle.ANSWERS_18, mapOf("1.3" to 2))
        fun src(vararg o: PageObject) = ExportSource(Paper(size = PaperSize.SQUARE), 2, null, { emptyList() }, { if (it == 1) o.toList() else emptyList() })
        val s = src(PagePaper.of(5, Paper(PaperStyle.ANSWERS_18)), marks); val e = PageExporter()
        val p = e.plan(s, ExportOptions(scope = ExportScope.ALL, includeOutside = true), 0)
        assertEquals(595 to 595, p[0].outW to p[0].outH); assertEquals("the form is A4 and not widened", 595 to 841, p[1].outW to p[1].outH)
        val out = java.io.ByteArrayOutputStream(); e.writePng(s, listOf(p[1]), out) { "" }
        val bmp = android.graphics.BitmapFactory.decodeByteArray(out.toByteArray(), 0, out.size()); val k = bmp.width / 210f
        assertEquals(MarkPainter.argb(0), bmp.getPixel((b.x * k).toInt(), (b.y * k).toInt()))
        assertNotEquals("another answer stays open", MarkPainter.argb(0), a.bubble("1.4", 2).let { bmp.getPixel(((it.x + it.r * 0.7f) * k).toInt(), (it.y * k).toInt()) })
    }

    // ---- the real surface ----
    private inner class Rig(kind: ToolKind, objs: List<PageObject> = emptyList(), paper: Paper = Paper(PaperStyle.ANSWERS_18)) {
        val doc = InkDocument(listOf(PageInk(emptyList())), initialObjects = listOf(objs)); val undo = UndoStack(doc); var asked = 0
        val v = InkSurfaceView(ctx).also {
            it.config = SurfaceConfig(kind = kind, reducedMotion = true)
            it.callbacks = object : SurfaceCallbacks {
                override fun commit(page: Int, stroke: InkStroke) = Unit
                override fun eraseLive(page: Int, ids: Set<Long>) = Unit
                override fun eraseEnd() = Unit
                override fun undo() = Unit
                override fun redo() = Unit
                override fun visiblePage(page: Int) = Unit
                override fun stylusSeen() = Unit
                override fun edit(cmd: Command) = undo.push(cmd)
                override fun requestText(page: Int, objectId: Long, x: Float, y: Float) { asked++ }
            }
            it.bind(doc, paper, 0)
            it.measure(View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY)); it.layout(0, 0, 1000, 1600)
        }
        val marks get() = Answers.on(doc.objects(0))?.marks.orEmpty()
        fun tap(b: Bubble, pen: Boolean = false) {
            SystemClock.sleep(1000); val t = SystemClock.uptimeMillis()
            for (a in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val p = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = if (pen) MotionEvent.TOOL_TYPE_STYLUS else MotionEvent.TOOL_TYPE_FINGER })
                val c = arrayOf(MotionEvent.PointerCoords().apply { x = v.transform.toScreenX(b.x * mm); y = v.transform.toScreenY(b.y * mm); pressure = 1f; touchMajor = 20f })
                v.onTouchEvent(MotionEvent.obtain(t, SystemClock.uptimeMillis(), a, 1, p, c, 0, 0, 1f, 1f, 0, 0, 0x1002, 0)); SystemClock.sleep(50)
            }
        }
        fun pixel(b: Bubble): Int { val m = Bitmap.createBitmap(1000, 1600, Bitmap.Config.ARGB_8888); v.draw(Canvas(m)); return m.getPixel(v.transform.toScreenX(b.x * mm).toInt(), v.transform.toScreenY(b.y * mm).toInt()) }
    }

    @Test fun tapsFillAndMoveTheAnswer() {
        val a = all.getValue(PaperStyle.ANSWERS_18); val b1 = a.bubble("1.2", 1); val b2 = a.bubble("1.2", 3); val dark = MarkPainter.argb(0)
        // Pen taps of the writing tools have no native ink here: the router test covers them.
        for ((k, pen) in listOf(ToolKind.CURSOR to false, ToolKind.CURSOR to true, ToolKind.LASSO to true, ToolKind.INK to false)) {
            val r = Rig(k); assertNotEquals(dark, r.pixel(b1))
            r.tap(b1, pen); assertEquals("$k pen=$pen", mapOf("1.2" to 1), r.marks); assertEquals("drawn at once", dark, r.pixel(b1))
            r.tap(b2, pen); assertEquals(mapOf("1.2" to 3), r.marks); assertNotEquals(dark, r.pixel(b1)); assertEquals(dark, r.pixel(b2))
            assertTrue(r.v.selection.isEmpty)
            r.undo.undo(); r.v.refresh(); assertEquals(dark, r.pixel(b1)); r.tap(b1, pen); assertTrue(r.doc.objects(0).isEmpty())
        }
        val text = Rig(ToolKind.TEXT); text.tap(b1); assertTrue("the text tool writes", text.marks.isEmpty()); text.tap(b1); assertEquals("a finger tap reaches the text tool", 1, text.asked)
        val rub = Rig(ToolKind.ERASER); rub.tap(b1, true); assertTrue(rub.marks.isEmpty())
    }

    @Test fun tapeComesBeforeTheSheetAndOwnPaperIsASheet() {
        val a = all.getValue(PaperStyle.ANSWERS_18); val b = a.bubble("1.2", 1)
        val r = Rig(ToolKind.CURSOR, listOf(TapeObj(9, Frame(b.x * mm - 20f, b.y * mm - 10f, 40f, 20f), 0xFFFFCC00.toInt())))
        r.tap(b); assertTrue(r.marks.isEmpty()); assertEquals(setOf(9L), r.v.tapes.lifted)
        val own = Rig(ToolKind.CURSOR, listOf(PagePaper.of(3, Paper(PaperStyle.ANSWERS_18))), Paper(PaperStyle.LINED)); own.tap(b); assertEquals(mapOf("1.2" to 1), own.marks)
        assertEquals(MarkPainter.argb(0), own.pixel(b)); assertEquals(PaperStyle.ANSWERS_18, own.doc.ownPaper(0)!!.style)
        val lined = Rig(ToolKind.CURSOR, paper = Paper(PaperStyle.LINED)); lined.tap(b); assertTrue(lined.doc.objects(0).isEmpty())
    }

    @Test fun thePenFillsABubbleWithATapOrAScribbleOnly() {
        var cancels = 0; var finishes = 0; var spans = ArrayList<Float>(); var bubble = true
        val zoom = ZoomPan(View(ctx), ViewTransform(), object : ZoomPan.Host {
            override fun bounds(out: FloatArray) = Unit
            override fun fitScale() = 1f
            override fun reducedMotion() = true
            override fun onTransform() = Unit
            override fun onSettled() = Unit
        })
        val router = InputRouter(ctx, zoom, object : InputRouter.Ink {
            override fun start(ev: MotionEvent, stylus: Boolean) = true
            override fun move(ev: MotionEvent) = Unit
            override fun finish(ev: MotionEvent) { finishes++ }
            override fun cancel() { cancels++ }
        }, object : InputRouter.Eraser {
            override fun begin(sx: Float, sy: Float) = Unit
            override fun moveTo(sx: Float, sy: Float) = Unit
            override fun end() = Unit
        }, object : InputRouter.Host {
            override fun kind() = ToolKind.INK
            override fun undo() = Unit
            override fun redo() = Unit
            override fun stylusSeen() = Unit
            override fun drawing(active: Boolean) = Unit
            override fun tapSheet(l: Float, t: Float, r: Float, b: Float, stylus: Boolean, tap: Boolean): Boolean { spans += r - l; return bubble && r - l <= 40f }
        })
        fun touch(t: Long, vararg xs: Float) {
            fun e(a: Int, at: Long, x: Float) = router.onTouch(MotionEvent.obtain(t, at, a, 1, arrayOf(MotionEvent.PointerProperties().apply { toolType = MotionEvent.TOOL_TYPE_STYLUS }),
                arrayOf(MotionEvent.PointerCoords().apply { this.x = x; y = 50f; pressure = 1f }), 0, 0, 1f, 1f, 0, 0, 0x1002, 0))
            e(MotionEvent.ACTION_DOWN, t, xs[0]); xs.forEachIndexed { i, x -> e(MotionEvent.ACTION_MOVE, t + 10 + i * 10, x) }; e(MotionEvent.ACTION_UP, t + 20 + xs.size * 10, xs.last())
        }
        touch(10_000, 50f); assertEquals(1 to 0, cancels to finishes)
        touch(10_200, 50f, 80f, 45f, 85f); assertEquals("a scribble, right after another tick", 2 to 0, cancels to finishes); assertEquals(40f, spans.last(), 0f)
        touch(12_000, 50f, 200f, 52f); assertEquals("a stroke that comes back is still a stroke", 2 to 1, cancels to finishes); assertEquals(150f, spans.last(), 0f)
        bubble = false; touch(14_000, 50f); assertEquals("a dot beside the bubbles is ink", 2 to 2, cancels to finishes)
    }

    private object NoCache : vn.noteri.feature.editor.canvas.PageCache {
        override fun draw(canvas: Canvas, f: vn.noteri.feature.editor.canvas.PageFrame) = Unit
        override fun append(page: Int, from: Int, to: Int, stroke: InkStroke, w: Float, h: Float, light: Boolean) = false
        override fun advance(page: Int, from: Int, to: Int) = Unit
        override fun invalidate(page: Int, l: Float, t: Float, r: Float, b: Float) = Unit
        override fun trim(first: Int, last: Int) = Unit
        override fun clear() = Unit
        override fun release() = Unit
    }
}
