package vn.noteri.feature.library

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.FilterChips
import vn.noteri.core.design.components.PaperPreview
import vn.noteri.core.design.components.bleed
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperGroup
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle

@StringRes
internal fun styleLabel(s: PaperStyle): Int = when (s) {
    PaperStyle.BLANK -> R.string.pattern_blank; PaperStyle.LINED -> R.string.pattern_lined
    PaperStyle.GRID -> R.string.pattern_grid; PaperStyle.DOTS -> R.string.pattern_dots
    PaperStyle.MARGIN -> R.string.pattern_margin; PaperStyle.OLY -> R.string.pattern_oly
    PaperStyle.CORNELL -> R.string.pattern_cornell; PaperStyle.MILLI -> R.string.pattern_milli; PaperStyle.MUSIC -> R.string.pattern_music
    PaperStyle.EXAM_THPT -> R.string.pattern_exam_thpt; PaperStyle.EXAM_CLASS -> R.string.pattern_exam_class
    PaperStyle.ANSWERS_THPT -> R.string.pattern_answers_thpt; PaperStyle.ANSWERS_18 -> R.string.pattern_answers_18
    PaperStyle.ANSWERS_12 -> R.string.pattern_answers_12; PaperStyle.ANSWERS_HSG -> R.string.pattern_answers_hsg
    PaperStyle.ANSWERS_50 -> R.string.pattern_answers_50
    PaperStyle.IELTS_TASK1 -> R.string.pattern_ielts_1; PaperStyle.IELTS_TASK2 -> R.string.pattern_ielts_2
    PaperStyle.IELTS_ANSWERS -> R.string.pattern_ielts_answers
}

@StringRes
private fun groupLabel(g: PaperGroup): Int = when (g) {
    PaperGroup.BASIC -> R.string.paper_basic; PaperGroup.SCHOOL -> R.string.paper_school
    PaperGroup.EXAM -> R.string.paper_exam; PaperGroup.IELTS -> R.string.paper_ielts
}

/** "Ô ly", "Cornell"… for a settings row. */
@Composable
fun paperName(paper: Paper): String = stringResource(styleLabel(paper.style))

/** The pattern, one group at a time, each drawn as the page it makes. */
@Composable
internal fun PaperStylePicker(paper: Paper, onChange: (Paper) -> Unit) {
    val c = NoteriTheme.colors
    var group by remember { mutableStateOf(paper.style.group) }
    FilterChips(PaperGroup.entries.map { it to stringResource(groupLabel(it)) }, group, { group = it }, Modifier.bleed(Space.screen))
    val styles = PaperStyle.entries.filter { it.group == group }
    val perRow = if (group == PaperGroup.BASIC) styles.size else FORMS_PER_ROW
    for (row in styles.chunked(perRow)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.Top) {
        for (style in row) {
            val on = style == paper.style
            Column(
                Modifier.weight(1f).clip(Shapes.rowCover).clickable { onChange(paper.with(style)) }.semantics { role = Role.RadioButton; selected = on },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PaperPreview(
                    paper.with(style).copy(size = if (group == PaperGroup.BASIC) PaperSize.SQUARE else PaperSize.A4),
                    Modifier.fillMaxWidth().clip(Shapes.rowCover).border(if (on) Sizes.ring else Sizes.hairline, if (on) c.accent else c.line, Shapes.rowCover),
                )
                Text(stringResource(styleLabel(style)), style = NoteriTheme.type.caption, color = if (on) c.accent else c.ink, textAlign = TextAlign.Center,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = Space.xs))
            }
        }
        repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

private const val FORMS_PER_ROW = 3
