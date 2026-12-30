package vn.noteri.feature.editor.ui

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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.ToolIcons
import vn.noteri.core.design.components.IconTap
import vn.noteri.feature.editor.ContentsEntry

/** What the contents can do: mark or unmark a page, and name it. */
class ContentsOps(val onToggle: (Int) -> Unit = {}, val onRename: (Int, String) -> Unit = { _, _ -> })

/**
 * "Mục lục": one row to mark the page being read (tap the ribbon, or just type its name), then every marked page.
 * Naming a page marks it, so there is nothing to set up first.
 */
@Composable
fun PageContents(entries: List<ContentsEntry>, current: Int, ops: ContentsOps, onPick: (Int) -> Unit) {
    val c = NoteriTheme.colors
    val here = entries.firstOrNull { it.page == current }
    Column(Modifier.padding(top = Space.l)) {
        Text(stringResource(R.string.contents), style = NoteriTheme.type.headline, color = c.ink, modifier = Modifier.padding(bottom = Space.s))
        NameRow(current, here, ops)
        entries.forEach { e ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clip(Shapes.field).clickable(role = Role.Button) { onPick(e.page) }.padding(horizontal = Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val named = e.title.isNotEmpty()
                Text(if (named) e.title else stringResource(R.string.editor_page_n, e.page + 1), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    style = NoteriTheme.type.body.copy(fontWeight = if (e.page == current) FontWeight.SemiBold else FontWeight.Normal), color = if (e.page == current) c.accent else c.ink)
                Text("${e.page + 1}", style = NoteriTheme.type.label.copy(fontFeatureSettings = "tnum"), color = c.ink2, modifier = Modifier.padding(start = Space.m))
            }
        }
    }
}

@Composable
private fun NameRow(page: Int, here: ContentsEntry?, ops: ContentsOps) {
    val c = NoteriTheme.colors
    val saved = here?.title.orEmpty()
    val draft = remember(page, here == null, saved) { mutableStateOf(saved) }
    var text by draft
    val focus = LocalFocusManager.current
    fun commit() { val t = draft.value.trim(); if (t != saved) ops.onRename(page, t) }
    // Closing the sheet or going to another page keeps a name that was typed but not confirmed.
    DisposableEffect(draft) { onDispose { commit() } }
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clip(Shapes.field).background(c.surface2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTap(if (here != null) ToolIcons.Bookmark else NoteriIcons.Bookmark, stringResource(if (here != null) R.string.mark_off else R.string.mark_on),
            { if (here != null) text = saved; ops.onToggle(page) }, tint = if (here != null) c.accent else c.ink2)
        Box(Modifier.weight(1f).padding(end = Space.m), Alignment.CenterStart) {
            if (text.isEmpty()) Text(stringResource(R.string.contents_name_hint, page + 1), style = NoteriTheme.type.body, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(text, { text = it.take(MAX_NAME) }, singleLine = true, textStyle = NoteriTheme.type.body.copy(color = c.ink), cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commit(); focus.clearFocus() }), modifier = Modifier.fillMaxWidth())
        }
    }
}

private const val MAX_NAME = 80
