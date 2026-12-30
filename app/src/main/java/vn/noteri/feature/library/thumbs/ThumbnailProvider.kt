package vn.noteri.feature.library.thumbs

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.core.design.InkColors
import androidx.compose.ui.graphics.Color
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.PaperPreview
import vn.noteri.core.model.Doc

/**
 * Draws a doc's cover page for the library. P03 renders paper colour + pattern + the typed title; P04 plugs in ink,
 * P06 PDF pages by providing another implementation through [LocalThumbnails].
 */
interface ThumbnailProvider {
    @Composable fun Thumbnail(doc: Doc, modifier: Modifier)
    /** The words of a typed quick note; null = a drawn page. */
    fun note(doc: Doc): List<vn.noteri.feature.notes.NoteLine>? = null
    fun toggleNote(doc: Doc, line: Int) {}
}

object PaperThumbnails : ThumbnailProvider {
    @Composable
    override fun Thumbnail(doc: Doc, modifier: Modifier) {
        PaperPreview(doc.paper, modifier) {
            Text(
                doc.title, style = NoteriTheme.type.label, color = if (PaperColors.isDark(doc.paper.colorIndex)) Color.White else InkColors.all[0], maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(Space.m),
            )
        }
    }
}

val LocalThumbnails = staticCompositionLocalOf<ThumbnailProvider> { PaperThumbnails }
