package vn.noteri.core.data.settings

import android.content.Context
import android.content.res.Configuration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import vn.noteri.core.design.DeskLevel
import vn.noteri.core.design.Palettes
import vn.noteri.core.design.ThemeLook
import vn.noteri.core.design.Tone
import vn.noteri.feature.settings.AppPrefs
import vn.noteri.feature.settings.AppSettings
import vn.noteri.feature.settings.ThemeMode

/**
 * The one place that turns the user's mode + palette settings into colours. The app shell, settings previews and
 * widgets ("Theo ứng dụng") all read through here, so they never disagree.
 */
object ThemeRepository {
    fun tone(p: AppPrefs, systemDark: Boolean): Tone = when (p.theme) {
        ThemeMode.Light -> Tone.Light
        ThemeMode.Dark -> if (p.dim) Tone.Dim else Tone.Dark
        ThemeMode.System -> if (systemDark) Tone.Dark else Tone.Light
    }

    fun look(p: AppPrefs, systemDark: Boolean): ThemeLook = Palettes.look(tone(p, systemDark), p.palette, p.hue, p.strength, DeskLevel.of(p.desk))

    fun systemDark(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    /** Live look for non-Compose readers (widgets, notifications). */
    fun flow(context: Context, settings: AppSettings): Flow<ThemeLook> = settings.flow.map { look(it, systemDark(context)) }

    suspend fun current(context: Context, settings: AppSettings): ThemeLook = look(settings.current(), systemDark(context))
}
