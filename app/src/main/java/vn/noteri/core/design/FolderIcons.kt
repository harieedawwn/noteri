package vn.noteri.core.design

import androidx.compose.ui.graphics.vector.ImageVector
import vn.noteri.core.design.icons.FolderPaths
import java.text.Normalizer

/** Groups of the folder icon chooser, in the order they are shown. */
enum class IconGroup(val key: String) { MATH("math"), SCIENCE("science"), LANGUAGE("language"), SOCIAL("social"), TECH("tech"), ART("art"), PAPER("paper"), EXAM("exam"), LIFE("life"), MARK("mark") }

/** One folder icon. [index] is what a folder stores. */
class FolderIcon(val index: Int, val group: IconGroup, val label: String, private val keywords: List<String>, path: String) {
    val vector: ImageVector by glyph("folder_$index", path)

    /** How well [folded] text (a folder name or a search) names this icon: 0 = not at all; longer keywords win. */
    fun match(folded: String): Int = keywords.filter { hasWords(folded, it) }.maxOfOrNull { it.length } ?: 0
    fun found(query: String): Boolean = foldName(label).contains(query) || keywords.any { it.startsWith(query) }
    private fun hasWords(text: String, word: String) = " $text ".contains(" $word ")
}

/**
 * Glyphs a folder can wear. The stored index is stable: 0 = none, 1..24 = the first set (kept for folders made before
 * the subject icons, not offered twice), then the rows of [FolderPaths]. Append only.
 */
object FolderIcons {
    private val old: List<ImageVector?> by lazy {
        with(NoteriIcons) {
            listOf(null, Book, Star, Heart, Home, Bookmark, Pen, Calendar, Image, Mic, Bell, Pin, File, Note, Sticky, Mind, Palette, Camera, Moon, Lock,
                Archive, Play, Marker, Shapes, Text)
        }
    }
    val choices: List<FolderIcon> by lazy {
        FolderPaths.rows().mapIndexed { i, (g, label, keys, path) -> FolderIcon(FIRST_NEW + i, IconGroup.entries.first { it.key == g }, label, keys.split(','), path) }
    }

    fun of(index: Int): ImageVector? = if (index < FIRST_NEW) old.getOrNull(index) else choices.getOrNull(index - FIRST_NEW)?.vector

    /** Icons that fit a folder called [name] ("Hoá 12" → flask first), best first. */
    fun suggest(name: String, max: Int = 5): List<FolderIcon> {
        val t = foldName(name)
        if (t.isBlank()) return emptyList()
        val hits = choices.map { it to it.match(t) }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
        val group = hits.firstOrNull()?.group ?: return emptyList()
        return (hits + choices.filter { it.group == group }).distinct().take(max)
    }

    fun search(query: String): List<FolderIcon> = foldName(query).let { q -> if (q.isBlank()) choices else choices.filter { it.found(q) } }

    private const val FIRST_NEW = 25
}

/** Lower case, no diacritics, single spaces, digits and punctuation dropped: "Hoá 12A" → "hoa a". */
internal fun foldName(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(MARKS, "").replace('đ', 'd').replace(OTHER, " ").trim()
private val MARKS = Regex("\\p{Mn}+")
private val OTHER = Regex("[^a-z]+")
