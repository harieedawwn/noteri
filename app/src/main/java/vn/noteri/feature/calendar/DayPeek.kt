package vn.noteri.feature.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch
import vn.noteri.R
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.calendar.drag.HitTarget
import vn.noteri.feature.calendar.drag.LocalInPanel
import vn.noteri.feature.today.TextAction
import vn.noteri.feature.today.longVi
import java.time.LocalDate

/**
 * Half sheet with the agenda of the selected day over Tháng (Đủ) and Tuần. It is not modal: the calendar above stays visible
 * and usable, so another day is one tap away. Pull its header down to close it.
 */
@Composable
fun DayPeek(open: Boolean, day: LocalDate, ctx: CalCtx, actions: CalActions, height: Dp, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val reduced = NoteriTheme.reducedMotion
    AnimatedVisibility(
        open, modifier.fillMaxWidth().height(height),
        enter = if (reduced) EnterTransition.None else slideInVertically(Motion.settle()) { it },
        exit = if (reduced) ExitTransition.None else slideOutVertically(Motion.settle()) { it },
    ) {
        val scope = rememberCoroutineScope()
        val pulled = remember { Animatable(0f) }
        val limit = with(androidx.compose.ui.platform.LocalDensity.current) { (height * CLOSE_FRACTION).toPx() }
        val pull = rememberDraggableState { d -> scope.launch { pulled.snapTo((pulled.value + d).coerceAtLeast(0f)) } }
        Column(
            Modifier.fillMaxWidth().height(height).graphicsLayer { translationY = pulled.value }
                .target(HitTarget.Panel).background(c.surface, Shapes.sheet).border(Sizes.hairline, c.line, Shapes.sheet),
        ) {
            Column(
                Modifier.fillMaxWidth().draggable(pull, Orientation.Vertical, onDragStopped = { v ->
                    if (pulled.value > limit || v > FLING_CLOSE) onClose() else pulled.animateTo(0f, Motion.settle())
                }),
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).padding(top = Space.s).width(CalendarDims.peekHandle).height(Sizes.progress).background(c.line, Shapes.capsule))
                Row(Modifier.fillMaxWidth().padding(start = Space.screen, end = Space.s), verticalAlignment = Alignment.CenterVertically) {
                    Text(day.longVi(), style = NoteriTheme.type.headline, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { heading() })
                    TextAction(stringResource(R.string.cal_peek_add), { actions.onOpenDay(day) })
                }
            }
            CompositionLocalProvider(LocalInPanel provides true) { AgendaPages(ctx, day, actions, Modifier.weight(1f)) }
        }
    }
}

private const val CLOSE_FRACTION = 0.25f
private const val FLING_CLOSE = 1200f
