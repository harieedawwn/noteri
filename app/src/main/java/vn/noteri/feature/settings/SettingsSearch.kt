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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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

/** The page's sign in lists and search results. */
val SettingsPage.icon: ImageVector get() = when (this) {
    SettingsPage.Root -> NoteriIcons.Gear; SettingsPage.Look -> NoteriIcons.Palette; SettingsPage.Library -> NoteriIcons.Library
    SettingsPage.Write -> NoteriIcons.Pen; SettingsPage.Gestures -> NoteriIcons.Shapes; SettingsPage.Today -> NoteriIcons.Calendar
    SettingsPage.Sound -> NoteriIcons.Bell; SettingsPage.Widget -> NoteriIcons.Grid4; SettingsPage.Backup -> NoteriIcons.Archive
    SettingsPage.App -> NoteriIcons.Info
}

/** The resting search field on top of the settings home. */
@Composable
fun SettingsSearchField(onOpen: () -> Unit) {
    val c = NoteriTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clip(Shapes.field).background(c.surface).clickable(role = Role.Button, onClick = onOpen).padding(horizontal = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(NoteriIcons.Search, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall))
        Text(stringResource(R.string.settings_search_hint), style = NoteriTheme.type.body, color = c.ink2, maxLines = 1, modifier = Modifier.padding(start = Space.s))
    }
}

/**
 * Search over every settings row, by its name or by the words people use for it. Nothing typed, or nothing found:
 * "Bạn đang tìm?" offers the likely rows, so the screen is never a dead end.
 */
@Composable
fun SettingsSearch(query: String, onQuery: (String) -> Unit, autoFocus: Boolean = true, onPick: (SettingsEntry) -> Unit) {
    val c = NoteriTheme.colors
    val focus = remember { FocusRequester() }
    val ctx = LocalContext.current
    if (autoFocus) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val hits = remember(query) { SettingsIndex.search(query, { ctx.getString(it.title) }, { ctx.getString(it.title) }) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clip(Shapes.field).background(c.surface).padding(start = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(NoteriIcons.Search, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall))
        Box(Modifier.weight(1f).padding(start = Space.s), Alignment.CenterStart) {
            if (query.isEmpty()) Text(stringResource(R.string.settings_search_hint), style = NoteriTheme.type.body, color = c.ink2, maxLines = 1)
            BasicTextField(
                query, onQuery, singleLine = true, textStyle = NoteriTheme.type.body.copy(color = c.ink), cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { hits.firstOrNull()?.let(onPick) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (query.isNotEmpty()) {
            val clear = stringResource(R.string.search_clear)
            Box(Modifier.size(Sizes.touch).clickable(role = Role.Button) { onQuery("") }.semantics { contentDescription = clear }, Alignment.Center) {
                Icon(NoteriIcons.Close, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall))
            }
        }
    }
    when {
        query.isBlank() -> LookingFor(SettingsIndex.common, onPick)
        hits.isNotEmpty() -> EntryList(hits, onPick, Modifier.padding(top = Space.l))
        else -> {
            val near = remember(query) { SettingsIndex.nearest(query, { ctx.getString(it.title) }, { ctx.getString(it.title) }) }
            Text(stringResource(R.string.settings_search_none), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(top = Space.l, start = Space.s))
            LookingFor(near.ifEmpty { SettingsIndex.common }, onPick)
        }
    }
}

/** "Bạn đang tìm?": likely rows, one tap away. Also closes every settings page. */
@Composable
fun LookingFor(entries: List<SettingsEntry>, onPick: (SettingsEntry) -> Unit) {
    if (entries.isEmpty()) return
    Text(stringResource(R.string.settings_looking_for), style = NoteriTheme.type.headline, color = NoteriTheme.colors.ink,
        modifier = Modifier.padding(top = Space.xl, start = Space.s, bottom = Space.s).semantics { heading() })
    EntryList(entries, onPick)
}

@Composable
private fun EntryList(entries: List<SettingsEntry>, onPick: (SettingsEntry) -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Column(modifier.fillMaxWidth().clip(Shapes.card).background(c.surface)) {
        entries.forEach { e ->
            Row(
                Modifier.fillMaxWidth().soundClick(UiSound.Tap).clickable { onPick(e) }.heightIn(min = Sizes.touch + Space.m).padding(horizontal = Space.l, vertical = Space.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(e.page.icon, null, tint = c.accent, modifier = Modifier.size(Sizes.iconSmall))
                Column(Modifier.weight(1f).padding(start = Space.m)) {
                    Text(stringResource(e.title), style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(e.page.title), style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1)
                }
            }
        }
    }
}
