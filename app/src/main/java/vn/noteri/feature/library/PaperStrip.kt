package vn.noteri.feature.library

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.PaperDims
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.bleed
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperGroup
import vn.noteri.core.model.PaperStyle
import vn.noteri.core.sound.UiSound
import vn.noteri.core.sound.soundClick

@StringRes
internal fun styleLabel(s: PaperStyle): Int = when (s) {
    PaperStyle.BLANK -> R.string.pattern_blank; PaperStyle.LINED -> R.string.pattern_lined
    PaperStyle.GRID -> R.string.pattern_grid; PaperStyle.DOTS -> R.string.pattern_dots
    PaperStyle.MARGIN -> R.string.pattern_margin; PaperStyle.OLY -> R.string.pattern_oly
    PaperStyle.CORNELL -> R.string.pattern_cornell; PaperStyle.MILLI -> R.string.pattern_milli; PaperStyle.MUSIC -> R.string.pattern_music
    PaperStyle.EXAM_THPT -> R.string.pattern_exam_thpt; PaperStyle.EXAM_CLASS -> R.string.pattern_exam_class
    PaperStyle.ANSWERS_THPT -> R.string.pattern_answers_thpt; PaperStyle.ANSWERS_18 -> R.string.pattern_answers_18
    PaperStyle.ANSWERS_12 -> R.string.pattern_answers_12; PaperStyle.ANSWERS_HSG -> R.string.pattern_answers_hsg; PaperStyle.ANSWERS_50 -> R.string.pattern_answers_50
    PaperStyle.IELTS_TASK1 -> R.string.pattern_ielts_1; PaperStyle.IELTS_TASK2 -> R.string.pattern_ielts_2
    PaperStyle.IELTS_ANSWERS -> R.string.pattern_ielts_answers
}

/** Under a strip picture there is room for two short words; the group above says the rest. */
@StringRes
private fun shortLabel(s: PaperStyle): Int = when (s) {
    PaperStyle.MARGIN -> R.string.short_margin; PaperStyle.MILLI -> R.string.short_milli; PaperStyle.MUSIC -> R.string.short_music
    PaperStyle.EXAM_THPT -> R.string.short_essay; PaperStyle.ANSWERS_THPT -> R.string.short_choice_40; PaperStyle.ANSWERS_18 -> R.string.short_choice_18
    PaperStyle.ANSWERS_12 -> R.string.short_choice_12; PaperStyle.ANSWERS_HSG -> R.string.short_choice_hsg; PaperStyle.ANSWERS_50 -> R.string.short_choice_50; PaperStyle.EXAM_CLASS -> R.string.short_class
    PaperStyle.IELTS_TASK1 -> R.string.short_task1; PaperStyle.IELTS_TASK2 -> R.string.short_task2; PaperStyle.IELTS_ANSWERS -> R.string.short_listen
    else -> styleLabel(s)
}

@StringRes
private fun groupLabel(g: PaperGroup): Int = when (g) {
    PaperGroup.BASIC -> R.string.paper_basic; PaperGroup.SCHOOL -> R.string.paper_school
    PaperGroup.EXAM -> R.string.paper_exam; PaperGroup.IELTS -> R.string.paper_ielts
}

/** "Ô ly", "Cornell"… for a settings row. */
@Composable
fun paperName(paper: Paper): String = stringResource(styleLabel(paper.style))

/** Every paper in one row that scrolls sideways, [bleed] past the margins. A group's name goes straight to it: to the paper last looked at there, or its first. */
@Composable
internal fun PaperStrip(styles: List<PaperStyle>, paper: Paper, paperOf: (PaperStyle) -> Paper, onPick: (PaperStyle) -> Unit, bleed: Dp, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val at = styles.indexOf(paper.style).coerceAtLeast(0)
    val row = rememberLazyListState((at - 1).coerceAtLeast(0))
    val last = remember { mutableStateMapOf<PaperGroup, PaperStyle>() }
    LaunchedEffect(at) { last[paper.style.group] = paper.style; row.animateScrollToItem((at - 1).coerceAtLeast(0)) }
    Column(modifier) {
        val groups = PaperGroup.entries.filter { g -> styles.any { it.group == g } }
        Row(Modifier.fillMaxWidth().height(PaperDims.tab), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            for (g in groups) {
                val on = g == paper.style.group
                Box(
                    Modifier.height(PaperDims.tab - Space.xs).clip(Shapes.capsule).background(if (on) c.surface2 else Color.Transparent).soundClick(UiSound.Tool)
                        .clickable { if (!on) onPick(last[g] ?: styles.first { it.group == g }) }.padding(horizontal = Space.m)
                        .semantics { role = Role.Tab; selected = on },
                    Alignment.Center,
                ) { Text(stringResource(groupLabel(g)), style = NoteriTheme.type.label.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium), color = if (on) c.ink else c.ink2, maxLines = 1) }
            }
        }
        LazyRow(Modifier.padding(top = Space.s).bleed(bleed).fillMaxWidth(), row, PaddingValues(horizontal = bleed)) {
            itemsIndexed(styles, key = { _, s -> s.name }) { i, s ->
                // A little air where a new group starts.
                val start = i > 0 && styles[i - 1].group != s.group
                val on = s == paper.style; val name = stringResource(styleLabel(s))
                Column(
                    Modifier.padding(start = if (start) Space.m else Space.xs / 4).width(PaperDims.thumbCell).clip(Shapes.rowCover).soundClick(UiSound.Tool).clickable { onPick(s) }
                        .semantics(mergeDescendants = true) { role = Role.RadioButton; selected = on; contentDescription = name },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.border(if (on) Sizes.ring else Sizes.none, if (on) c.accent else Color.Transparent, Shapes.stripRing).padding(Sizes.ringBold)) {
                        Box(Modifier.size(PaperDims.thumbWidth, PaperDims.thumbHeight).clip(Shapes.rowCover)
                            .paperFace(paperOf(s).copy(size = Paper().size), ink = false, zoom = if (s.form || s == PaperStyle.CORNELL) 1f else PaperDims.STRIP_ZOOM)
                            .border(Sizes.hairline, c.line, Shapes.rowCover))
                    }
                    Text(stringResource(shortLabel(s)), style = NoteriTheme.type.caption.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal), color = if (on) c.ink else c.ink2,
                        textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.xs))
                }
            }
        }
    }
}
