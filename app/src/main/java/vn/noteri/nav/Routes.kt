package vn.noteri.nav

import kotlinx.serialization.Serializable

/** Type-safe routes. Deep links (noteri://doc/{id}, noteri://today) are added with the widgets phase. */
sealed interface Route {
    @Serializable data object Home : Route
    @Serializable data class Editor(val docId: String, val page: Int = 0) : Route
    @Serializable data class FolderView(val folderId: String? = null) : Route
    @Serializable data object Settings : Route
    @Serializable data object Search : Route
    @Serializable data object Calibrate : Route
    @Serializable data object Onboarding : Route
    @Serializable data object Permissions : Route
}
