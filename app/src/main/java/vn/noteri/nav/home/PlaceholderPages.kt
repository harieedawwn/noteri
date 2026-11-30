package vn.noteri.nav.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.LargeTitleScaffold
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Library tab placeholder until P03: search field + empty state + filler cards so scroll/collapse can be tested. */
@Composable
fun LibraryPlaceholder(onSettings: () -> Unit, onSearch: () -> Unit, cardCount: Int = PLACEHOLDER_CARDS) {
    val c = NoteriTheme.colors
    LargeTitleScaffold(title = stringResource(R.string.tab_library), onGear = onSettings, bottomPadding = Sizes.tabBarHeight + Space.xxxl) {
        item(key = "search") {
            Row(
                Modifier.fillMaxWidth().height(Sizes.searchField).background(c.surface2, Shapes.field)
                    .clickable(onClick = onSearch).padding(horizontal = Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(NoteriIcons.Search, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall))
                Text(stringResource(R.string.search_hint), style = NoteriTheme.type.body, color = c.ink2,
                    modifier = Modifier.padding(start = Space.s))
            }
        }
        item(key = "empty") {
            Text(stringResource(R.string.library_empty), style = NoteriTheme.type.body, color = c.ink2,
                modifier = Modifier.padding(vertical = Space.l))
        }
        items(List(cardCount) { it }, key = { it }) { Box(Modifier.padding(bottom = Space.m).fillMaxWidth().height(Sizes.placeholderCard).background(c.surface, Shapes.card)) }
    }
}

/** Today tab placeholder until P05. */
@Composable
fun TodayPlaceholder(onSettings: () -> Unit, cardCount: Int = PLACEHOLDER_CARDS) {
    val c = NoteriTheme.colors
    val date = remember(Unit) { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d 'tháng' M", VI)) }
    LargeTitleScaffold(title = stringResource(R.string.tab_today), subtitle = date, onGear = onSettings, bottomPadding = Sizes.tabBarHeight + Space.xxxl) {
        item(key = "empty") {
            Text(stringResource(R.string.today_empty), style = NoteriTheme.type.body, color = c.ink2,
                modifier = Modifier.padding(vertical = Space.l))
        }
        items(List(cardCount) { it }, key = { it }) { Box(Modifier.padding(bottom = Space.m).fillMaxWidth().height(Sizes.placeholderCard).background(c.surface, Shapes.card)) }
    }
}

private val VI = Locale.forLanguageTag("vi-VN")
private const val PLACEHOLDER_CARDS = 12
