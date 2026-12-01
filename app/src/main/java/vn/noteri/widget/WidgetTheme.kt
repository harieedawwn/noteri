package vn.noteri.widget

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import vn.noteri.core.design.AccentPalette
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.settings.ThemeMode

/** The app theme (dark mode, accent, reduced motion) for the widget activities, read from the same settings as MainActivity. */
@Composable
fun WidgetTheme(context: Context, content: @Composable () -> Unit) {
    val prefs by context.container.settings.flow.collectAsState(initial = null)
    val p = prefs
    val dark = when (p?.theme ?: ThemeMode.System) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val seed = when (val i = p?.accentIndex ?: 0) {
        0 -> null
        AccentPalette.CUSTOM_INDEX -> Color(p?.customAccent ?: 0)
        else -> AccentPalette.presets.getOrNull(i)
    }
    val animOff = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    NoteriTheme(dark = dark, reducedMotion = animOff || (p?.reduceEffects ?: false), accentSeed = seed, content = content)
}
