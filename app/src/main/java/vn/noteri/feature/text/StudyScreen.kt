package vn.noteri.feature.text

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.TextDims
import vn.noteri.core.design.components.IconTapBack
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.design.horizontalSafeArea
import vn.noteri.feature.export.ActionButton
import vn.noteri.feature.settings.Segmented

/** "Học": covered words to tap open, or a section to write again from memory and compare. */
@Composable
fun StudyScreen(text: String, recalled: MutableMap<String, String>, onBack: () -> Unit, modifier: Modifier = Modifier, startTyping: Boolean? = null, startSection: Int? = null, startCompared: Boolean = false) {
    val lines = remember(text) { Markdown.parse(text).filter { it.second.kind != MdKind.BLANK && it.second.kind != MdKind.FENCE } }
    val sections = remember(text) { Recall.sections(text) }
    var typing by remember { mutableStateOf(startTyping ?: lines.none { (_, l) -> l.spans.any { it.mark == MdMark.CLOZE } }) }
    val open = remember(text) { mutableStateSetOf<Int>() }
    Column(modifier.statusBarsPadding().horizontalSafeArea().imePadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().heightIn(min = Sizes.topBar).padding(end = Space.screen), verticalAlignment = Alignment.CenterVertically) {
            IconTapBack(onBack)
            Segmented(listOf(false to stringResource(R.string.study_cover), true to stringResource(R.string.study_type)), typing, { typing = it }, Modifier.weight(1f))
        }
        Box(Modifier.weight(1f).widthIn(max = TextDims.columnMax).fillMaxWidth()) {
            if (typing) RecallPane(sections, recalled, startSection, startCompared) else CoverPane(lines, open)
        }
    }
}

@Composable
private fun CoverPane(lines: List<Pair<String, MdLine>>, open: MutableSet<Int>) {
    val any = remember(lines) { lines.any { (_, l) -> l.spans.any { it.mark == MdMark.CLOZE } } }
    if (!any) { Hint(stringResource(R.string.study_no_cloze)); return }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).padding(horizontal = Space.screen), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            item { Box(Modifier.padding(top = Space.xs)) }
            itemsIndexed(lines) { i, (s, l) -> CoverLine(s, l, i * PER_LINE, open) }
            item { Box(Modifier.padding(bottom = Space.xl)) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.screen, vertical = Space.s)) {
            ActionButton(stringResource(R.string.study_cover_again), false, open.isNotEmpty(), Modifier.weight(1f)) { open.clear() }
        }
    }
}

@Composable
private fun Hint(text: String) = Text(text, style = NoteriTheme.type.body, color = NoteriTheme.colors.ink2, modifier = Modifier.padding(Space.screen))

@Composable
private fun RecallPane(sections: List<Section>, recalled: MutableMap<String, String>, startSection: Int?, startCompared: Boolean) {
    var picked by remember(sections) { mutableStateOf(startSection) }
    var comparing by remember(sections) { mutableStateOf(startCompared) }
    val i = picked
    BackHandler(enabled = i != null) { if (comparing) comparing = false else picked = null }
    when {
        sections.isEmpty() -> Hint(stringResource(R.string.study_empty))
        i == null -> SectionList(sections) { picked = it; comparing = false }
        !comparing -> TypePane(sections[i], recalled[sections[i].key].orEmpty(), { recalled[sections[i].key] = it }, { picked = null }) { comparing = true }
        else -> ComparePane(sections[i], recalled[sections[i].key].orEmpty(), onAgain = { recalled[sections[i].key] = ""; comparing = false }) { comparing = false }
    }
}

@Composable
private fun sectionTitle(s: Section) = s.title.ifBlank { stringResource(if (s.level == Recall.INTRO) R.string.study_intro else R.string.study_whole) }

@Composable
private fun SectionList(sections: List<Section>, onPick: (Int) -> Unit) {
    val c = NoteriTheme.colors
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.screen), verticalArrangement = Arrangement.spacedBy(Space.s)) {
        item { Box(Modifier.padding(top = Space.xs)) }
        itemsIndexed(sections) { i, s ->
            Row(
                Modifier.fillMaxWidth().padding(start = Space.l * (s.level - 1).coerceIn(0, 3)).background(c.surface, Shapes.field)
                    .pressScale({ onPick(i) }, role = Role.Button).heightIn(min = Sizes.touch).padding(horizontal = Space.l, vertical = Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(sectionTitle(s), style = NoteriTheme.type.headline, color = c.ink, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.study_ideas, s.lines.size), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(start = Space.m))
            }
        }
        item { Box(Modifier.padding(bottom = Space.xl)) }
    }
}

@Composable
private fun TypePane(s: Section, typed: String, onTyped: (String) -> Unit, onOther: () -> Unit, onCompare: () -> Unit) {
    val c = NoteriTheme.colors
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        Text(sectionTitle(s), style = NoteriTheme.type.title, color = c.ink, modifier = Modifier.padding(vertical = Space.s))
        Box(Modifier.weight(1f).fillMaxWidth().background(c.surface, Shapes.card).verticalScroll(rememberScrollState()).padding(Space.l)) {
            if (typed.isEmpty()) Text(stringResource(R.string.study_type_hint), style = NoteriTheme.type.headline.copy(fontWeight = FontWeight.Normal), color = c.ink2)
            BasicTextField(
                typed, onTyped, textStyle = NoteriTheme.type.headline.copy(color = c.ink, fontWeight = FontWeight.Normal), cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth().heightIn(min = TextDims.typingMin),
            )
        }
        Row(Modifier.fillMaxWidth().padding(vertical = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            ActionButton(stringResource(R.string.study_other), false, true, Modifier.weight(1f)) { focus.clearFocus(); onOther() }
            ActionButton(stringResource(R.string.study_compare), true, typed.isNotBlank(), Modifier.weight(1f)) { focus.clearFocus(); onCompare() }
        }
    }
}

@Composable
private fun ComparePane(s: Section, typed: String, onAgain: () -> Unit, onMore: () -> Unit) {
    val c = NoteriTheme.colors
    val result by produceState<List<RecallLine>?>(null, s, typed) { value = withContext(Dispatchers.Default) { Recall.compare(s.lines, typed) } }
    val lines = result ?: return
    val gaps = lines.count { it.missing.isNotEmpty() }
    Column(Modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        Text(if (gaps == 0) stringResource(R.string.study_complete) else stringResource(R.string.study_missing, gaps), style = NoteriTheme.type.title, color = c.ink,
            modifier = Modifier.padding(vertical = Space.s))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            item { Label(stringResource(R.string.study_original)) }
            items(lines) { CompareLine(it) }
            item { Label(stringResource(R.string.study_yours)) }
            item { Text(typed.trim(), style = NoteriTheme.type.body, color = c.ink, modifier = Modifier.fillMaxWidth().background(c.surface, Shapes.field).padding(Space.m)) }
            item { Box(Modifier.padding(bottom = Space.l)) }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            ActionButton(stringResource(R.string.study_again), false, true, Modifier.weight(1f), onAgain)
            ActionButton(stringResource(R.string.study_more), true, true, Modifier.weight(1f), onMore)
        }
    }
}

@Composable
private fun Label(text: String) = Text(text, style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2, modifier = Modifier.padding(top = Space.s))

/** Lines with a gap stand out on a card with the missing words marked; complete lines step back. */
@Composable
private fun CompareLine(l: RecallLine) {
    val c = NoteriTheme.colors
    val gap = l.missing.isNotEmpty()
    val text = buildAnnotatedString {
        var at = 0
        for (r in l.missing) {
            append(l.text.substring(at, r.first))
            withStyle(SpanStyle(color = c.danger, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)) { append(l.text.substring(r)) }
            at = r.last + 1
        }
        append(l.text.substring(at))
    }
    Text(text, style = NoteriTheme.type.headline.copy(fontWeight = FontWeight.Normal), color = if (gap) c.ink else c.ink2,
        modifier = Modifier.fillMaxWidth().then(if (gap) Modifier.background(c.surface, Shapes.field) else Modifier).padding(Space.m))
}

/** Ids of covered words are line × this + position in the line. */
private const val PER_LINE = 1000
