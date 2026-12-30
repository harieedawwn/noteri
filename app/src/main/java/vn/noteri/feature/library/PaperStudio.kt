package vn.noteri.feature.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.noteri.R
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.PaperDims
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.bleed
import vn.noteri.core.design.isCompactHeight
import vn.noteri.core.design.paper.PaperArt
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle

/** Styles on offer. A note that already has its page size keeps it, so printed forms only show where they fit. */
internal fun paperStyles(paper: Paper, sizeFree: Boolean): List<PaperStyle> =
    PaperStyle.entries.filter { !it.form || sizeFree || paper.size == PaperSize.A4 || paper.size == PaperSize.A5 || it == paper.style }.sortedBy { it.group }

/** [paper] on [style]; [plain] = the size and spacing to go back to after a printed form, which brings its own. */
internal fun restyled(paper: Paper, style: PaperStyle, plain: Paper): Paper =
    if (style.form) paper.with(style) else paper.copy(style = style, size = plain.size, density = plain.density)

/**
 * Choosing a paper: the notebook it makes, large, and under it (beside it on a wide window) everything that changes it. [showSize] false =
 * the note exists, its page size stays. [name] goes above the controls, [action] below them.
 */
@Composable
fun PaperStudio(
    paper: Paper, onChange: (Paper) -> Unit, showSize: Boolean, modifier: Modifier = Modifier, title: String = "", bookHeight: Dp? = null,
    name: (@Composable () -> Unit)? = null, action: (@Composable () -> Unit)? = null,
) {
    val styles = remember(showSize, paper.size, paper.style) { paperStyles(paper, showSize) }
    var plain by remember { mutableStateOf(paper) }
    SideEffect { if (!paper.style.form) plain = paper }
    val of: (PaperStyle) -> Paper = { if (it == paper.style) paper else restyled(paper, it, plain) }
    val pick: (PaperStyle) -> Unit = { if (it != paper.style) onChange(of(it)) }
    val window = LocalConfiguration.current.screenHeightDp.dp
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth >= PaperDims.twoPane) Row(horizontalArrangement = Arrangement.spacedBy(Space.xl), verticalAlignment = Alignment.CenterVertically) {
            PaperCarousel(styles, paper, title, of, pick, Modifier.weight(1f).clip(Shapes.card).background(NoteriTheme.colors.surface2).height(bookHeight ?: (window - PaperDims.restWide).coerceIn(PaperDims.bookMin, PaperDims.bookMax)))
            Column(Modifier.width(PaperDims.controls)) {
                // On its side a phone has no height for a button row: it sits beside the name.
                val short = isCompactHeight()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { name?.invoke() }
                    if (short && action != null) Box(Modifier.padding(start = Space.m).width(PaperDims.shortButton)) { action() }
                }
                Controls(styles, paper, showSize, of, pick, onChange, plain)
                if (!short && action != null) Box(Modifier.padding(top = Space.l)) { action() }
            }
        } else Column {
            name?.invoke()
            PaperCarousel(styles, paper, title, of, pick, Modifier.bleed(Space.screen).fillMaxWidth().height(bookHeight ?: (window - PaperDims.rest).coerceIn(PaperDims.bookMin, PaperDims.bookMax)))
            Controls(styles, paper, showSize, of, pick, onChange, plain)
            if (action != null) Box(Modifier.padding(top = Space.m)) { action() }
        }
    }
}

/** The same choice inside a settings card. */
@Composable
fun PaperPicker(paper: Paper, onChange: (Paper) -> Unit, showSize: Boolean, modifier: Modifier = Modifier) =
    PaperStudio(paper, onChange, showSize, modifier.clipToBounds(), bookHeight = PaperDims.bookInline)

@Composable
private fun Controls(styles: List<PaperStyle>, paper: Paper, showSize: Boolean, of: (PaperStyle) -> Paper, pick: (PaperStyle) -> Unit, onChange: (Paper) -> Unit, plain: Paper) {
    var pages by rememberSaveable { mutableStateOf(false) }
    val form = paper.style.form; val open = pages && !form
    val reduced = NoteriTheme.reducedMotion
    Column {
        AnimatedContent(open, Modifier.heightIn(min = PaperDims.deck), label = "deck", transitionSpec = {
            (if (reduced) fadeIn(snap()) togetherWith fadeOut(snap()) else fadeIn(Motion.standard()) togetherWith fadeOut(Motion.exit())).using(SizeTransform(clip = false) { _, _ -> snap() })
        }) { choosing ->
            if (choosing) PagesPanel(paper, plain, onChange) else Column {
                PaperStrip(styles, paper, of, pick, Space.screen)
                PaperDots(paper.colorIndex, { onChange(paper.copy(colorIndex = it)) }, Modifier.padding(top = Space.s))
            }
        }
        // One line of small controls; what does not matter on this paper is not there.
        Row(Modifier.fillMaxWidth().padding(top = Space.s).heightIn(min = PaperDims.control), Arrangement.spacedBy(Space.m), Alignment.CenterVertically) {
            if (form) Text(stringResource(R.string.paper_form_hint), style = NoteriTheme.type.caption, color = NoteriTheme.colors.ink2)
            else {
                if (PaperArt.rowMm(paper) > 0f) SpacingControl(paper.density, { onChange(paper.copy(density = it)) })
                if (showSize) PagesButton(paper.size, open, { pages = !pages }, Modifier.weight(1f))
            }
        }
    }
}

/** What happens when a page is full; the size only matters for separate pages. */
@Composable
private fun PagesPanel(paper: Paper, plain: Paper, onChange: (Paper) -> Unit) {
    var sheet by remember { mutableStateOf(plain.size.takeIf { it != PaperSize.INFINITE } ?: PaperSize.A4) }
    val long = paper.size == PaperSize.INFINITE
    Column(Modifier.padding(top = Space.xs)) {
        PageModePicker(long, { onChange(paper.copy(size = if (it) PaperSize.INFINITE else sheet)) })
        Box(Modifier.fillMaxWidth().padding(top = Space.m).height(PaperDims.control)) {
            if (!long) SizeRow(paper.size) { sheet = it; onChange(paper.copy(size = it)) }
        }
    }
}
