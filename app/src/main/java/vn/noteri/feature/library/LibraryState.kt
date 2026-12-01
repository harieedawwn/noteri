package vn.noteri.feature.library

import androidx.compose.runtime.Immutable
import vn.noteri.core.data.library.descendantIds
import vn.noteri.core.model.Doc
import vn.noteri.core.model.Folder

/** Everything the library screens derive from. [loaded] is false until the first database emission. */
@Immutable
data class LibraryData(val folders: List<Folder> = emptyList(), val docs: List<Doc> = emptyList(), val loaded: Boolean = false)

/**
 * A folder pocket: [subColors] = colour indices of up to two direct subfolders (drawn at the back), [subCount] = all
 * direct subfolders, [pageTotal] = pages of every doc inside (subfolders included), [peekDocs] = the two newest docs
 * (their real thumbnails peek out in front of the subfolders).
 */
@Immutable
data class FolderUi(val folder: Folder, val subColors: List<Int>, val subCount: Int, val pageTotal: Int, val peekDocs: List<Doc>)

fun folderUiFor(data: LibraryData, f: Folder): FolderUi {
    val ids = descendantIds(data.folders, f.id).toSet()
    val inside = data.docs.filter { it.folderId in ids }
    val subs = data.folders.filter { it.parentId == f.id }.sortedBy { it.sort }
    return FolderUi(f, subs.take(2).map { it.colorIndex }, subs.size, inside.sumOf { it.pageCount },
        inside.sortedByDescending { it.updatedAt }.take(2))
}

fun folderUis(data: LibraryData, parentId: String?): List<FolderUi> =
    data.folders.filter { it.parentId == parentId }.sortedBy { it.sort }.map { folderUiFor(data, it) }

fun LibraryData.folder(id: String?): Folder? = id?.let { i -> folders.firstOrNull { it.id == i } }

/** "Thư mục › Con" path used in the move picker. */
fun LibraryData.pathOf(id: String): String {
    val parts = ArrayDeque<String>()
    var cur = folder(id)
    while (cur != null) { parts.addFirst(cur.name); cur = folder(cur.parentId) }
    return parts.joinToString(" › ")
}
