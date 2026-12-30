package vn.noteri.feature.library

import vn.noteri.core.design.components.bleed
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.design.FolderColors
import vn.noteri.core.design.FolderIcons
import vn.noteri.core.design.IconGroup
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.FilterChips

@get:StringRes
private val IconGroup.title: Int get() = when (this) {
    IconGroup.MATH -> R.string.icons_math; IconGroup.SCIENCE -> R.string.icons_science; IconGroup.LANGUAGE -> R.string.icons_language
    IconGroup.SOCIAL -> R.string.icons_social; IconGroup.TECH -> R.string.icons_tech; IconGroup.ART -> R.string.icons_art
    IconGroup.PAPER -> R.string.icons_paper; IconGroup.EXAM -> R.string.icons_exam; IconGroup.LIFE -> R.string.icons_life
    IconGroup.MARK -> R.string.icons_mark
}

/**
 * Icon chooser for a folder: one group at a time, so the sheet stays short although there are ~95 icons. A folder whose
 * [name] says what it is ("Hoá 12") opens on "Gợi ý". The picked icon takes the folder's colour.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderIconPicker(selected: Int, colorIndex: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier, name: String = "") {
    val c = NoteriTheme.colors
    val fill = FolderColors.of(colorIndex).front
    val hints = remember(name) { FolderIcons.suggest(name) }
    // null = "Gợi ý". Until the user picks a tab: the hints when there are any, else the group of the current icon.
    var tab by remember { mutableStateOf<Pair<IconGroup?, Boolean>>(null to false) }
    val current = remember(selected) { FolderIcons.choices.firstOrNull { it.index == selected }?.group }
    val group = if (tab.second && (tab.first != null || hints.isNotEmpty())) tab.first else if (hints.isNotEmpty()) null else current ?: IconGroup.MATH
    val tabs = buildList<Pair<IconGroup?, String>> {
        if (hints.isNotEmpty()) add(null to stringResource(R.string.icons_hint))
        for (g in IconGroup.entries) add(g to stringResource(g.title))
    }
    val shown = if (group == null) hints else remember(group) { FolderIcons.choices.filter { it.group == group } }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.m)) {
        FilterChips(tabs, group, { tab = it to true }, Modifier.bleed(Space.screen))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            PickChip(selected == 0, onPick = { onPick(0) }, fill = if (selected == 0) fill else c.surface2, ring = fill, gap = c.bg, label = stringResource(R.string.icon_none)) {
                val tint = if (selected == 0) Color.White else c.ink2
                androidx.compose.foundation.layout.Box(Modifier.size(Sizes.iconSmall).drawBehind {
                    // "None": a single diagonal stroke, the usual no-icon mark.
                    drawLine(tint, Offset(size.width * 0.2f, size.height * 0.8f), Offset(size.width * 0.8f, size.height * 0.2f), Sizes.ring.toPx(), StrokeCap.Round)
                })
            }
            for (i in shown) {
                val on = i.index == selected
                PickChip(on, onPick = { onPick(i.index) }, fill = if (on) fill else c.surface2, ring = fill, gap = c.bg, label = i.label) {
                    Icon(i.vector, null, tint = if (on) Color.White else c.ink, modifier = Modifier.size(Sizes.icon))
                }
            }
        }
    }
}
