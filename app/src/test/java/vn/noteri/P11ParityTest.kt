package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.noteri.core.design.PaperColors
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperDensity
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.ArrowObj
import vn.noteri.feature.editor.objects.ArrowStyle
import vn.noteri.feature.editor.objects.EdgeSpec
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.HeadStyle
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.ObjMeta
import vn.noteri.feature.editor.objects.ObjectCodec
import vn.noteri.feature.editor.objects.ShapeKind
import vn.noteri.feature.editor.objects.ShapeObj
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.select.Lasso
import vn.noteri.feature.editor.select.ReorderObjects
import vn.noteri.feature.editor.select.SelectionActions
import vn.noteri.feature.editor.select.SelectionInfo
import vn.noteri.feature.editor.select.SelectionModel
import vn.noteri.feature.editor.undo.UndoStack
import vn.noteri.feature.library.RelUnit
import vn.noteri.feature.library.relativeTime

/** P11 legacy-parity logic: opacity, groups, z-order, text steps, line styles, paper density, relative times. */
class P11ParityTest {
    private fun rect(id: Long, x: Float = 0f) = ShapeObj(id, ShapeKind.RECT, Frame(x, 0f, 50f, 50f), 0)
    private fun doc(vararg o: vn.noteri.feature.editor.objects.PageObject) =
        InkDocument(listOf(PageInk()), initialObjects = listOf(o.toList()))
    private fun sel(d: InkDocument, vararg ids: Long) = SelectionModel().also { it.set(0, emptySet(), ids.toSet()) }
    private fun ids(d: InkDocument) = d.objects(0).map { it.id }

    @Test fun opacityIsUndoableAndClamped() {
        val d = doc(rect(1)); val u = UndoStack(d)
        u.push(SelectionActions.setAlpha(d, sel(d, 1), 0.4f)!!)
        assertEquals(0.4f, d.objects(0)[0].alpha, 0f)
        u.push(SelectionActions.setAlpha(d, sel(d, 1), 0f)!!)
        assertEquals(SelectionActions.MIN_ALPHA, d.objects(0)[0].alpha, 0f)
        u.undo(); u.undo()
        assertEquals(1f, d.objects(0)[0].alpha, 0f)
        assertNull(SelectionActions.setAlpha(d, sel(d, 1), 1f)) // nothing to change
    }

    @Test fun lockedObjectsKeepTheirOpacity() {
        val d = doc(rect(1).copy(locked = true))
        assertNull(SelectionActions.setAlpha(d, sel(d, 1), 0.5f))
    }

    @Test fun reorderToFrontAndBackAndUndo() {
        val d = doc(rect(1), rect(2), rect(3)); val u = UndoStack(d)
        u.push(ReorderObjects.of(d, sel(d, 1), toFront = true)!!)
        assertEquals(listOf(2L, 3L, 1L), ids(d))
        u.push(ReorderObjects.of(d, sel(d, 3, 1), toFront = false)!!)
        assertEquals(listOf(3L, 1L, 2L), ids(d))
        u.undo(); assertEquals(listOf(2L, 3L, 1L), ids(d))
        u.undo(); assertEquals(listOf(1L, 2L, 3L), ids(d))
        assertNull(ReorderObjects.of(d, sel(d, 3), toFront = true)) // already on top
    }

    @Test fun textStepScalesAndClamps() {
        val d = doc(TextBox(1, Frame(0f, 0f, 200f, 24f), "Chữ", 0, fontSize = 20f)); val u = UndoStack(d)
        u.push(SelectionActions.textStep(d, sel(d, 1), SelectionActions.TEXT_STEP)!!)
        assertEquals(20f * SelectionActions.TEXT_STEP, (d.objects(0)[0] as TextBox).fontSize, 0.001f)
        val big = doc(TextBox(1, Frame(0f, 0f, 200f, 24f), "x", 0, fontSize = SelectionActions.MAX_FONT))
        assertNull(SelectionActions.textStep(big, sel(big, 1), SelectionActions.TEXT_STEP))
    }

    @Test fun groupSelectsAllMembersAndUngroups() {
        val d = doc(rect(1), rect(2, 100f), rect(3, 300f)); val u = UndoStack(d)
        assertNull(SelectionActions.group(d, sel(d, 1), "Một", 0)) // needs two
        u.push(SelectionActions.group(d, sel(d, 1, 2), "Bài giảng tuần 3 — Đạo hàm", 0xFF336699.toInt())!!)
        val g = d.objects(0)[0].group
        assertTrue(g != 0L)
        assertEquals(g, d.objects(0)[1].group)
        assertEquals(0L, d.objects(0)[2].group)
        // Picking one member picks the group.
        val picked = Lasso.withGroups(Lasso.Result(emptySet(), setOf(2L)), d.objects(0))
        assertEquals(setOf(1L, 2L), picked.objects)
        // Rename / recolour reaches every member, even those not selected.
        u.push(SelectionActions.groupStyle(d, sel(d, 1), "Tên mới", 0)!!)
        assertEquals("Tên mới", d.objects(0)[1].meta.groupName)
        u.push(SelectionActions.ungroup(d, sel(d, 1, 2))!!)
        assertEquals(0L, d.objects(0)[0].group)
        u.undo()
        assertEquals(g, d.objects(0)[0].group)
        val info = SelectionInfo.of(sel(d, 1), d)!!
        assertTrue(info.grouped); assertEquals("Tên mới", info.groupName)
    }

    @Test fun lineStyleChangesArrowsAndMindEdges() {
        val arrow = ArrowObj(1, floatArrayOf(0f, 0f, 100f, 0f), ArrowStyle.STRAIGHT, HeadStyle.OPEN, 0xFF000000.toInt(), 2.5f)
        val parent = MindNode.create(2, 0f, 0f, "Gốc", 0xFF112233.toInt(), 0L)
        val child = MindNode.create(3, 200f, 0f, "Con", 0xFF445566.toInt(), 2L)
        val d = doc(arrow, parent, child); val u = UndoStack(d)
        u.push(SelectionActions.lineStyle(d, sel(d, 1, 2, 3), ArrowStyle.POLYLINE, HeadStyle.FILLED, 6f, null)!!)
        val a = d.objects(0)[0] as ArrowObj
        assertEquals(ArrowStyle.POLYLINE, a.style); assertEquals(HeadStyle.FILLED, a.head); assertEquals(6f, a.width, 0f)
        assertEquals(EdgeSpec(), (d.objects(0)[1] as MindNode).edge) // root has no edge to style
        assertEquals(EdgeSpec(ArrowStyle.POLYLINE, HeadStyle.FILLED, 6f, 0), (d.objects(0)[2] as MindNode).edge)
        u.undo()
        assertEquals(ArrowStyle.STRAIGHT, (d.objects(0)[0] as ArrowObj).style)
    }

    @Test fun metaSurvivesSaveAndOldFilesStillLoad() {
        val meta = ObjMeta(alpha = 0.5f, group = 9, groupName = "Nhóm", groupArgb = 0xFF00AA00.toInt())
        val bytes = ObjectCodec.encode(listOf(rect(1).copy(meta = meta), ArrowObj(2, floatArrayOf(0f, 0f, 9f, 9f), argb = 1, meta = meta)))
        val back = ObjectCodec.decode(bytes)
        assertEquals(0, back.dropped)
        assertEquals(meta, back.objects[0].meta); assertEquals(meta, back.objects[1].meta)
        // A P07-era file has no "meta" key.
        val old = """{"v":1,"objects":[{"t":"shape","id":5,"kind":"RECT","frame":{"x":0,"y":0,"w":10,"h":10},"argb":0}]}"""
        val o = ObjectCodec.decode(old.toByteArray())
        assertEquals(0, o.dropped); assertEquals(1f, o.objects[0].alpha, 0f); assertEquals(0L, o.objects[0].group)
    }

    @Test fun relativeTimesFollowTheLegacyBuckets() {
        fun r(min: Long) = relativeTime(min * 60_000)
        assertEquals(RelUnit.NOW, relativeTime(5_000).unit)
        assertEquals(RelUnit.NOW, relativeTime(-3_000).unit)
        assertEquals(RelUnit.MINUTES, r(5).unit); assertEquals(5, r(5).n)
        assertEquals(RelUnit.HOURS, r(125).unit); assertEquals(2, r(125).n)
        assertEquals(RelUnit.DAYS, r(60 * 24 * 2 + 30).unit); assertEquals(2, r(60 * 24 * 2 + 30).n)
        assertEquals(RelUnit.DATE, r(60 * 24 * 9).unit)
    }

    @Test fun paperDensityAndDarkBoard() {
        assertTrue(PaperDensity.LOOSE.factor > PaperDensity.NORMAL.factor && PaperDensity.NORMAL.factor > PaperDensity.TIGHT.factor)
        assertEquals(PaperDensity.NORMAL, Paper().density)
        assertEquals(PaperDensity.TIGHT, PaperDensity.entries[2])
        val board = PaperColors.all.indexOf(PaperColors.board)
        assertTrue(board >= 0)
        assertTrue(PaperColors.isDark(board)); assertFalse(PaperColors.isDark(0))
        assertEquals(PaperColors.boardLine, PaperColors.line(board)); assertEquals(PaperColors.lineInk, PaperColors.line(0))
        assertNotNull(PaperColors.grid(board))
    }
}
