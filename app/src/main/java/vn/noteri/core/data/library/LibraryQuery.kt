package vn.noteri.core.data.library

import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocFilter
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Folder
import java.text.Normalizer

/** Lower-cases and strips Vietnamese diacritics ("Đồ án" → "do an") so search ignores accents. */
fun fold(s: String): String {
    val d = Normalizer.normalize(s, Normalizer.Form.NFD)
    val sb = StringBuilder(d.length)
    for (ch in d) {
        when {
            Character.getType(ch) == Character.NON_SPACING_MARK.toInt() -> Unit
            ch == 'đ' || ch == 'Đ' -> sb.append('d')
            else -> sb.append(ch.lowercaseChar())
        }
    }
    return sb.toString()
}

enum class SortMode { RECENT_EDIT, RECENT_CREATE, NAME, MANUAL }

fun List<Doc>.filtered(f: DocFilter): List<Doc> = when (f) {
    DocFilter.ALL -> this
    DocFilter.NOTEBOOK -> filter { it.kind == DocKind.NOTEBOOK }
    DocFilter.PDF -> filter { it.kind == DocKind.PDF }
    DocFilter.NOTE -> filter { it.kind == DocKind.NOTE }
}

fun List<Doc>.sortedBy(mode: SortMode): List<Doc> = when (mode) {
    SortMode.RECENT_EDIT -> sortedByDescending { it.updatedAt }
    SortMode.RECENT_CREATE -> sortedByDescending { it.createdAt }
    SortMode.NAME -> sortedBy { fold(it.title) }
    SortMode.MANUAL -> sortedBy { it.sort }
}

fun searchDocs(docs: List<Doc>, query: String): List<Doc> {
    val q = fold(query.trim())
    return if (q.isEmpty()) emptyList() else docs.filter { q in fold(it.title) }.sortedBy(SortMode.RECENT_EDIT)
}

fun searchFolders(folders: List<Folder>, query: String): List<Folder> {
    val q = fold(query.trim())
    return if (q.isEmpty()) emptyList() else folders.filter { q in fold(it.name) }
}

/** The folder [id] and every folder below it. */
fun descendantIds(all: List<Folder>, id: String): List<String> {
    val out = mutableListOf(id)
    var i = 0
    while (i < out.size) { val p = out[i++]; all.filter { it.parentId == p }.forEach { out += it.id } }
    return out
}
