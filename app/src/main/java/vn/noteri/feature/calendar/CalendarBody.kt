package vn.noteri.feature.calendar

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import vn.noteri.core.design.CalendarDims
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.calendar.drag.CalendarDrag
import vn.noteri.feature.calendar.drag.Draft
import vn.noteri.feature.calendar.drag.DragCallbacks
import vn.noteri.feature.calendar.drag.DragItem
import vn.noteri.feature.calendar.drag.DragOverlay
import vn.noteri.feature.calendar.drag.Landing
import vn.noteri.feature.calendar.drag.Refusal
import vn.noteri.feature.library.LiftDragHandler
import vn.noteri.feature.library.liftDrag
import java.time.LocalDate

private const val PEEK_FRACTION = 0.46f

/**
 * The calendar itself and its gestures: swipe = neighbour period, pinch = change view, long-press = pick up, new event or day
 * sheet, tap = select. [peek] shows the agenda half sheet of the selected day.
 */
@Composable
fun CalendarBody(
    ctx: CalCtx, mode: CalMode, anchor: LocalDate, compact: Boolean, actions: CalActions, vm: CalendarViewModel,
    peek: Boolean, onPeek: (Boolean) -> Unit, formOpen: Boolean, onDraft: (Draft) -> Unit,
) {
    val density = LocalDensity.current
    val view = LocalView.current
    val openDay by rememberUpdatedState(actions.onOpenDay)
    val drafted by rememberUpdatedState(onDraft)
    val setPeek by rememberUpdatedState(onPeek)
    val callbacks = remember(vm, view) {
        object : DragCallbacks {
            override fun canWrite() = vm.canWrite.value
            override fun lifted() { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); setPeek(false) }
            override fun ticked() { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
            override fun refused(why: Refusal) { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); vm.message.value = why.text() }
            override fun dropped(item: DragItem, to: Landing) { vm.move(item, to); vm.select(to.day) }
            override fun drafted(d: Draft) = drafted.invoke(d)
            override fun openDay(day: LocalDate) { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); openDay.invoke(day) }
        }
    }
    val drag = remember(density, callbacks) { CalendarDrag(with(density) { CalendarDims.hourHeight.toPx() }) { callbacks } }
    val lift = remember(drag) {
        object : LiftDragHandler {
            override fun lift(at: Offset) = drag.lift(at)
            override fun move(to: Offset) = drag.move(to)
            override fun drop() = drag.drop()
            override fun cancel() = drag.cancel()
        }
    }
    // The drawn draft stays until its form closes.
    LaunchedEffect(formOpen) { if (!formOpen && drag.draft != null && !drag.active) drag.clear() }
    // One vertical position for all days and weeks.
    val hours = rememberScrollState(with(density) { (CalendarDims.hourHeight * FIRST_HOUR - Space.m).roundToPx() }) // the 07:00 label stays whole
    var origin by remember { mutableStateOf(TransformOrigin.Center) }
    // Both tabs stay composed: back may only close the half sheet while this tab is the one on screen.
    var onScreen by remember { mutableStateOf(false) }
    BackHandler(peek && onScreen) { onPeek(false) }
    BoxWithConstraints(
        Modifier.fillMaxSize().clipToBounds().onGloballyPositioned { co ->
            drag.hits.container = co
            onScreen = co.boundsInWindow().width > co.size.width / 2f
        }.liftDrag(lift).pinchView({ !drag.active }) { zoomIn, fx, fy ->
            val next = pinchTarget(mode, zoomIn)
            if (next != mode) {
                origin = TransformOrigin(fx, fy)
                drag.hits.container?.size?.let { s -> drag.hits.dayAt(Offset(fx * s.width, fy * s.height)) }?.let(vm::select)
                onPeek(false)
                vm.setMode(next)
            }
        },
    ) {
        val peekHeight = (maxHeight * PEEK_FRACTION).coerceAtLeast(CalendarDims.peekMin).coerceAtMost(maxHeight)
        CompositionLocalProvider(LocalCalendarDrag provides drag) {
            Views(mode, anchor, compact, ctx, actions, hours, if (peek) peekHeight else Sizes.none, origin)
            DayPeek(peek, anchor, ctx, actions, peekHeight, { onPeek(false) }, Modifier.align(Alignment.BottomCenter))
        }
        DragOverlay(drag, hours.takeIf { mode != CalMode.MONTH }, vm::shift)
    }
}

/** Which view is on screen: changing it zooms around the fingers, changing the month style fades. */
private data class ViewKey(val mode: CalMode, val compact: Boolean)

@Composable
private fun Views(mode: CalMode, anchor: LocalDate, compact: Boolean, ctx: CalCtx, actions: CalActions, hours: ScrollState, covered: Dp, origin: TransformOrigin) {
    val reduced = NoteriTheme.reducedMotion
    AnimatedContent(
        targetState = ViewKey(mode, compact && mode == CalMode.MONTH), modifier = Modifier.fillMaxSize(), label = "view",
        transitionSpec = {
            when {
                reduced -> EnterTransition.None togetherWith ExitTransition.None
                initialState.mode != targetState.mode -> {
                    val zoomIn = targetState.mode.ordinal < initialState.mode.ordinal
                    (fadeIn(Motion.emphasized(Motion.MEDIUM_MS)) + scaleIn(Motion.emphasized(Motion.MEDIUM_MS), if (zoomIn) ZOOM_FROM else ZOOM_BACK, origin)) togetherWith
                        (fadeOut(Motion.exit(Motion.MEDIUM_MS)) + scaleOut(Motion.exit(Motion.MEDIUM_MS), if (zoomIn) ZOOM_BACK else ZOOM_FROM, origin))
                }
                else -> fadeIn(Motion.standard()) togetherWith fadeOut(Motion.standard())
            }
        },
    ) { k ->
        when (k.mode) {
            CalMode.MONTH -> if (k.compact) MonthCompactView(ctx, anchor, actions) else MonthFullView(ctx, anchor, actions, covered)
            CalMode.WEEK -> WeekView(ctx, anchor, actions, hours)
            CalMode.DAY -> DayView(ctx, anchor, actions, hours)
        }
    }
}

private const val ZOOM_FROM = 0.9f
private const val ZOOM_BACK = 1.1f
