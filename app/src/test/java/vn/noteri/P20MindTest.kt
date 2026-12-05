package vn.noteri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.EdgeSpec
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.MindMapOps
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.ObjectCodec
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.select.ObjectEditing
import vn.noteri.feature.editor.select.SelectionModel
import vn.noteri.feature.editor.undo.Command
import vn.noteri.feature.editor.undo.UndoStack

/** P20: mind map add child / link, sticky notes. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class P20MindTest {
    private fun node(id: Long, parent: Long, x: Float = 0f, y: Float = 0f) =
        MindNode(id, Frame(x, y, 80f, 36f), "n$id", 0xFFB7DDFF.toInt(), parent)

    @Test fun linkRules() {
        val nodes = listOf(node(1, 0), node(2, 1), node(3, 2), node(4, 0))
        assertTrue(MindMapOps.canLink(nodes, 4, 3))
        assertFalse("onto itself", MindMapOps.canLink(nodes, 2, 2))
        assertFalse("onto its own child", MindMapOps.canLink(nodes, 1, 3))
        assertFalse("onto a grandchild", MindMapOps.canLink(nodes, 1, 2))
        assertFalse("unknown node", MindMapOps.canLink(nodes, 1, 99))
        assertEquals(3L, MindMapOps.link(nodes, 4, 3)?.parentId)
        assertNull("already its parent", MindMapOps.link(nodes, 2, 1))
        assertEquals("a branch moves with its parent id only", 4L, MindMapOps.link(nodes, 3, 4)?.parentId)
    }

    @Test fun handlesSitOutsideTheNode() {
        val n = node(1, 0, x = 100f, y = 50f)
        val p = FloatArray(2)
        MindMapOps.plusAt(n, 20f, p)
        assertEquals(140f, p[0], 0.01f); assertEquals(106f, p[1], 0.01f)
        MindMapOps.linkAt(n, p)
        assertEquals(180f, p[0], 0.01f); assertEquals(68f, p[1], 0.01f)
    }

    private fun editing(doc: InkDocument, edge: EdgeSpec = EdgeSpec()): Pair<ObjectEditing, UndoStack> {
        val stack = UndoStack(doc)
        val ed = ObjectEditing({ doc }, { c: Command -> stack.push(c) }, SelectionModel(), mindEdge = { edge })
        return ed to stack
    }

    @Test fun addChildAndUndo() {
        val doc = InkDocument(listOf(vn.noteri.core.model.PageInk()), initialObjects = listOf(emptyList()))
        val (ed, stack) = editing(doc, EdgeSpec(head = vn.noteri.feature.editor.objects.HeadStyle.OPEN, width = 3.5f))
        // New root: tap on empty paper.
        ed.confirmText(ed.mindEditFor(0, 0L, 200f, 200f, 0xFFB7DDFF.toInt()), "Gốc", 0xFFB7DDFF.toInt(), 15f, false)
        val root = doc.objects(0).filterIsInstance<MindNode>().single()
        assertTrue(root.isRoot)
        // "+": a child of the root, laid out right of it with the chosen line look.
        ed.confirmText(ed.mindEditFor(0, root.id, 0f, 0f, 0xFF000000.toInt()), "Nhánh", root.argb, 15f, false)
        ed.confirmText(ed.mindEditFor(0, root.id, 0f, 0f, 0xFF000000.toInt()), "Nhánh 2", root.argb, 15f, false)
        val nodes = doc.objects(0).filterIsInstance<MindNode>()
        assertEquals(3, nodes.size)
        val kids = nodes.filter { it.parentId == root.id }
        assertEquals(2, kids.size)
        assertTrue(kids.all { it.frame.x > root.frame.x + root.frame.w })
        assertTrue("the second child sits below the first", kids[0].frame.cy != kids[1].frame.cy)
        assertEquals(3.5f, kids[0].edge.width, 0.001f)
        stack.undo(); stack.undo()
        assertEquals(1, doc.objects(0).size)
    }

    @Test fun stickyNote() {
        val doc = InkDocument(listOf(vn.noteri.core.model.PageInk()), initialObjects = listOf(emptyList()))
        val (ed, stack) = editing(doc)
        val paper = 0xFFFFF3A8.toInt()
        ed.confirmText(ed.stickyEditFor(0, 300f, 300f, paper, 16f), "Mua sữa\nvà bánh mì", paper, 16f, false)
        val s = doc.objects(0).single() as TextBox
        assertTrue(s.isSticky)
        assertEquals(paper, s.paper)
        assertTrue("never shorter than wide", s.frame.h >= s.frame.w)
        assertEquals(TextBox.STICKY_SIDE, s.frame.w, 0.01f)
        // P29: Back on a brand-new empty sticky puts nothing down.
        ed.confirmText(ed.stickyEditFor(0, 100f, 100f, paper, 16f), "", paper, 16f, false)
        assertEquals(1, doc.objects(0).size)
        // Editing keeps the paper; recolouring changes the paper, not the (dark) text.
        ed.confirmText(ed.textEditFor(0, s.id, 0f, 0f, 0, 12f, false), "Đổi chữ", 0xFFB5F0D2.toInt(), 16f, false)
        val e = doc.objects(0).first { it.id == s.id } as TextBox
        assertEquals("Đổi chữ", e.text); assertEquals(0xFFB5F0D2.toInt(), e.paper)
        assertEquals(0xFFB5F0D2.toInt(), e.colorArgb)
        // Clearing an old sticky's text keeps the (blank) paper.
        ed.confirmText(ed.textEditFor(0, s.id, 0f, 0f, 0, 12f, false), "", 0xFFB5F0D2.toInt(), 16f, false)
        assertEquals("", (doc.objects(0).single() as TextBox).text)
        // Survives save + load.
        val back = ObjectCodec.decode(ObjectCodec.encode(doc.objects(0))).objects.filterIsInstance<TextBox>()
        assertTrue(back.all { it.isSticky || it.text.isNotEmpty() })
        assertEquals(1, back.count { it.isSticky })
        stack.undo(); stack.undo(); stack.undo()
        assertEquals(0, doc.objects(0).size)
        assertNotNull(Paper())
    }

    /** A long sticky grows wider (paper-shaped) before it grows taller, stays on the page and never shrinks a user's width. */
    @Test fun longStickyStaysPaperShaped() {
        val paper = 0xFFFFF3A8.toInt()
        val long = "Ôn tập chương Đạo hàm và Tích phân, làm hết bài tập trang 112–118, hỏi cô Nguyễn Thị Hường về đề cương thi " +
            "học kỳ, mượn vở ghi của Phương, nhớ mang máy tính Casio và thước đo độ. ".repeat(3)
        val s = TextBox.sticky(1, 560f, 300f, 595f, long, paper, 16f)
        assertTrue("grew wider: ${s.frame.w}", s.frame.w > TextBox.STICKY_SIDE)
        assertTrue(s.frame.w <= TextBox.STICKY_MAX_W + 0.01f)
        assertTrue("inside the page", s.frame.x >= 0f && s.frame.x + s.frame.w <= 595f)
        assertTrue("not a strip: ${s.frame.w}x${s.frame.h}", s.frame.h <= s.frame.w * 3f)
        val short = TextBox.sticky(2, 300f, 300f, 595f, "Mua sữa", paper, 16f)
        assertEquals(TextBox.STICKY_SIDE, short.frame.w, 0.01f)
        val wide = short.copy(frame = Frame(short.frame.x, short.frame.y, 260f, 260f)).fitted(595f)
        assertEquals(260f, wide.frame.w, 0.01f)
    }
}
