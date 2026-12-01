package vn.noteri

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import vn.noteri.core.model.PageInk
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.ArrowObj
import vn.noteri.feature.editor.objects.ArrowStyle
import vn.noteri.feature.editor.objects.EdgeSpec
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.HeadStyle
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.TextBox
import vn.noteri.feature.editor.select.SelectionActions
import vn.noteri.feature.editor.select.SelectionModel
import vn.noteri.feature.editor.undo.UndoStack

/** P11 logic that measures text (needs Android's Paint, so it runs under Robolectric). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class P11TextLogicTest {
    private fun doc(vararg o: PageObject) = InkDocument(listOf(PageInk()), initialObjects = listOf(o.toList()))
    private fun sel(vararg ids: Long) = SelectionModel().also { it.set(0, emptySet(), ids.toSet()) }

    @Test fun textStepScalesAndClamps() {
        val d = doc(TextBox(1, Frame(0f, 0f, 200f, 24f), "Chữ", 0, fontSize = 20f)); val u = UndoStack(d)
        u.push(SelectionActions.textStep(d, sel(1), SelectionActions.TEXT_STEP)!!)
        assertEquals(20f * SelectionActions.TEXT_STEP, (d.objects(0)[0] as TextBox).fontSize, 0.001f)
        val big = doc(TextBox(1, Frame(0f, 0f, 200f, 24f), "x", 0, fontSize = SelectionActions.MAX_FONT))
        assertNull(SelectionActions.textStep(big, sel(1), SelectionActions.TEXT_STEP))
    }


    @Test fun lineStyleChangesArrowsAndMindEdges() {
        val arrow = ArrowObj(1, floatArrayOf(0f, 0f, 100f, 0f), ArrowStyle.STRAIGHT, HeadStyle.OPEN, 0xFF000000.toInt(), 2.5f)
        val parent = MindNode.create(2, 0f, 0f, "Gốc", 0xFF112233.toInt(), 0L)
        val child = MindNode.create(3, 200f, 0f, "Con", 0xFF445566.toInt(), 2L)
        val d = doc(arrow, parent, child); val u = UndoStack(d)
        u.push(SelectionActions.lineStyle(d, sel(1, 2, 3), ArrowStyle.POLYLINE, HeadStyle.FILLED, 6f, null)!!)
        val a = d.objects(0)[0] as ArrowObj
        assertEquals(ArrowStyle.POLYLINE, a.style); assertEquals(HeadStyle.FILLED, a.head); assertEquals(6f, a.width, 0f)
        assertEquals(EdgeSpec(), (d.objects(0)[1] as MindNode).edge) // root has no edge to style
        assertEquals(EdgeSpec(ArrowStyle.POLYLINE, HeadStyle.FILLED, 6f, 0), (d.objects(0)[2] as MindNode).edge)
        u.undo()
        assertEquals(ArrowStyle.STRAIGHT, (d.objects(0)[0] as ArrowObj).style)
    }

}
