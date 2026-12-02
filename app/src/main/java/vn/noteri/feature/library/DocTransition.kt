package vn.noteri.feature.library

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.ResizeMode.Companion.scaleToBounds
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space

/** Scopes provided by the nav host so a library cell and the editor root share the key `doc-<id>` (architecture.md). */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Container transform thumbnail ↔ page (docs/spec/v3/motion.md): one spring (damping 0.9, stiffness 380) for the
 * bounds, corner 12 → 0, contents cross-fade around 35% of the travel. The predictive back gesture seeks the same
 * transition, so the page follows the finger back into the exact thumbnail and commit finishes it.
 */
object DocMotion {
    const val DAMPING = 0.9f
    const val STIFFNESS = 380f
    const val CROSSFADE_AT = 0.35f
    fun <T> bounds(): FiniteAnimationSpec<T> = spring(dampingRatio = DAMPING, stiffness = STIFFNESS)
    /** Fade window centred on [CROSSFADE_AT] of the nominal LONG travel. */
    val fadeDelay = (Motion.LONG_MS * CROSSFADE_AT - Motion.SHORT_MS / 2f).toInt().coerceAtLeast(0)
    /** Corner radius at progress [p] (0 = thumbnail, 1 = page) in px. */
    fun corner(cellPx: Float, p: Float) = cellPx * (1f - p.coerceIn(0f, 1f))
}

/** True while this destination is entering or leaving (including a predictive back seek). */
fun AnimatedVisibilityScope.isMoving(): Boolean = transition.currentState != transition.targetState

/** Marks a library thumbnail ([page] = false) or the editor page ([page] = true) for the container transform. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.docBounds(docId: String, page: Boolean = false): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val anim = LocalAnimatedScope.current ?: return this
    val reduced = NoteriTheme.reducedMotion
    val shown = anim.transition.pageProgress(reduced)
    val shape = remember(shown, page) { ProgressCornerShape(shown, page) }
    val fadeSpec = if (reduced) Motion.standard<Float>() else tween(Motion.SHORT_MS, DocMotion.fadeDelay, Motion.standard)
    return with(shared) {
        this@docBounds.sharedBounds(
            rememberSharedContentState("doc-$docId"), anim,
            enter = fadeIn(fadeSpec), exit = fadeOut(fadeSpec),
            boundsTransform = { _, _ -> if (reduced) Motion.standard() else DocMotion.bounds() },
            // Lay the page out once at its final size and scale it: no relayout of the ink view per frame.
            resizeMode = scaleToBounds(ContentScale.Crop),
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

/** 1 while this side is fully shown, 0 when gone; follows the same spring (and a predictive seek). */
@Composable
private fun Transition<EnterExitState>.pageProgress(reduced: Boolean): State<Float> =
    animateFloat(transitionSpec = { if (reduced) Motion.standard() else DocMotion.bounds() }, label = "doc") {
        if (it == EnterExitState.Visible) 1f else 0f
    }

/** Rounded rect whose radius tracks the transition: the page side sharpens to 0, the thumbnail side rounds to 12. */
private class ProgressCornerShape(private val shown: State<Float>, private val page: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cell = with(density) { Space.m.toPx() }
        val p = if (page) shown.value else 1f - shown.value
        val r = DocMotion.corner(cell, p)
        // Outline.Rounded: no Path allocated per frame (the overlay clip asks for the outline every frame).
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r)))
    }
}
