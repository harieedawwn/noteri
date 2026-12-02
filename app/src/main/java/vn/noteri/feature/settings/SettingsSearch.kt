package vn.noteri.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.sound.UiSound
import vn.noteri.core.sound.soundClick

/** Search over every settings row: type a word, tap a result, land on its page with the row flashing. */
@Composable
fun SettingsSearch(query: String, onQuery: (String) -> Unit, onPick: (SettingsEntry) -> Unit) {
    val c = NoteriTheme.colors
    val focus = androidx.compose.runtime.remember { FocusRequester() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.searchField).clip(Shapes.field).background(c.surface).padding(horizontal = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(NoteriIcons.Search, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall))
        Box(Modifier.weight(1f).padding(start = Space.s), Alignment.CenterStart) {
            if (query.isEmpty()) Text(stringResource(R.string.settings_search_hint), style = NoteriTheme.type.body, color = c.ink2, maxLines = 1)
            BasicTextField(
                query, onQuery, singleLine = true, textStyle = NoteriTheme.type.body.copy(color = c.ink), cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
    }
    val hits = SettingsIndex.search(query, { ctx.getString(it.title) }, { ctx.getString(it.title) })
    if (query.isNotBlank() && hits.isEmpty()) {
        Text(stringResource(R.string.settings_search_none), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(top = Space.l, start = Space.s))
    }
    if (hits.isNotEmpty()) Column(Modifier.padding(top = Space.l).fillMaxWidth().clip(Shapes.card).background(c.surface)) {
        hits.forEach { e ->
            Column(Modifier.fillMaxWidth().soundClick(UiSound.Tap).clickable { onPick(e) }.heightIn(min = Sizes.touch + Space.m).padding(horizontal = Space.l, vertical = Space.s)) {
                Text(stringResource(e.title), style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(e.page.title), style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1)
            }
        }
    }
}
