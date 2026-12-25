package vn.noteri.feature.calibrate

import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.model.PenOffset
import vn.noteri.core.model.TiltFollower
import vn.noteri.feature.editor.input.TiltAim
import kotlin.math.roundToInt

/** One crosshair target; [hits] = raw tap points relative to the target centre (px), shown as red dots. */
@Composable
fun Target(center: Offset, active: Boolean, measured: Boolean, hits: List<Offset>) {
    val c = NoteriTheme.colors
    val col = when { active -> c.accent; measured -> c.ink.copy(alpha = 0.35f); else -> c.ink.copy(alpha = 0.18f) }
    val half = with(LocalDensity.current) { EditorTokens.calTarget.toPx() / 2 }
    Box(Modifier.offset { IntOffset((center.x - half).roundToInt(), (center.y - half).roundToInt()) }.size(EditorTokens.calTarget)) {
        Canvas(Modifier.size(EditorTokens.calTarget)) {
            val m = size.width / 2; val arm = EditorTokens.calCross.toPx() / 2; val w = Sizes.ring.toPx()
            drawLine(col, Offset(m, m - arm), Offset(m, m + arm), w)
            drawLine(col, Offset(m - arm, m), Offset(m + arm, m), w)
            val r = EditorTokens.calRing.toPx() / 2
            drawRoundRect(col, Offset(m - r, m - r), androidx.compose.ui.geometry.Size(r * 2, r * 2),
                androidx.compose.ui.geometry.CornerRadius(r / 2), style = Stroke(w))
            for (h in hits) drawCircle(c.danger, EditorTokens.calHit.toPx() / 2, Offset(m + h.x, m + h.y))
        }
    }
}

/** Board grid (24dp squares) like the preview. */
@Composable
fun GridBackground(modifier: Modifier) {
    val line = NoteriTheme.colors.ink.copy(alpha = 0.06f)
    Canvas(modifier) {
        val step = Space.xl.toPx()
        var x = step; while (x < size.width) { drawLine(line, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
        var y = step; while (y < size.height) { drawLine(line, Offset(0f, y), Offset(size.width, y), 1f); y += step }
    }
}

/** The five-target board: [session] holds the taps, [targets] are window px, [boardPos] the board's window position. */
@Composable
fun Board(session: CalibrationSession, targets: List<Pair<Float, Float>>, boardPos: Offset, stylus: Boolean, modifier: Modifier, size: Modifier = Modifier.height(EditorTokens.calBoardHeight)) {
    val c = NoteriTheme.colors
    val type = NoteriTheme.type
    Box(
        size.fillMaxWidth().clip(Shapes.card).background(c.surface).then(modifier),
    ) {
        GridBackground(Modifier.matchParentSize())
        Text(stringResource(if (stylus) R.string.cal_hint_stylus else R.string.cal_hint_finger), style = type.label,
            color = c.ink2, modifier = Modifier.padding(Space.l))
        targets.forEachIndexed { i, (tx, ty) ->
            Target(Offset(tx - boardPos.x, ty - boardPos.y), active = i == session.active, measured = i < session.active,
                hits = session.hitsFor(i).map { Offset(it.first - tx, it.second - ty) })
        }
        Text(stringResource(R.string.cal_progress, session.measured, targets.size), style = type.label.copy(fontFeatureSettings = "tnum"),
            color = c.ink2, modifier = Modifier.align(Alignment.BottomEnd).padding(Space.m))
    }
}

/** Arrow pad: 0.5px per tap, repeats while held. dx/dy in px. */
@Composable
fun FineTunePad(labels: List<String>, onNudge: (Float, Float) -> Unit) {
    val c = NoteriTheme.colors
    Box(Modifier.size(EditorTokens.padSize).background(c.surface2, CircleShape)) {
        val dirs = listOf(Triple(Alignment.TopCenter, 0f to -STEP, -90f), Triple(Alignment.BottomCenter, 0f to STEP, 90f),
            Triple(Alignment.CenterStart, -STEP to 0f, 180f), Triple(Alignment.CenterEnd, STEP to 0f, 0f))
        dirs.forEachIndexed { i, (align, d, rot) ->
            RepeatButton(labels[i], { onNudge(d.first, d.second) }, Modifier.align(align)) {
                Icon(NoteriIcons.Chevron, null, tint = c.ink, modifier = Modifier.size(Sizes.iconSmall).rotate(rot))
            }
        }
        Box(Modifier.align(Alignment.Center).size(EditorTokens.padCenter).background(c.accent, CircleShape))
    }
}

@Composable
private fun RepeatButton(label: String, onStep: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    Box(
        modifier.size(Sizes.touchMin).semantics { contentDescription = label; role = Role.Button }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    onStep()
                    val job = scope.launch { delay(REPEAT_START_MS); while (true) { onStep(); delay(REPEAT_MS) } }
                    waitForUpOrCancellation()
                    job.cancel()
                }
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * Test pad: the touch path as the screen reported it (grey, dotted) and the same stroke after the offset (blue), so the
 * effect is visible. [origin] = this pad's window position (px); [onDrawn] fires when the user starts writing.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TryPad(label: String, offset: PenOffset, origin: () -> Offset, modifier: Modifier = Modifier, onDrawn: () -> Unit = {},
    onTool: (stylus: Boolean) -> Unit = {}, size: Modifier = Modifier.height(EditorTokens.tryPadHeight)) {
    val c = NoteriTheme.colors
    val trail = remember { Trail() }
    // Tilt shift of every trail point, same strokes and order, as the editor would apply it.
    val shifts = remember { Trail() }
    val follower = remember { TiltFollower() }
    val now by rememberUpdatedState(offset.activeTilt)
    var rev by remember { mutableIntStateOf(0) }
    val shape = RoundedCornerShape(Space.l)
    Box(
        modifier.then(size).fillMaxWidth().clip(shape).background(c.surface)
            .pointerInteropFilter { ev ->
                if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                    trail.startStroke(); shifts.startStroke(); onDrawn(); onTool(isStylus(ev))
                    now?.let { follower.begin(it, TiltAim.leanX(ev, 0), TiltAim.leanY(ev, 0), ev.eventTime) }
                }
                if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_MOVE) {
                    val k = now
                    if (k != null) follower.step(k, TiltAim.leanX(ev, 0), TiltAim.leanY(ev, 0), ev.eventTime)
                    val shift = if (k != null) Offset(follower.dx, follower.dy) else Offset.Zero
                    for (h in 0 until ev.historySize) { trail.add(Offset(ev.getHistoricalX(h), ev.getHistoricalY(h))); shifts.add(shift) }
                    trail.add(Offset(ev.x, ev.y)); shifts.add(shift)
                    rev++
                }
                true
            },
    ) {
        GridBackground(Modifier.matchParentSize())
        if (trail.isEmpty) Text(label, style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(Space.l))
        Canvas(Modifier.matchParentSize()) {
            @Suppress("UNUSED_EXPRESSION") rev
            if (trail.pointCount < 2) return@Canvas
            val o = origin()
            val w = Sizes.ring.toPx() * 1.3f
            val strokes = trail.strokes
            val rawPath = pathOf(strokes)
            val moved = shifts.strokes; val tilted = offset.activeTilt != null
            val fixed = pathOf(strokes.mapIndexed { s, pts -> pts.mapIndexed { i, p -> map(offset, o, p.x, p.y) + if (tilted) moved[s][i] else Offset.Zero } })
            drawPath(rawPath, c.ink2.copy(alpha = 0.7f), style = Stroke(w, cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, w * 2.4f))))
            drawPath(fixed, c.accent, style = Stroke(w * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Two-item legend under the pad. */
@Composable
fun TryLegend(rawLabel: String, fixedLabel: String) {
    val c = NoteriTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(Space.l), verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(Space.l, Sizes.ringBold)) {
                drawLine(c.ink2, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), size.height, StrokeCap.Round,
                    PathEffect.dashPathEffect(floatArrayOf(0.1f, size.height * 2.4f)))
            }
            Text(rawLabel, style = NoteriTheme.type.caption, color = c.ink2)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(Space.l, Sizes.ringBold).background(c.accent, Shapes.capsule))
            Text(fixedLabel, style = NoteriTheme.type.caption, color = c.ink2)
        }
    }
}

private fun map(o: PenOffset, origin: Offset, x: Float, y: Float): Offset {
    val wx = x + origin.x; val wy = y + origin.y
    return Offset(o.mapX(wx, wy) - origin.x, o.mapY(wx, wy) - origin.y)
}

private const val STEP = 0.5f
private const val REPEAT_START_MS = 400L
private const val REPEAT_MS = 70L

/** True when the pointer reports a stylus (a passive rubber-tip pen reports as a finger). */
internal fun isStylus(ev: MotionEvent, i: Int = 0): Boolean = ev.getToolType(i).let { it == MotionEvent.TOOL_TYPE_STYLUS || it == MotionEvent.TOOL_TYPE_ERASER }
