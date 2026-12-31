package vn.noteri.nav.home

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import vn.noteri.core.design.horizontalSafeArea
import kotlinx.coroutines.flow.drop
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import vn.noteri.R
import vn.noteri.core.design.Desk
import vn.noteri.core.design.LocalDeskShift
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.AddButton

private const val TAB_COUNT = 2
private const val TAB_CALENDAR = 1
private const val WARM_CALENDAR_MS = 2_000L
/** Shared-axis tab change: how much a page fades and lags behind the pager at one full page away. */
private const val SHARED_AXIS_FADE = 0.6f
private const val SHARED_AXIS_PARALLAX = 0.15f

/** Home = pager (Thư viện, Hôm nay) + floating tab bar bottom-left + floating "+" bottom-right. */
@Composable
fun HomeScreen(
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onAdd: () -> Unit = {},
    library: @Composable () -> Unit = { LibraryPlaceholder(onSettings, onSearch) },
    today: @Composable () -> Unit = {
        val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as? vn.noteri.App
        if (app != null) vn.noteri.feature.calendar.CalendarHost(app.container, onSettings) else TodayPlaceholder(onSettings)
    },
    pagerState: PagerState = rememberPagerState { TAB_COUNT },
) {
    val scope = rememberCoroutineScope()
    // `noteri://today` (widgets) opens the Lịch tab; the link handler leaves "today" in pendingAction.
    val pending = (androidx.compose.ui.platform.LocalContext.current.applicationContext as? vn.noteri.App)?.container?.pendingAction
    val action by (pending?.collectAsState() ?: androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) })
    androidx.compose.runtime.LaunchedEffect(action) {
        if (action == "today") { pending?.value = null; pagerState.scrollToPage(TAB_CALENDAR) }
    }
    // ui_page once the pager settles on another tab (swipe or tab tap), never mid-swipe.
    androidx.compose.runtime.LaunchedEffect(pagerState) {
        androidx.compose.runtime.snapshotFlow { pagerState.settledPage }.drop(1).collect { vn.noteri.core.sound.UiSound.Page.play() }
    }
    // Lịch is composed once, quietly, after the intro; otherwise the first swipe builds it mid-gesture and every return rebuilds it.
    var keepBoth by remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(WARM_CALENDAR_MS); keepBoth = true }
    val reduced = NoteriTheme.reducedMotion
    val tabs = listOf(
        TabSpec(stringResource(R.string.tab_library), NoteriIcons.Library),
        TabSpec(stringResource(R.string.tab_today), NoteriIcons.Calendar),
    )
    val nav = WindowInsets.navigationBars.asPaddingValues()
    val capsule = vn.noteri.feature.update.rememberUpdateCapsule()
    androidx.compose.runtime.CompositionLocalProvider(vn.noteri.core.design.components.LocalGearDot provides (capsule != vn.noteri.feature.update.UpdateCapsule.None)) {
    Desk(Modifier.fillMaxSize()) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), key = { it }, beyondViewportPageCount = if (keepBoth) 1 else 0) { page ->
            // Shared X axis: the pager slides; each page also fades and parallaxes a little with its distance.
            // The clip is the page's own slot: the parallax pulls a page back over its neighbour, which has no ground of its own.
            Box(Modifier.fillMaxSize().clipToBounds().graphicsLayer {
                if (!reduced) {
                    val d = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                    val f = kotlin.math.abs(d).coerceIn(0f, 1f)
                    alpha = 1f - f * SHARED_AXIS_FADE
                    translationX = d * size.width * SHARED_AXIS_PARALLAX
                }
            }) {
                // The desk stays still while the pages slide over it; bars that show a piece of it need to know how far they went.
                val shift = remember(pagerState, page, reduced) {
                    {
                        val d = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                        -d * pagerState.layoutInfo.pageSize * (if (reduced) 1f else 1f - SHARED_AXIS_PARALLAX)
                    }
                }
                androidx.compose.runtime.CompositionLocalProvider(LocalDeskShift provides shift) { if (page == 0) library() else today() }
            }
        }
        val chromePad = Modifier.align(Alignment.BottomStart).horizontalSafeArea()
            .padding(start = Space.screen, bottom = nav.calculateBottomPadding() + Sizes.tabBarGap)
        FloatingTabBar(
            tabs = tabs,
            position = { pagerPosition(pagerState.currentPage, pagerState.currentPageOffsetFraction, TAB_COUNT) },
            onTab = { i ->
                scope.launch {
                    if (reduced) pagerState.scrollToPage(i) else pagerState.animateScrollToPage(i, animationSpec = Motion.emphasized())
                }
            },
            modifier = chromePad,
        )
        AddButton(
            onAdd,
            Modifier.align(Alignment.BottomEnd).horizontalSafeArea().padding(end = Space.screen, bottom = nav.calculateBottomPadding() + Sizes.tabBarGap),
        )
        if (pagerState.currentPage == 0) {
            vn.noteri.feature.update.UpdateCapsuleView(capsule,
                // Under the top bar, so it never covers the collapsed title (QA §II.16).
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = Sizes.topBar + Space.xs))
        }
    }
    }
}
