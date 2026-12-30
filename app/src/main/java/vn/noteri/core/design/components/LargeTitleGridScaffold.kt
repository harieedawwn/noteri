package vn.noteri.core.design.components

import vn.noteri.core.design.horizontalSafeArea
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import vn.noteri.core.design.desk
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space

/**
 * [LargeTitleScaffold] with a staggered grid body (library, folders). Headers and shelves are added by the caller
 * as `span = StaggeredGridItemSpan.FullLine` items; page thumbnails are single-cell items.
 */
@Composable
fun LargeTitleGridScaffold(
    title: String,
    columns: Int,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onGear: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    state: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    bottomPadding: Dp = Space.xxxl,
    gridModifier: Modifier = Modifier,
    content: LazyStaggeredGridScope.() -> Unit,
) {
    val c = NoteriTheme.colors
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val leave = with(androidx.compose.ui.platform.LocalDensity.current) { vn.noteri.core.design.Sizes.titleCollapse.toPx() }
    val collapse by remember(leave) {
        derivedStateOf {
            if (state.firstVisibleItemIndex > 0) 1f
            else (state.firstVisibleItemScrollOffset / leave).coerceIn(0f, 1f)
        }
    }
    Box(modifier.fillMaxSize().desk().horizontalSafeArea()) {
        LazyVerticalStaggeredGrid(
            columns = vn.noteri.core.design.AdaptiveCells(columns),
            state = state,
            modifier = gridModifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Space.screen, end = Space.screen, top = top + if (onBack == null) Space.s else Sizes.topBar, bottom = bottomPadding),
            horizontalArrangement = Arrangement.spacedBy(Space.gridH),
            verticalItemSpacing = Space.gridV,
        ) {
            item(key = "large-title", span = StaggeredGridItemSpan.FullLine) { LargeTitleText(title, subtitle, beside = onBack == null) { collapse } }
            content()
        }
        LargeTitleChrome(title, { collapse }, onBack, onGear)
    }
}
