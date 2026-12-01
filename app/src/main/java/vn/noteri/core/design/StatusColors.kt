package vn.noteri.core.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Soft "on / saved" chip colours (green on light green). Theme aware; used by status chips in settings and calibration. */
@Immutable
data class StatusColor(val bg: Color, val fg: Color)

object StatusColors {
    private val onLight = StatusColor(Color(0xFFDDEFE4), Color(0xFF1F6B45))
    private val onDark = StatusColor(Color(0xFF1D3A2B), Color(0xFF8FD3AB))
    val on: StatusColor @Composable get() = if (NoteriTheme.colors.isDark) onDark else onLight
}

/** Tile colours of the settings groups (folder fronts reused so the tiles match the app's palette). */
object SettingsTiles {
    val write = Color(0xFF2F4FD0)
    val look = FolderColors.all[0].front
    val library = FolderColors.all[1].front
    val today = FolderColors.all[7].front
    val widget = FolderColors.all[2].front
    val backup = FolderColors.all[3].front
    val app = FolderColors.all[6].front
}
