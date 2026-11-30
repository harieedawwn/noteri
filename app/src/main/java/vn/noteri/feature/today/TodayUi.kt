package vn.noteri.feature.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import java.time.LocalDate
import java.time.ZoneOffset

/** White card with a title row; [trailing] sits at the end of the header (e.g. a "+" action). */
@Composable
fun CardFrame(title: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    val c = NoteriTheme.colors
    Column(modifier.fillMaxWidth().background(c.surface, Shapes.card).padding(Space.l)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = NoteriTheme.type.headline, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            trailing()
        }
        Box(Modifier.padding(top = Space.s)) { content() }
    }
}

/** Plain text link-style button with a 44dp touch height. */
@Composable
fun TextAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false) {
    val c = NoteriTheme.colors
    Text(
        label, style = NoteriTheme.type.label, color = if (danger) c.danger else c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.heightIn(min = Sizes.touchMin).clickable(onClick = onClick).semantics { role = Role.Button }
            .padding(horizontal = Space.s).wrapCenter(),
    )
}

private fun Modifier.wrapCenter() = this.then(Modifier.padding(vertical = Space.m))

/** Single- or multi-line text input on a soft field background. */
@Composable
fun TodayField(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier,
    singleLine: Boolean = true, onDone: (() -> Unit)? = null, textColor: Color = NoteriTheme.colors.ink,
    style: TextStyle = NoteriTheme.type.body, background: Color = NoteriTheme.colors.surface2,
) {
    val c = NoteriTheme.colors
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = singleLine, textStyle = style.copy(color = textColor),
        cursorBrush = SolidColor(c.accent),
        keyboardOptions = KeyboardOptions(imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone?.invoke() }),
        modifier = modifier.fillMaxWidth().background(background, Shapes.field),
        decorationBox = { inner ->
            Box(Modifier.heightIn(min = Sizes.searchField).padding(horizontal = Space.m, vertical = Space.s), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(hint, style = style, color = c.ink2)
                inner()
            }
        },
    )
}

/** Selectable pill used for reminder offsets, durations and calendars. */
@Composable
fun Pill(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Text(
        label, style = NoteriTheme.type.label, color = if (selected) c.onAccent else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.heightIn(min = Sizes.touchMin).background(if (selected) c.accent else c.surface2, Shapes.capsule)
            .border(Sizes.hairline, c.line, Shapes.capsule).clickable(onClick = onClick).semantics { role = Role.RadioButton }
            .padding(horizontal = Space.l, vertical = Space.m),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initial: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initial / 60, initial % 60, is24Hour = true)
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.today_pick_time)) },
        confirmButton = { TextAction(stringResource(R.string.today_ok), { onPick(state.hour * 60 + state.minute) }) },
        dismissButton = { TextAction(stringResource(R.string.cancel), onDismiss) },
    ) { TimePicker(state) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextAction(stringResource(R.string.today_ok), {
                state.selectedDateMillis?.let { onPick(java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: onDismiss()
            })
        },
        dismissButton = { TextAction(stringResource(R.string.cancel), onDismiss) },
    ) { DatePicker(state) }
}
