package vn.noteri.feature.calendar

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.delay
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import java.time.LocalDate
import kotlin.math.abs

/** One pager of days, weeks or months. [base] is the page the running swipe started from (see [swipeDistance]). */
@Stable
class PeriodPager(val mode: CalMode, val monday: Boolean, page: Int) {
    val state = PagerState(currentPage = page) { pageCount(mode, monday) }
    internal var base = page
    /** True while the pager follows a tap or button instead of a finger; those pages must not become the selection. */
    internal val following get() = follower != null
    /** The scroll that is following; a newer one replaces it, and only the newest may end the state. */
    internal var follower by mutableStateOf<Any?>(null)

    /**
     * One swipe moves one page, counted from the page the previous swipe was already heading to. The default counts from
     * the first visible page, so a second swipe made while the first still settles would be lost.
     */
    internal val swipeDistance = object : PagerSnapDistance {
        override fun calculateTargetPage(startPage: Int, suggestedTargetPage: Int, velocity: Float, pageSize: Int, pageSpacing: Int): Int =
            if (velocity > 0) base + 1 else if (velocity < 0) base - 1 else startPage
    }
}

/** Keeps a pager and [anchor] in step: a swipe reports its new day through [onAnchor], a new anchor scrolls the pager. */
@Composable
fun rememberPeriodPager(mode: CalMode, anchor: LocalDate, monday: Boolean, onAnchor: (LocalDate) -> Unit): PeriodPager {
    val pager = remember(mode, monday) { PeriodPager(mode, monday, pageOf(mode, anchor, monday)) }
    val selected by rememberUpdatedState(anchor)
    val report by rememberUpdatedState(onAnchor)
    val reduced = NoteriTheme.reducedMotion
    val target = pageOf(mode, anchor, monday)
    LaunchedEffect(pager, target) {
        val s = pager.state
        if (s.currentPage == target) return@LaunchedEffect
        val me = Any()
        pager.follower = me
        try {
            // Far away: jump next to the target first, so "Hôm nay" is one short slide and never a race through months.
            if (abs(target - s.currentPage) > 1) s.scrollToPage(if (target > s.currentPage) target - 1 else target + 1)
            if (reduced) s.scrollToPage(target) else s.animateScrollToPage(target, animationSpec = Motion.emphasized(Motion.MEDIUM_MS))
        } finally { if (pager.follower === me) pager.follower = null }
    }
    LaunchedEffect(pager) {
        snapshotFlow { if (pager.following) null else pager.state.currentPage }.collect { p ->
            if (p != null && p != pageOf(mode, selected, monday)) report(dayOnPage(mode, p, selected, monday))
        }
    }
    return pager
}

/** The pages of [pager]; [content] gets the first day of each period. Neighbours are composed once the view has settled in. */
@Composable
fun PeriodPages(pager: PeriodPager, modifier: Modifier = Modifier, content: @Composable (LocalDate) -> Unit) {
    var warm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(Motion.MEDIUM_MS.toLong()); warm = true }
    key(pager) {
        HorizontalPager(
            state = pager.state, modifier = modifier.pointerInput(pager) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    pager.base = if (pager.state.isScrollInProgress) pager.state.targetPage else pager.state.currentPage
                }
            },
            beyondViewportPageCount = if (warm) 1 else 0, verticalAlignment = Alignment.Top,
            flingBehavior = PagerDefaults.flingBehavior(pager.state, pager.swipeDistance),
        ) { page -> content(periodStart(pager.mode, page, pager.monday)) }
    }
}

/**
 * Makes everything inside swipe [pager], also the parts beside its pages (weekday row, banner, agenda header), so the tab
 * pager above only ever gets swipes that start on the header or the tab bar.
 */
@Composable
fun Modifier.swipesPeriod(pager: PeriodPager): Modifier = this
    .pointerInput(pager) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            pager.base = if (pager.state.isScrollInProgress) pager.state.targetPage else pager.state.currentPage
        }
    }
    .scrollable(pager.state, Orientation.Horizontal, reverseDirection = true, flingBehavior = PagerDefaults.flingBehavior(pager.state, pager.swipeDistance))
    .nestedScroll(KeepHorizontal)

/** What an inner pager leaves over stays there instead of nudging the pager around it. */
private object KeepHorizontal : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = Offset(available.x, 0f)
    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = Velocity(available.x, 0f)
}
