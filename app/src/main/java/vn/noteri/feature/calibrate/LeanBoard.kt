package vn.noteri.feature.calibrate

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import vn.noteri.R
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space
import vn.noteri.core.model.LeanSample
import vn.noteri.core.model.OffsetSample
import vn.noteri.feature.editor.input.TiltAim

/** The tilt step: one target, a pen seen from above leaning as asked, and a dot showing how the pen leans now. */
@Composable
fun LeanBoard(session: LeanSession, onDone: () -> Unit, live: Offset? = null, size: Modifier = Modifier.height(EditorTokens.calBoardHeight)) {
    val c = NoteriTheme.colors
    val type = NoteriTheme.type
    var box by remember { mutableStateOf(IntSize.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    /** Lean of the pen's body right now; null until the pen is near. */
    var lean by remember { mutableStateOf(live) }
    var count by remember(session) { mutableStateOf(session.count) }
    val target = CalibrationSession.LAYOUT[2].let { (fx, fy) -> Offset(fx * box.width, fy * box.height) }
    Box(
        size.fillMaxWidth().clip(Shapes.card).background(c.surface)
            .onGloballyPositioned { box = it.size; origin = it.positionInWindow() },
    ) {
        GridBackground(Modifier.matchParentSize())
        val pose = LeanPose.entries.getOrNull(count) ?: return@Box
        Text(stringResource(pose.label), style = type.body, color = c.ink, modifier = Modifier.padding(Space.l).widthIn(max = EditorTokens.padSize))
        LeanGauge(pose, lean, Modifier.align(Alignment.TopEnd).padding(Space.m).size(EditorTokens.leanGauge))
        if (box != IntSize.Zero) Target(target, active = true, measured = false, hits = emptyList())
        Text(stringResource(R.string.cal_progress, count, LeanPose.entries.size), style = type.label.copy(fontFeatureSettings = "tnum"),
            color = c.ink2, modifier = Modifier.align(Alignment.BottomEnd).padding(Space.m))
        AndroidView(factory = { PenPad(it) }, modifier = Modifier.matchParentSize(), update = { v ->
            v.onPen = { ev, down ->
                val hx = TiltAim.leanX(ev, 0); val hy = TiltAim.leanY(ev, 0)
                lean = Offset(-hx, -hy)
                if (down && isStylus(ev) && session.tap(LeanSample(OffsetSample(ev.x + origin.x, ev.y + origin.y, target.x + origin.x, target.y + origin.y), hx, hy))) {
                    count = session.count
                    if (session.done) onDone()
                }
            }
        })
    }
}

/** The wanted lean as a shaded zone with a ghost pen in it, and the live dot. Centre = upright, edge = lying flat. */
@Composable
private fun LeanGauge(pose: LeanPose, lean: Offset?, modifier: Modifier) {
    val c = NoteriTheme.colors
    val inside = lean != null && pose.accepts(lean.x, lean.y)
    val zone = (if (inside) c.accent else c.ink2).copy(alpha = if (inside) 0.35f else 0.16f)
    Canvas(modifier.background(c.surface2, androidx.compose.foundation.shape.CircleShape)) {
        val unit = size.minDimension / 2 / vn.noteri.core.model.Lean.MAX
        if (pose == LeanPose.UPRIGHT) drawCircle(zone, LeanPose.UPRIGHT_MAX * unit)
        else {
            val mid = (LeanPose.LEAN_MIN + LeanPose.LEAN_MAX) / 2 * unit; val thick = (LeanPose.LEAN_MAX - LeanPose.LEAN_MIN) * unit
            val at = Math.toDegrees(kotlin.math.atan2(pose.by, pose.bx).toDouble()).toFloat()
            drawArc(zone, at - LeanPose.SPREAD_DEG, LeanPose.SPREAD_DEG * 2, useCenter = false, topLeft = center - Offset(mid, mid), size = Size(mid * 2, mid * 2), style = Stroke(thick))
        }
        val body = EditorTokens.leanDot.toPx()
        val end = center + Offset(pose.bx, pose.by) * GHOST * unit
        val pen = c.ink.copy(alpha = PEN)
        if (pose != LeanPose.UPRIGHT) {
            // Tip on the centre, a cone, then the barrel along the asked lean.
            val dir = Offset(pose.bx, pose.by); val side = Offset(-dir.y, dir.x) * (body * 0.45f); val neck = center + dir * body
            drawPath(Path().apply {
                moveTo(center.x, center.y); lineTo(neck.x + side.x, neck.y + side.y); lineTo(end.x + side.x, end.y + side.y)
                lineTo(end.x - side.x, end.y - side.y); lineTo(neck.x - side.x, neck.y - side.y); close()
            }, pen)
        } else { drawCircle(pen, body * 0.7f, style = Stroke(body * 0.2f)); drawCircle(pen, body * 0.2f) }
        if (lean != null) {
            val dot = center + lean * unit; val col = if (inside) c.accent else c.ink2
            drawLine(col, center, dot, body * 0.15f, StrokeCap.Round); drawCircle(col, body / 2, dot)
        }
    }
}

/** Reports the pen while it touches or hovers; Compose has no hover events with tilt. */
@SuppressLint("ViewConstructor")
private class PenPad(context: Context) : View(context) {
    var onPen: (MotionEvent, down: Boolean) -> Unit = { _, _ -> }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_MOVE) onPen(ev, ev.actionMasked == MotionEvent.ACTION_DOWN)
        return true
    }

    override fun onHoverEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked != MotionEvent.ACTION_HOVER_EXIT) onPen(ev, false)
        return true
    }
}

private const val PEN = 0.7f
private const val GHOST = 1.1f
