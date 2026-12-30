package vn.noteri.feature.links

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.data.library.searchDocs
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.library.displayTitle

/** What the link sheet needs from the open note. */
class LinkOps(
    /** Every note that can be linked to, newest first, without the open one. */
    val notes: suspend () -> List<Doc> = { emptyList() },
    /** Notes that link here. */
    val backlinks: suspend () -> List<Doc> = { emptyList() },
    val onOpen: (String) -> Unit = {},
    /** Notebooks: puts the label at ([x],[y]) of [page]. */
    val onInsert: (page: Int, x: Float, y: Float, doc: Doc, title: String) -> Unit = { _, _, _, _, _ -> },
)

/** "Liên kết ghi chú": tap a note and its label is on the page. Notes that already link here are listed first, to jump back. */
@Composable
fun LinkSheet(ops: LinkOps, onPick: (Doc, String) -> Unit, onDismiss: () -> Unit) {
    val notes by produceState<List<Doc>?>(null) { value = ops.notes() }
    val back by produceState(emptyList<Doc>()) { value = ops.backlinks() }
    NoteriSheet(onDismiss, stringResource(R.string.link_title)) { LinkSheetContent(notes, back, ops.onOpen, onPick) }
}

@Composable
fun LinkSheetContent(notes: List<Doc>?, back: List<Doc>, onOpen: (String) -> Unit, onPick: (Doc, String) -> Unit) {
    val c = NoteriTheme.colors
    var query by remember { mutableStateOf("") }
    val shown = remember(notes, query) { (if (query.isBlank()) notes.orEmpty() else searchDocs(notes.orEmpty(), query)).take(MAX_ROWS) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        if (back.isNotEmpty() && query.isBlank()) {
            Label(stringResource(R.string.link_back))
            back.take(MAX_BACK).forEach { d -> NoteRow(d, NoteriIcons.Back, onClick = { onOpen(d.id) }) }
            Label(stringResource(R.string.link_insert))
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clip(Shapes.field).background(c.surface2).padding(horizontal = Space.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(NoteriIcons.Search, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall))
            Box(Modifier.weight(1f).padding(start = Space.s), Alignment.CenterStart) {
                if (query.isEmpty()) Text(stringResource(R.string.link_search), style = NoteriTheme.type.body, color = c.ink2, maxLines = 1)
                BasicTextField(query, { query = it }, singleLine = true, textStyle = NoteriTheme.type.body.copy(color = c.ink), cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(), modifier = Modifier.fillMaxWidth())
            }
        }
        shown.forEach { d -> val title = displayTitle(d); NoteRow(d, kindIcon(d.kind), onClick = { onPick(d, title) }) }
        if (notes != null && shown.isEmpty()) Text(stringResource(if (query.isBlank()) R.string.link_none else R.string.link_not_found),
            style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(vertical = Space.m))
    }
}

@Composable
private fun Label(text: String) =
    Text(text, style = NoteriTheme.type.caption, color = NoteriTheme.colors.ink2, modifier = Modifier.padding(top = Space.s))

@Composable
private fun NoteRow(doc: Doc, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clip(Shapes.field).clickable(role = Role.Button, onClick = onClick).padding(horizontal = Space.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(Sizes.icon))
        Text(displayTitle(doc), style = NoteriTheme.type.body, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

private fun kindIcon(k: DocKind) = when (k) {
    DocKind.PDF -> NoteriIcons.File
    DocKind.TEXT -> NoteriIcons.Text
    else -> NoteriIcons.Book
}

private const val MAX_ROWS = 30
private const val MAX_BACK = 6
