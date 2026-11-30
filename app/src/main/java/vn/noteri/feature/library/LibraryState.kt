package vn.noteri.feature.library

import androidx.compose.runtime.Immutable
import vn.noteri.core.data.library.descendantIds
import vn.noteri.core.model.Doc
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper

/** Everything the library screens derive from. [loaded] is false until the first database emission. */
@Immutable
data class LibraryData(val folders: List<Folder> = emptyList(), val docs: List<Doc> = emptyList(), val loaded: Boolean = false)

/** A folder pocket: count includes subfolders' docs; [peeks] are the papers of its two newest docs. */
@Immutable
data class FolderUi(val folder: Folder, val count: Int, val peeks: List<Paper>)

fun folderUis(data: LibraryData, parentId: String?): List<FolderUi> =
    data.folders.filter { it.parentId == parentId }.sortedBy { it.sort }.map { f ->
        val ids = descendantIds(data.folders, f.id).toSet()
        val inside = data.docs.filter { it.folderId in ids }
        FolderUi(f, inside.size, inside.sortedByDescending { it.updatedAt }.take(2).map { it.paper })
    }

fun LibraryData.folder(id: String?): Folder? = id?.let { i -> folders.firstOrNull { it.id == i } }

/** "Thư mục › Con" path used in the move picker. */
fun LibraryData.pathOf(id: String): String {
    val parts = ArrayDeque<String>()
    var cur = folder(id)
    while (cur != null) { parts.addFirst(cur.name); cur = folder(cur.parentId) }
    return parts.joinToString(" › ")
}
