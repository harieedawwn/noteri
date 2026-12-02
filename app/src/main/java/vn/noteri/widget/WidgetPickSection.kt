package vn.noteri.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.today.DateDialog
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Show a search field above the content list from this many items. */
const val PICK_SEARCH_MIN = 20

private val VI_DATE = DateTimeFormatter.ofPattern("EEEE, d/M/yyyy", Locale.forLanguageTag("vi-VN"))

/**
 * The content picker of the widget config (P27): an inline "new countdown" form for the countdown widget (nothing
 * else in the app creates one), a search field for long lists, then the items. [query] filters by title.
 */
fun LazyListScope.pickSection(
    s: ConfigState, query: String, onQuery: (String) -> Unit, onPick: (String) -> Unit,
    onCreateCountdown: ((String, LocalDate) -> Unit)?,
    row: @Composable (PickItem, Boolean, () -> Unit) -> Unit,
) {
    if (s.kind.pick == Pick.COUNTDOWN && onCreateCountdown != null) item(key = "cd-new") { CountdownCreator(onCreateCountdown) }
    if (s.items.size > PICK_SEARCH_MIN) item(key = "search") {
        OutlinedTextField(
            query, onQuery, Modifier.fillMaxWidth(), singleLine = true, shape = Shapes.field,
            placeholder = { Text(stringResource(R.string.widget_pick_search)) },
            leadingIcon = { Icon(NoteriIcons.Search, null, Modifier.size(Sizes.iconSmall)) },
        )
    }
    val q = query.trim()
    val shown = if (q.isEmpty()) s.items else s.items.filter { it.title.contains(q, ignoreCase = true) }
    items(shown, key = { it.id }) { row(it, it.id == s.style.contentId) { onPick(it.id) } }
    if (shown.isEmpty()) item(key = "empty") {
        val msg = when {
            s.items.isNotEmpty() -> R.string.widget_pick_none_found
            s.kind.pick == Pick.COUNTDOWN -> R.string.widget_countdown_empty
            else -> R.string.widget_pick_empty
        }
        Text(stringResource(msg), style = NoteriTheme.type.body, color = NoteriTheme.colors.ink2)
    }
}

/** Collapsed: one "+ Tạo ngày đếm ngược mới" row. Open: name, a date chip (vi-VN) and a create button. */
@Composable
private fun CountdownCreator(onCreate: (String, LocalDate) -> Unit) {
    val c = NoteriTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().plusDays(DEFAULT_DAYS)) }
    var picking by remember { mutableStateOf(false) }
    val hint = stringResource(R.string.widget_countdown_name_hint)
    val fallback = stringResource(R.string.today_countdown_default)
    Column(Modifier.fillMaxWidth().clip(Shapes.card).background(c.surface)) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.heightIn(min = Sizes.touch).padding(horizontal = Space.l),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            Icon(NoteriIcons.Plus, null, tint = c.accent, modifier = Modifier.size(Sizes.iconSmall))
            Text(stringResource(R.string.widget_countdown_new), style = NoteriTheme.type.body, color = c.accent)
        }
        if (open) Column(Modifier.padding(start = Space.l, end = Space.l, bottom = Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            OutlinedTextField(
                name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, shape = Shapes.field,
                label = { Text(stringResource(R.string.widget_countdown_name)) }, placeholder = { Text(hint) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Row(
                Modifier.fillMaxWidth().clip(Shapes.field).background(c.surface2).clickable { picking = true }
                    .heightIn(min = Sizes.touch).padding(horizontal = Space.l),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                Icon(NoteriIcons.Calendar, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall))
                Text(stringResource(R.string.widget_countdown_date, date.format(VI_DATE)), style = NoteriTheme.type.body, color = c.ink)
            }
            Button({ onCreate(name.trim().ifBlank { fallback }, date); open = false; name = "" }, Modifier.fillMaxWidth(), shape = Shapes.button) {
                Text(stringResource(R.string.widget_countdown_create))
            }
        }
    }
    if (picking) DateDialog(date, { date = it; picking = false }, { picking = false })
}

private const val DEFAULT_DAYS = 7L
