package vn.noteri.feature.settings

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme

/** Scopes of the settings container transform: a bento tile and the header of its page share the key `settings-<page>`. */
@OptIn(ExperimentalSharedTransitionApi::class)
class SettingsScopes(val shared: SharedTransitionScope, val anim: AnimatedVisibilityScope)

val LocalSettingsScopes = compositionLocalOf<SettingsScopes?> { null }

/** Marks the tile / page header; without scopes (screenshots, reduced motion) it does nothing and the pages just cross-fade. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.settingsBounds(page: SettingsPage): Modifier {
    val s = LocalSettingsScopes.current ?: return this
    val reduced = NoteriTheme.reducedMotion
    return with(s.shared) {
        this@settingsBounds.sharedBounds(
            rememberSharedContentState("settings-${page.name}"), s.anim,
            boundsTransform = { _, _ -> if (reduced) Motion.standard() else Motion.emphasized() },
        )
    }
}
