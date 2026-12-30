package vn.noteri.feature.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteDims
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space

/** A quick note in the library: the note itself, as tall as its words, boxes that tick in place, a turned-up corner. */
@Composable
fun NoteCover(lines: List<NoteLine>, color: Int, modifier: Modifier = Modifier, onToggle: ((Int) -> Unit)? = null) {
    val i = color.coerceIn(0, PaperColors.all.lastIndex)
    val paper = PaperColors.all[i]
    val ink = if (PaperColors.isDark(i)) Color.White else InkColors.all[0]
    val desk = NoteriTheme.colors.bg; val path = remember { Path() }
    val first = lines.indexOfFirst { it.text.isNotBlank() }
    Column(
        modifier.fillMaxWidth().heightIn(min = NoteDims.coverMin).clip(Shapes.pageThumb).background(paper).drawWithContent {
            drawContent()
            val f = NoteDims.coverFold.toPx(); val w = size.width; val h = size.height
            path.rewind(); path.moveTo(w, h - f); path.lineTo(w, h); path.lineTo(w - f, h); path.close(); drawPath(path, desk)
            path.rewind(); path.moveTo(w, h - f); path.lineTo(w - f, h); path.lineTo(w - f, h - f); path.close(); drawPath(path, ink.copy(alpha = 0.16f))
        }.padding(Space.m),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        lines.withIndex().filter { it.value.text.isNotBlank() || it.value.done != null }.take(NoteDims.COVER_LINES).forEach { (n, l) ->
            Row(verticalAlignment = Alignment.Top) {
                if (l.done != null) Icon(if (l.done) NoteriIcons.CheckBox else NoteriIcons.BoxEmpty, null, tint = ink.copy(alpha = if (l.done) NoteDims.SOFT else 1f),
                    modifier = Modifier.padding(end = Space.xs).size(Sizes.iconSmall).then(if (onToggle != null) Modifier.clickable(role = Role.Checkbox) { onToggle(n) } else Modifier))
                Text(l.text, style = NoteriTheme.type.body.copy(fontWeight = if (n == first) FontWeight.SemiBold else FontWeight.Normal, textDecoration = if (l.done == true) TextDecoration.LineThrough else null),
                    color = if (l.done == true) ink.copy(alpha = NoteDims.SOFT) else ink, maxLines = if (n == first) 3 else 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
