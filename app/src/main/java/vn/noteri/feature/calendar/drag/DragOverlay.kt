package vn.noteri.feature.calendar.drag

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.flow.collectLatest
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space

private const val TURN_AFTER_NS = 600_000_000L
private const val LAND_ALPHA = 0.14f

/** Draws the held card and its landing box, scrolls the hours and turns pages while something is held near an edge. */
@Composable
fun DragOverlay(drag: CalendarDrag, hours: ScrollState?, onTurn: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val reduced = NoteriTheme.reducedMotion
    val density = LocalDensity.current
    LaunchedEffect(drag.refusals) {
        if (drag.refusals == 0) return@LaunchedEffect
        if (!reduced) drag.shake.animateTo(0f, keyframes {
            durationMillis = Motion.LONG_MS
            1f at Motion.LONG_MS / 5; -1f at Motion.LONG_MS * 2 / 5; 0.5f at Motion.LONG_MS * 3 / 5; -0.25f at Motion.LONG_MS * 4 / 5
        })
        drag.shaken()
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        EdgeActions(drag, hours, w, h, onTurn)
        val card = with(density) { CalendarDims.dragCard.toPx() }
        val lift = with(density) { CalendarDims.dragLift.toPx() }
        val gap = with(density) { Space.xs.toPx() }
        Canvas(Modifier.fillMaxSize()) {
            val r = drag.landRect ?: return@Canvas
            val radius = CornerRadius(CalendarDims.chipRadius.toPx())
            val size = Size(r.width, r.height)
            drawRoundRect(c.accent.copy(alpha = LAND_ALPHA), r.topLeft, size, radius)
            drawRoundRect(c.accent, r.topLeft, size, radius, Stroke(CalendarDims.landingStroke.toPx()))
        }
        drag.draft?.let { d ->
            Text(
                landingLabel(Landing(d.day, d.start), d.end), style = NoteriTheme.type.caption, color = c.onAccent, maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    val r = drag.landRect
                    if (r == null) alpha = 0f else {
                        translationX = r.left.coerceAtMost(w - size.width).coerceAtLeast(0f)
                        translationY = (r.top - size.height - Space.xs.toPx()).coerceAtLeast(0f)
                    }
                }.background(c.accent, Shapes.field).padding(horizontal = Space.s, vertical = Space.xs),
            )
        }
        val item = drag.held ?: return@BoxWithConstraints
        val land = remember(item) { Animatable(0f) }
        LaunchedEffect(drag.settling) {
            if (!drag.settling) return@LaunchedEffect
            if (!reduced) land.animateTo(1f, Motion.settle())
            drag.clear()
        }
        val label = drag.landing?.let { l -> landingLabel(l, l.start?.takeIf { item is DragItem.OfEvent }?.plus(item.duration)) }
        Column(
            Modifier.width(CalendarDims.dragCard).graphicsLayer {
                val fx = (drag.x - card / 2).coerceIn(0f, (w - card).coerceAtLeast(0f))
                val r = drag.landRect
                // Above the finger and above the landing box, so both stay visible.
                val fy = (minOf(drag.y - lift, r?.top ?: drag.y) - size.height - gap).coerceAtLeast(0f)
                val t = land.value
                translationX = if (r == null) fx else lerp(fx, r.left, t)
                translationY = if (r == null) fy else lerp(fy, r.top, t)
                alpha = 1f - t
            }.background(c.surface, Shapes.field).border(CalendarDims.landingStroke, c.accent, Shapes.field).padding(horizontal = Space.m, vertical = Space.s),
        ) {
            Text(item.title.ifBlank { "—" }, style = NoteriTheme.type.label, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (label != null) Text(label, style = NoteriTheme.type.caption, color = c.accent, maxLines = 1, softWrap = false)
        }
    }
}

/** Which edges the finger is holding at: [x] turns pages, [y] scrolls. */
private data class Edge(val x: Int, val y: Int)

@Composable
private fun EdgeActions(drag: CalendarDrag, hours: ScrollState?, w: Float, h: Float, onTurn: (Int) -> Unit) {
    val density = LocalDensity.current
    val turn by rememberUpdatedState(onTurn)
    LaunchedEffect(drag, hours, w, h, density) {
        val side = with(density) { CalendarDims.sideZone.toPx() }
        val zone = with(density) { CalendarDims.scrollZone.toPx() }
        val step = with(density) { CalendarDims.scrollStep.toPx() }
        snapshotFlow {
            if (!drag.active || !drag.travelled) Edge(0, 0) else Edge(
                // A new event belongs to its day, so only items turn pages.
                if (drag.held == null) 0 else if (drag.x < side) -1 else if (drag.x > w - side) 1 else 0,
                if (hours == null) 0 else if (drag.y < zone + drag.hoursTop) -1 else if (drag.y > h - zone) 1 else 0,
            )
        }.collectLatest { e ->
            if (e.x == 0 && e.y == 0) return@collectLatest
            var since = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                if (e.y != 0) hours?.scrollBy(step * e.y)
                if (e.x != 0 && now - since >= TURN_AFTER_NS) { turn(e.x); since = now }
                drag.retarget(force = true)
            }
        }
    }
}
