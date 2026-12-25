package vn.noteri.feature.text

import android.util.LruCache
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import vn.noteri.AppContainer
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.PaperPreview
import vn.noteri.core.model.Doc

/** Library cover of a text document: its first lines on paper. */
object TextCover {
    private class Entry(val at: Long, val text: AnnotatedString)
    private val seen = LruCache<String, Entry>(64)

    @Composable
    fun Thumbnail(c: AppContainer, doc: Doc, modifier: Modifier) = key(doc.id) {
        val text by produceState(seen.get(doc.id)?.text ?: AnnotatedString(""), doc.updatedAt) {
            if (seen.get(doc.id)?.at != doc.updatedAt) seen.put(doc.id, Entry(doc.updatedAt, page(c.texts.head(doc.id))))
            value = seen.get(doc.id).text
        }
        PaperPreview(doc.paper, modifier) {
            Text(text, style = NoteriTheme.type.caption, color = InkColors.all[0], overflow = TextOverflow.Clip, modifier = Modifier.fillMaxWidth().padding(Space.m))
        }
    }

    private fun page(head: String): AnnotatedString = buildAnnotatedString {
        val lines = Markdown.parse(head).filter { it.second.kind != MdKind.BLANK && it.second.kind != MdKind.FENCE }.take(LINES)
        lines.forEachIndexed { i, (s, l) ->
            if (i > 0) append('\n')
            val lead = when (l.kind) { MdKind.BULLET -> "• "; MdKind.NUMBER -> "${l.number}. "; MdKind.CHECK -> if (l.checked) "☑ " else "☐ "; else -> "" }
            if (l.kind == MdKind.HEADING) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(Markdown.plain(s, l)) } else append(lead + Markdown.plain(s, l))
        }
    }

    private const val LINES = 14
}
