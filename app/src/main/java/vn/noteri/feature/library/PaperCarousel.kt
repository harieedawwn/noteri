package vn.noteri.feature.library

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import vn.noteri.core.design.CoverDims
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.PaperDims
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperStyle

/**
 * The notebook being made, large, with the papers before and after it peeking in from the sides: a swipe steps through [styles], a choice
 * made below turns to it. Colour, spacing and size fade over. [paperOf] = this setup on another style.
 */
@Composable
internal fun PaperCarousel(styles: List<PaperStyle>, paper: Paper, title: String, paperOf: (PaperStyle) -> Paper, onPick: (PaperStyle) -> Unit, modifier: Modifier = Modifier) {
    val at = styles.indexOf(paper.style).coerceAtLeast(0)
    val pager = rememberPagerState(at) { styles.size }
    val reduced = NoteriTheme.reducedMotion
    val pick by rememberUpdatedState(onPick)
    var turning by remember { mutableStateOf(false) }
    LaunchedEffect(at) {
        if (pager.currentPage == at) return@LaunchedEffect
        turning = true
        try {
            if (reduced) pager.scrollToPage(at) else {
                // A far jump starts next door, so it is always one short turn.
                if (abs(pager.currentPage - at) > 2) pager.scrollToPage(if (at > pager.currentPage) at - 1 else at + 1)
                pager.animateScrollToPage(at, animationSpec = Motion.emphasized())
            }
        } finally { turning = false }
    }
    LaunchedEffect(pager, styles) { snapshotFlow { if (turning) -1 else pager.currentPage }.collect { styles.getOrNull(it)?.let { s -> pick(s) } } }
    BoxWithConstraints(modifier, Alignment.Center) {
        val bookH = maxHeight - PaperDims.bookPad * 2
        val bookW = minOf(bookH * Paper().aspect + CoverDims.spine, maxWidth * MAX_SHARE)
        val slot = bookW + PaperDims.bookGap
        HorizontalPager(pager, Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = (maxWidth - slot) / 2), pageSize = PageSize.Fixed(slot),
            beyondViewportPageCount = 1, key = { styles[it].name }) { i ->
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val off = abs(pager.currentPage - i + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                    val s = 1f - (1f - PaperDims.SIDE_SCALE) * off
                    scaleX = s; scaleY = s; alpha = 1f - (1f - PaperDims.SIDE_ALPHA) * off
                },
                Alignment.Center,
            ) {
                Crossfade(paperOf(styles[i]), animationSpec = if (reduced) snap() else Motion.standard(Motion.MEDIUM_MS), label = "paper") { p ->
                    Box(Modifier.fillMaxSize(), Alignment.Center) { PaperBook(p, bookW, bookH, title = title) }
                }
            }
        }
    }
}

private const val MAX_SHARE = 0.72f
