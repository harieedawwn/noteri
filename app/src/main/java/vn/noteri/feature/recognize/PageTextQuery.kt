package vn.noteri.feature.recognize

import vn.noteri.core.data.library.fold

/** Pure helpers around the handwriting index (unit-tested). */
object PageTextQuery {
    /** What goes into the FTS `body` column: folded, single-spaced. */
    fun body(text: String): String = fold(text).replace(Regex("\\s+"), " ").trim()

    /** FTS4 MATCH expression: every typed word is a prefix on the body column ("cap so" → `body:cap* body:so*`); null when there is nothing to find. */
    fun match(query: String): String? {
        val words = fold(query).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return null
        return words.joinToString(" ") { "body:$it*" }
    }

    /** A short stretch of [text] around the first hit of [query], with "…" where it was cut. */
    fun snippet(text: String, query: String, radius: Int = 36): String {
        val flat = text.replace(Regex("\\s+"), " ").trim()
        val word = fold(query).split(Regex("[^\\p{L}\\p{N}]+")).firstOrNull { it.isNotEmpty() } ?: return flat.take(radius * 2)
        // fold() keeps the length of every character it keeps, but drops combining marks: compare per code point.
        val folded = foldedWithIndex(flat)
        val at = folded.first.indexOf(word).takeIf { it >= 0 }?.let { folded.second[it] } ?: 0
        val from = (at - radius).coerceAtLeast(0)
        val to = (at + radius).coerceAtMost(flat.length)
        return (if (from > 0) "…" else "") + flat.substring(from, to).trim() + (if (to < flat.length) "…" else "")
    }

    /** First line of recognised text as a title: trimmed, at most [max] characters, cut at a word. */
    fun title(text: String, max: Int = 40): String? {
        val line = text.lineSequence().map { it.trim() }.firstOrNull { it.length >= 2 } ?: return null
        if (line.length <= max) return line
        val cut = line.substring(0, max)
        return cut.substringBeforeLast(' ', cut).trim().ifEmpty { cut }
    }

    private fun foldedWithIndex(s: String): Pair<String, IntArray> {
        val sb = StringBuilder(); val idx = ArrayList<Int>()
        for (i in s.indices) {
            val f = fold(s[i].toString())
            for (ch in f) { sb.append(ch); idx += i }
        }
        return sb.toString() to idx.toIntArray()
    }
}
