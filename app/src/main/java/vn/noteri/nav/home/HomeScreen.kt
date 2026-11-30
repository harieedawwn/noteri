package vn.noteri.nav.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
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
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.material

private const val TAB_COUNT = 2

/** Home = pager (Thư viện, Hôm nay) + floating tab bar bottom-left + floating "+" bottom-right. */
@Composable
fun HomeScreen(
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onAdd: () -> Unit = {},
    pagerState: PagerState = rememberPagerState { TAB_COUNT },
) {
    val scope = rememberCoroutineScope()
    val reduced = NoteriTheme.reducedMotion
    val tabs = listOf(
        TabSpec(stringResource(R.string.tab_library), NoteriIcons.Library),
        TabSpec(stringResource(R.string.tab_today), NoteriIcons.Calendar),
    )
    val nav = WindowInsets.navigationBars.asPaddingValues()
    Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg)) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), key = { it }) { page ->
            if (page == 0) LibraryPlaceholder(onSettings, onSearch) else TodayPlaceholder(onSettings)
        }
        val chromePad = Modifier.align(Alignment.BottomStart)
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
        val add = stringResource(R.string.add_new)
        Box(
            Modifier.align(Alignment.BottomEnd)
                .padding(end = Space.screen, bottom = nav.calculateBottomPadding() + Sizes.tabBarGap)
                .size(Sizes.addButton).material(Shapes.capsule).clickable(onClick = onAdd)
                .semantics { role = Role.Button; contentDescription = add },
            contentAlignment = Alignment.Center,
        ) {
            Icon(NoteriIcons.Plus, null, tint = NoteriTheme.colors.accent, modifier = Modifier.size(Sizes.icon))
        }
    }
}
