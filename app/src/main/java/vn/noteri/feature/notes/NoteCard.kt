package vn.noteri.feature.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.KeyboardCapitalization
import vn.noteri.R
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteDims
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space

/** What the card can do besides typing. */
class NoteOps(
    val onDone: () -> Unit = {}, val onNext: () -> Unit = {}, val onPen: (() -> Unit)? = null, val onExpand: (() -> Unit)? = null,
    /** "Nhắc tôi": makes a to-do out of what the current line says; returns whether it worked. */
    val onRemind: (NoteHint) -> Unit = {},
)

/**
 * The quick note: a card right above the keyboard, ready to type. No name, no paper, no folder to choose; it is saved while you
 * type. A line that names a day or an hour offers a reminder with one tap, and "Ghi tiếp" starts the next note at once.
 */
@Composable
fun NoteCard(s: NoteSession, ops: NoteOps, hint: NoteHint?, reminded: String?, focus: Boolean = true) {
    val scrim = Color.Black.copy(alpha = NoteDims.SCRIM)
    Box(
        Modifier.fillMaxSize().background(scrim).clickable(remember { MutableInteractionSource() }, null, onClick = ops.onDone).statusBarsPadding().imePadding().navigationBarsPadding(),
        contentAlignment = Alignment.BottomCenter,
    ) { NoteCardBody(s, ops, hint, reminded, focus) }
}

@Composable
fun NoteCardBody(s: NoteSession, ops: NoteOps, hint: NoteHint?, reminded: String?, focus: Boolean = true) {
    val paper = PaperColors.all[s.color.coerceIn(0, PaperColors.all.lastIndex)]
    val ink = if (PaperColors.isDark(s.color)) Color.White else InkColors.all[0]
    val soft = ink.copy(alpha = NoteDims.SOFT)
    val asker = remember { FocusRequester() }
    if (focus) LaunchedEffect(s.id == null) { runCatching { asker.requestFocus() } }
    Column(
        Modifier.padding(Space.m).widthIn(max = Sizes.sheetMaxWidth).fillMaxWidth().clip(Shapes.sheetFloating).background(paper)
            .clickable(remember { MutableInteractionSource() }, null) { runCatching { asker.requestFocus() } }.padding(Space.m),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PaperColors.all.forEachIndexed { i, col ->
                val name = stringResource(R.string.note_color, i + 1)
                Box(Modifier.size(NoteDims.dotTouch).clip(CircleShape).clickable(role = Role.RadioButton) { s.paint(i) }.semantics { contentDescription = name }, Alignment.Center) {
                    Box(Modifier.size(NoteDims.dot).clip(CircleShape).background(col).border(if (i == s.color) Sizes.ring else Sizes.hairline, if (i == s.color) ink else soft, CircleShape))
                }
            }
            Box(Modifier.weight(1f))
            ops.onExpand?.let { Tool(NoteriIcons.TextDoc, stringResource(R.string.note_expand), ink, it) }
            ops.onPen?.let { Tool(NoteriIcons.Pen, stringResource(R.string.note_pen), ink, it) }
        }
        NoteField(s, ink, soft, asker)
        if (hint != null || reminded != null) RemindChip(hint, reminded, ink, paper) { hint?.let(ops.onRemind) }
        Row(Modifier.fillMaxWidth().padding(top = Space.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            Tool(NoteriIcons.CheckBox, stringResource(R.string.note_checklist), ink) { s.replace(NoteText.boxes(s.value)) }
            Box(Modifier.weight(1f))
            if (s.value.text.isNotBlank()) Pill(stringResource(R.string.note_next), ink, Color.Transparent, soft, ops.onNext)
            Pill(stringResource(R.string.capture_done), paper, ink, null, ops.onDone)
        }
    }
}

@Composable
private fun NoteField(s: NoteSession, ink: Color, soft: Color, asker: FocusRequester) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Box(Modifier.fillMaxWidth().heightIn(min = NoteDims.fieldMin, max = NoteDims.fieldMax).verticalScroll(rememberScrollState()).padding(horizontal = Space.s, vertical = Space.s)) {
        if (s.value.text.isEmpty()) Text(stringResource(R.string.note_hint), style = NoteriTheme.type.headline, color = soft)
        BasicTextField(
            s.value, s::type, textStyle = NoteriTheme.type.headline.copy(color = ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), cursorBrush = SolidColor(ink),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), onTextLayout = { layout = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = NoteDims.fieldMin).focusRequester(asker).pointerInput(s) {
                // A tap on a box ticks it and never reaches the field, so the cursor and the keyboard stay where they are.
                awaitEachGesture {
                    val d = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val at = layout?.boxAt(s.value.text, d.position.x, d.position.y, NoteDims.boxTouch.toPx()) ?: return@awaitEachGesture
                    d.consume()
                    val up = waitForUpOrCancellation(PointerEventPass.Initial)
                    if (up != null) { up.consume(); s.replace(NoteText.toggleField(s.value, at)) }
                }
            },
        )
    }
}

/** The box character under ([x],[y]), or null. */
private fun TextLayoutResult.boxAt(text: String, x: Float, y: Float, reach: Float): Int? {
    if (x > reach || text.isEmpty() || y > size.height) return null
    val at = getLineStart(getLineForVerticalPosition(y))
    val c = text.getOrNull(at)
    return at.takeIf { c == NoteText.OPEN || c == NoteText.DONE }
}

@Composable
private fun RemindChip(hint: NoteHint?, reminded: String?, ink: Color, paper: Color, onClick: () -> Unit) {
    val fill = if (hint != null) ink else ink.copy(alpha = NoteDims.CHIP)
    val on = if (hint != null) paper else ink
    Row(
        Modifier.padding(horizontal = Space.xs, vertical = Space.xs).heightIn(min = Sizes.touchMin).clip(Shapes.capsule).background(fill)
            .clickable(enabled = hint != null, role = Role.Button, onClick = onClick).padding(horizontal = Space.m),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Icon(if (hint != null) NoteriIcons.Bell else NoteriIcons.Check, null, tint = on, modifier = Modifier.size(Sizes.iconSmall))
        Text(if (hint != null) stringResource(R.string.note_remind, hint.whenText()) else reminded.orEmpty(), style = NoteriTheme.type.label, color = on, maxLines = 1)
    }
}

@Composable
private fun Tool(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) =
    Box(Modifier.size(Sizes.touchMin).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }, Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(Sizes.icon))
    }

@Composable
private fun Pill(text: String, color: Color, fill: Color, edge: Color?, onClick: () -> Unit) = Box(
    Modifier.heightIn(min = Sizes.touchMin).clip(Shapes.capsule).background(fill).then(if (edge != null) Modifier.border(Sizes.hairline, edge, Shapes.capsule) else Modifier)
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = Space.l), Alignment.Center,
) { Text(text, style = NoteriTheme.type.label, color = color, maxLines = 1) }
