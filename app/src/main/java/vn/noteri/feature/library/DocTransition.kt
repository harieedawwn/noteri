package vn.noteri.feature.library

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme

/** Scopes provided by the nav host so a library cell and the editor root share the key `doc-<id>` (architecture.md). */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.docBounds(docId: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val anim = LocalAnimatedScope.current ?: return this
    val reduced = NoteriTheme.reducedMotion
    return with(shared) {
        this@docBounds.sharedBounds(
            rememberSharedContentState("doc-$docId"), anim,
            boundsTransform = { _, _ -> if (reduced) Motion.standard() else Motion.emphasized() },
        )
    }
}
