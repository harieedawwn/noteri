package vn.noteri.core.design.components

import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.union
import vn.noteri.core.design.horizontalSafeArea
import vn.noteri.core.sound.soundClick
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.Desk
import vn.noteri.core.design.deskFill
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space

/**
 * Apple-style screen: a large bold title that scrolls away and collapses into a centred 17sp title with a
 * hairline. [onGear] shows the gear top-right (null hides it). Content is a LazyColumn so scroll drives the collapse.
 */
@Composable
fun LargeTitleScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onGear: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    endIcon: androidx.compose.ui.graphics.vector.ImageVector = NoteriIcons.Gear,
    endDescription: String? = null,
    listState: LazyListState = rememberLazyListState(),
    bottomPadding: androidx.compose.ui.unit.Dp = Space.xxxl,
    content: LazyListScope.() -> Unit,
) {
    val c = NoteriTheme.colors
    val type = NoteriTheme.type
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val barHeight = Sizes.topBar
    // Lists end above the navigation bar and the keyboard (QA §II.16).
    val inset = WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues().calculateBottomPadding()
    // 0 → large title visible, 1 → fully collapsed. Read only in graphicsLayer/alpha lambdas (no recomposition per frame).
    val leave = with(androidx.compose.ui.platform.LocalDensity.current) { vn.noteri.core.design.Sizes.titleCollapse.toPx() }
    val collapse by remember(leave) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / leave).coerceIn(0f, 1f)
        }
    }
    Desk(modifier.fillMaxSize(), inner = Modifier.horizontalSafeArea()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Space.screen, end = Space.screen, top = top + if (onBack == null) Space.s else barHeight, bottom = bottomPadding + inset),
        ) {
            item(key = "large-title") { LargeTitleText(title, subtitle, beside = onBack == null) { collapse } }
            content()
        }
        LargeTitleChrome(title, { collapse }, onBack, onGear, endIcon, endDescription)
    }
}

/** Top bar overlay shared by list and grid scaffolds: collapsed title + hairline fade in as [collapse] goes 0→1. */
/** True while an update is waiting: the gear tile shows a small dot (provided by the home screen). */
val LocalGearDot = androidx.compose.runtime.compositionLocalOf { false }

@Composable
internal fun LargeTitleChrome(
    title: String, collapse: () -> Float, onBack: (() -> Unit)?, onGear: (() -> Unit)?,
    endIcon: androidx.compose.ui.graphics.vector.ImageVector = NoteriIcons.Gear, endDescription: String? = null,
) {
    val c = NoteriTheme.colors
    val type = NoteriTheme.type
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val barHeight = Sizes.topBar
    run {
        Box(Modifier.fillMaxWidth().height(top + barHeight)) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = collapse() }.deskFill())
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(barHeight)
                    .padding(horizontal = Sizes.touch + Space.l).graphicsLayer { alpha = ((collapse() - SMALL_FROM) / (1f - SMALL_FROM)).coerceIn(0f, 1f) },
                contentAlignment = Alignment.Center,
            ) {
                // A tab root is already named by the tab bar.
                if (onBack != null) Text(title, style = type.headline, color = c.ink, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(Sizes.hairline)
                    .graphicsLayer { alpha = collapse() }.background(c.line),
            )
            if (onBack != null) {
                IconTap(NoteriIcons.Back, stringResource(R.string.back), onBack,
                    Modifier.align(Alignment.BottomStart).padding(start = Space.s))
            }
            if (onGear != null) {
                IconTap(endIcon, endDescription ?: stringResource(R.string.settings), onGear,
                    Modifier.align(Alignment.BottomEnd).padding(end = Space.s))
                if (LocalGearDot.current && onGear != null && endIcon == NoteriIcons.Gear) {
                    Box(Modifier.align(Alignment.BottomEnd).padding(end = Space.s + Space.m, bottom = Space.xs + Space.s)
                        .size(Space.s).background(c.danger, CircleShape))
                }
            }
        }
    }
}

@Composable
/** [beside] = a tab root: the title stands in the same row as the gear, so the content starts one row higher. */
internal fun LargeTitleText(title: String, subtitle: String?, beside: Boolean = false, collapse: () -> Float) {
    val c = NoteriTheme.colors
    val type = NoteriTheme.type
    Column(Modifier.fillMaxWidth().padding(bottom = Space.s, end = if (beside) Sizes.touch else Sizes.none)) {
        Text(title, style = type.largeTitle, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }.graphicsLayer { alpha = (1f - collapse() / LARGE_GONE).coerceIn(0f, 1f) })
        if (subtitle != null) Text(subtitle, style = type.body, color = c.ink2, modifier = Modifier.padding(top = Space.xs))
    }
}

@Composable
internal fun IconTap(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: androidx.compose.ui.graphics.Color = NoteriTheme.colors.ink,
) {
    Box(
        modifier.size(if (vn.noteri.core.design.isCompactHeight()) Sizes.touchMin else Sizes.touch).soundClick().clickable(onClick = onClick)
            .semantics { role = Role.Button; contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(Sizes.icon))
    }
}

/** The large title is gone at this share of the way; the small one only starts after that, so the name never shows twice. */
private const val LARGE_GONE = 0.6f
private const val SMALL_FROM = 0.7f

/** Standalone back button (editor stub, full-bleed screens). */
@Composable
fun IconTapBack(onBack: () -> Unit, modifier: Modifier = Modifier) =
    IconTap(NoteriIcons.Back, stringResource(R.string.back), onBack, modifier)
