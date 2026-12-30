package vn.noteri.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** Personal choices the drawing code reads directly. [dockSize]: 0 small, 1 normal, 2 large. */
@Immutable
data class UiPrefs(val folderPages: Boolean = true, val dockSize: Int = 1) {
    val dockScale: Float get() = when (dockSize) { 0 -> 0.88f; 2 -> 1.16f; else -> 1f }
}
val LocalUiPrefs = staticCompositionLocalOf { UiPrefs() }

/** Used in place of the platform's while "Rung khi chạm" is off. */
object NoHaptics : HapticFeedback { override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit }
