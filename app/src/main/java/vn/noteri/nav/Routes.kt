package vn.noteri.nav

import kotlinx.serialization.Serializable

/** `Route.Editor.page` default: reopen where the user left off. */
const val RESUME_PAGE = -1

/** Type-safe routes. Deep links (noteri://doc/{id}, noteri://today) are added with the widgets phase. */
sealed interface Route {
    @Serializable data object Home : Route
    /** [from]: the notes under this one that were left through a link, oldest first, comma separated. */
    @Serializable data class Editor(val docId: String, val page: Int = RESUME_PAGE, val from: String = "") : Route
    @Serializable data class FolderView(val folderId: String? = null) : Route
    @Serializable data object Settings : Route
    @Serializable data object Search : Route
    @Serializable data object Calibrate : Route
    @Serializable data object Onboarding : Route
    @Serializable data object Permissions : Route
}
