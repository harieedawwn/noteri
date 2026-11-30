package vn.noteri.feature.today.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import vn.noteri.R
import vn.noteri.core.data.today.TodayCard
import vn.noteri.core.design.LightColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space

/** Lined pale-yellow paper (paper stays yellow in dark mode); tap to type, saved 600ms after the last keystroke. */
@Composable
fun QuickNoteCard(card: TodayCard, env: CardEnv) {
    val ink = LightColors.ink
    var text by remember(card.id) { mutableStateOf(card.text) }
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(text) { if (text != card.text) { delay(SAVE_DELAY_MS); env.vm.updateCard(card.copy(text = text)) } }
    val open = LocalOpenDoc.current
    val style = NoteriTheme.type.body.copy(color = ink)
    val lineH = with(androidx.compose.ui.platform.LocalDensity.current) { style.lineHeight.toDp() }
    Box(
        Modifier.fillMaxWidth().heightIn(min = Sizes.cardMinHeight).clip(Shapes.card).clickable { editing = true },
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(PaperColors.yellow)
            var y = lineH.toPx() + Space.l.toPx()
            while (y < size.height) { drawLine(PaperColors.lineInk, Offset(0f, y), Offset(size.width, y), Sizes.hairline.toPx()); y += lineH.toPx() }
        }
        Box(Modifier.align(Alignment.BottomEnd).clickable { env.vm.openHandwriting(card, open) }.padding(Space.m)) {
            Text(stringResource(R.string.today_quick_note_write), style = NoteriTheme.type.caption, color = ink.copy(alpha = 0.7f))
        }
        Box(Modifier.padding(start = Space.l, top = Space.l, end = Space.l, bottom = Sizes.touchMin)) {
            if (editing) BasicTextField(text, { text = it }, textStyle = style, cursorBrush = SolidColor(ink), modifier = Modifier.fillMaxWidth())
            else Text(text.ifEmpty { stringResource(R.string.today_quick_note_hint) }, style = style, color = if (text.isEmpty()) ink.copy(alpha = 0.5f) else ink)
        }
    }
}

private const val SAVE_DELAY_MS = 600L
