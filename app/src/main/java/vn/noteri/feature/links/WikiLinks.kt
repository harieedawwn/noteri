package vn.noteri.feature.links

import vn.noteri.core.data.library.NoteLink
import vn.noteri.core.model.Doc
import vn.noteri.feature.text.MdMark
import vn.noteri.feature.text.Markdown

/** `[[Tên ghi chú]]` in text documents. Pure: which names a text mentions and which note a name means. */
object WikiLinks {
    /** A name as it may stand between the brackets. */
    fun clean(title: String): String = title.replace(Regex("[\\[\\]\\n\\t]"), " ").replace(Regex(" +"), " ").trim()

    fun wrap(title: String) = "[[${clean(title)}]]"

    fun names(text: String): Set<String> {
        if ("[[" !in text) return emptySet()
        val out = LinkedHashSet<String>()
        for ((s, l) in Markdown.parse(text)) for (m in l.spans) if (m.mark == MdMark.LINK) out += s.substring(m.innerStart, m.innerEnd)
        return out
    }

    /** The note meant by [name]: the one the link was made for ([known]) while it exists, else the newest with that name. */
    fun resolve(name: String, known: List<NoteLink>, docs: List<Doc>, titleOf: (Doc) -> String): Doc? {
        known.firstOrNull { it.title == name }?.let { k -> docs.firstOrNull { it.id == k.id }?.let { return it } }
        return docs.filter { clean(titleOf(it)).equals(name, ignoreCase = true) }.maxByOrNull { it.updatedAt }
    }
}
