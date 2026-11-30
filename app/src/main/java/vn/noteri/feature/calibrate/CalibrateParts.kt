package vn.noteri.feature.calibrate

import android.view.MotionEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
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
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.model.PenOffset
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

/** "Viết thử ở đây": draws with the offset applied live. [origin] = this strip's window position (px). */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TryStrip(label: String, offset: PenOffset, origin: () -> Offset) {
    val c = NoteriTheme.colors
    val pts = remember { mutableStateListOf<Offset>() }
    val shape = RoundedCornerShape(Space.l)
    Box(
        Modifier.fillMaxWidth().height(EditorTokens.tryHeight).border(Sizes.hairline, c.ink.copy(alpha = 0.22f), shape)
            .pointerInteropFilter { ev ->
                if (ev.actionMasked == MotionEvent.ACTION_DOWN) pts.clear()
                if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_MOVE) {
                    val o = origin()
                    for (h in 0 until ev.historySize) pts += map(offset, o, ev.getHistoricalX(h), ev.getHistoricalY(h))
                    pts += map(offset, o, ev.x, ev.y)
                }
                true
            },
        contentAlignment = Alignment.Center,
    ) {
        if (pts.isEmpty()) Text(label, style = NoteriTheme.type.body, color = c.ink2)
        Canvas(Modifier.matchParentSize()) {
            if (pts.size < 2) return@Canvas
            val p = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y) }
            drawPath(p, InkColors.all[1], style = Stroke(Sizes.ring.toPx() * 1.3f, cap = StrokeCap.Round))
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
