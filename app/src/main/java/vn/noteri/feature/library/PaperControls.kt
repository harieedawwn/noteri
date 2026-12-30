package vn.noteri.feature.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.PaperDims
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.model.PaperDensity
import vn.noteri.core.model.PaperSize
import vn.noteri.core.sound.UiSound
import vn.noteri.core.sound.soundClick

/** All paper colours in one row. */
@Composable
internal fun PaperDots(selected: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors; val names = stringArrayResource(R.array.paper_tones)
    Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        PaperColors.all.forEachIndexed { i, color ->
            val on = i == selected
            Box(
                Modifier.weight(1f).height(PaperDims.control).clip(CircleShape).soundClick(UiSound.Tool).clickable { onPick(i) }
                    .semantics { role = Role.RadioButton; this.selected = on; names.getOrNull(i)?.let { contentDescription = it } },
                Alignment.Center,
            ) {
                Box(Modifier.border(Sizes.ring, if (on) c.accent else Color.Transparent, CircleShape).padding(Space.xs)
                    .size(PaperDims.dot).background(color, CircleShape).border(Sizes.hairline, c.line, CircleShape))
            }
        }
    }
}

/** Wide, normal and tight ruling as three small pictures of lines. */
@Composable
internal fun SpacingControl(value: PaperDensity, onPick: (PaperDensity) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Row(modifier.clip(Shapes.button).background(c.surface2).padding(Space.xs)) {
        for (d in PaperDensity.entries) {
            val on = d == value; val label = stringResource(when (d) { PaperDensity.LOOSE -> R.string.density_loose; PaperDensity.NORMAL -> R.string.density_normal; PaperDensity.TIGHT -> R.string.density_tight })
            val tint = if (on) c.ink else c.ink2
            Box(
                Modifier.size(PaperDims.spacingCell, PaperDims.control - Space.s).clip(Shapes.pageThumb).background(if (on) c.surface else c.surface2).soundClick(UiSound.Tool).clickable { onPick(d) }
                    .semantics { role = Role.RadioButton; selected = on; contentDescription = label },
                Alignment.Center,
            ) {
                Canvas(Modifier.size(PaperDims.glyphWidth, PaperDims.glyphHeight)) {
                    val n = when (d) { PaperDensity.LOOSE -> 2; PaperDensity.NORMAL -> 3; PaperDensity.TIGHT -> 5 }
                    val sw = size.height * 0.1f
                    for (i in 0 until n) { val y = sw / 2 + (size.height - sw) * i / (n - 1); drawLine(tint, Offset(0f, y), Offset(size.width, y), sw, StrokeCap.Round) }
                }
            }
        }
    }
}

/** What happens at the end of a page, and its size, in a few words; a tap opens the choice. */
@Composable
internal fun PagesButton(size: PaperSize, open: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors; val long = size == PaperSize.INFINITE
    Row(
        modifier.height(PaperDims.control).clip(Shapes.button).background(c.surface2).soundClick(UiSound.Tool).clickable(onClick = onClick).padding(horizontal = Space.s + Space.xs / 2).semantics { role = Role.Button },
        Arrangement.spacedBy(Space.s), Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(PaperDims.modeIcon)) { pages(long, c.surface, c.ink, small = true) }
        Text(if (long) stringResource(R.string.pages_long) else stringResource(R.string.pages_summary, stringResource(sizeLabel(size))), style = NoteriTheme.type.label.copy(fontWeight = FontWeight.SemiBold),
            color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(NoteriIcons.ChevronDown, null, tint = c.ink2, modifier = Modifier.size(Sizes.checkIcon).rotate(if (open) 180f else 0f))
    }
}

/** "Nối trang" or "Một trang dài", each as a picture of itself. */
@Composable
fun PageModePicker(long: Boolean, onPick: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(Space.m)) {
        ModeCard(false, !long, R.string.pages_joined, R.string.pages_joined_sub, { onPick(false) }, Modifier.weight(1f))
        ModeCard(true, long, R.string.pages_long, R.string.pages_long_sub, { onPick(true) }, Modifier.weight(1f))
    }
}

@Composable
private fun ModeCard(long: Boolean, on: Boolean, title: Int, sub: Int, onClick: () -> Unit, modifier: Modifier) {
    val c = NoteriTheme.colors
    Column(
        modifier.clip(Shapes.button).background(c.surface2).border(Sizes.ring, if (on) c.accent else Color.Transparent, Shapes.button).soundClick(UiSound.Tool).clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { role = Role.RadioButton; selected = on },
    ) {
        Canvas(Modifier.fillMaxWidth().height(PaperDims.modePicture)) { pages(long, c.surface, c.ink, small = false) }
        Column(Modifier.background(c.surface2).fillMaxWidth().padding(Space.s)) {
            Text(stringResource(title), style = NoteriTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.ink, maxLines = 1)
            Text(stringResource(sub), style = NoteriTheme.type.caption, color = c.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Sheets one below the other, or one that runs out of the picture. [small] = the glyph on the button. */
private fun DrawScope.pages(long: Boolean, sheet: Color, ink: Color, small: Boolean) = clipRect {
    val w = if (small) size.width * 0.72f else size.height * 0.92f
    val x = (size.width - w) / 2; val r = CornerRadius(w * 0.07f); val line = w * if (small) 0.12f else 0.022f
    val top = if (small) 0f else size.height * 0.14f; val gap = w * if (small) 0.16f else 0.09f
    val pageH = if (long) size.height * 2 else if (small) size.height * 0.62f else size.height * 0.5f
    var y = top
    repeat(if (long) 1 else 2) {
        if (small) drawRoundRect(ink, Offset(x + line / 2, y + line / 2), Size(w - line, pageH), r, style = Stroke(line)) else {
            drawRoundRect(sheet, Offset(x, y), Size(w, pageH), r); drawRoundRect(ink.copy(alpha = 0.12f), Offset(x, y), Size(w, pageH), r, style = Stroke(line))
            var ly = y + w * 0.14f; var i = 0
            while (ly < minOf(y + pageH - w * 0.06f, size.height)) { drawLine(ink.copy(alpha = 0.34f), Offset(x + w * 0.12f, ly), Offset(x + w * ENDS[i++ % ENDS.size], ly), line * 1.5f, StrokeCap.Round); ly += w * 0.115f }
        }
        y += pageH + gap
    }
}

private val ENDS = floatArrayOf(0.84f, 0.88f, 0.62f, 0.86f, 0.74f)

internal fun sizeLabel(s: PaperSize) = when (s) {
    PaperSize.A4 -> R.string.size_a4
    PaperSize.A5 -> R.string.size_a5
    PaperSize.LETTER -> R.string.size_letter
    PaperSize.SQUARE -> R.string.size_square
    PaperSize.INFINITE -> R.string.pages_long
}

@Composable
internal fun SizeRow(value: PaperSize, onPick: (PaperSize) -> Unit) {
    val c = NoteriTheme.colors
    Row(Modifier.fillMaxWidth().clip(Shapes.button).background(c.surface2).padding(Space.xs)) {
        for (s in PaperSize.entries) if (s != PaperSize.INFINITE) {
            val on = s == value
            Box(Modifier.weight(1f).height(PaperDims.control - Space.s).clip(Shapes.pageThumb).background(if (on) c.surface else c.surface2).soundClick(UiSound.Tool).clickable { onPick(s) }
                .semantics { role = Role.RadioButton; selected = on }, Alignment.Center) {
                Text(stringResource(sizeLabel(s)), style = NoteriTheme.type.label.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium), color = if (on) c.ink else c.ink2, maxLines = 1)
            }
        }
    }
}
