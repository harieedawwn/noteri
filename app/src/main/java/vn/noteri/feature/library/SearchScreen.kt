package vn.noteri.feature.library

import vn.noteri.core.design.horizontalSafeArea
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import vn.noteri.feature.recognize.TextHit
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import vn.noteri.R
import vn.noteri.core.data.library.searchDocs
import vn.noteri.core.data.library.searchFolders
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.Desk
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.deskField
import vn.noteri.core.design.deskFill
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space

/** "Tìm trong ghi chú": titles and folder names, diacritic-insensitive. Typed text in notes joins after P04/P07. */
@Composable
fun SearchScreen(data: LibraryData, columns: Int, onBack: () -> Unit, actions: LibraryActions, hw: HandwritingSearch = HandwritingSearch.Off) {
    val c = NoteriTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val folders = remember(data.folders, query) { searchFolders(data.folders, query) }
    val docs = remember(data.docs, query) { searchDocs(data.docs, query) }
    val hits by produceState(emptyList<TextHit>(), query, hw.enabled) {
        value = if (!hw.enabled || query.isBlank()) emptyList() else { kotlinx.coroutines.delay(180); hw.search(query) }
    }
    val textHits by produceState(emptyList<TextHit>(), query, hw) {
        value = if (query.isBlank()) emptyList() else { kotlinx.coroutines.delay(180); hw.searchTexts(query) }
    }
    val textRows = remember(textHits, data.docs) { hitDocs(textHits, data.docs) }
    val hitRows = remember(hits, data.docs) { hitDocs(hits, data.docs) }
    val folderPockets = remember(folders) { folders.map { folderUiFor(data, it) } }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Desk(Modifier.fillMaxSize(), inner = Modifier.horizontalSafeArea()) {
        LazyVerticalStaggeredGrid(
            columns = vn.noteri.core.design.AdaptiveCells(columns), modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Space.screen, end = Space.screen, top = top + Sizes.topBar + Space.s, bottom = Space.xxxl),
            horizontalArrangement = Arrangement.spacedBy(Space.gridH), verticalItemSpacing = Space.gridV,
        ) {
            if (query.isBlank()) {
                full("prompt") { Text(stringResource(if (hw.enabled) R.string.search_prompt_hw else R.string.search_prompt), style = NoteriTheme.type.body, color = c.ink2) }
                if (hw.canOffer) full("offer") { HandwritingOfferRow(hw.onOffer, Modifier.padding(top = Space.m)) }
            } else if (folders.isEmpty() && docs.isEmpty() && hitRows.isEmpty() && textRows.isEmpty()) {
                full("none") { Text(stringResource(R.string.search_empty, query.trim()), style = NoteriTheme.type.body, color = c.ink2) }
            }
            if (folders.isNotEmpty()) {
                full("h-folders") { SectionHeading(stringResource(R.string.search_folders), null) }
                items(folderPockets, key = { "f-" + it.folder.id }) { f ->
                    FolderCell(f, { actions.onOpenFolder(f.folder.id) }, onLongClick = { actions.onMenu(Target.OfFolder(f.folder)) })
                }
            }
            if (docs.isNotEmpty()) {
                full("h-docs") { SectionHeading(stringResource(R.string.search_notes), null) }
                docItems(docs, actions)
            }
            if (textRows.isNotEmpty()) {
                full("h-text") { SectionHeading(stringResource(R.string.search_texts), null) }
                items(textRows, key = { "tx-" + it.first.id }, span = { StaggeredGridItemSpan.FullLine }) { (doc, hit) ->
                    HandwritingHitRow(doc, hit, { hw.onOpenPage(doc.id, 0) }, page = false)
                }
            }
            if (hitRows.isNotEmpty()) {
                full("h-hw") { SectionHeading(stringResource(R.string.search_handwriting), null) }
                items(hitRows, key = { "hw-" + it.first.id + "-" + it.second.pageIndex }, span = { StaggeredGridItemSpan.FullLine }) { (doc, hit) ->
                    HandwritingHitRow(doc, hit, { hw.onOpenPage(doc.id, hit.pageIndex) })
                }
            }
        }
        // Search bar floats over the results.
        Row(
            Modifier.fillMaxWidth().deskFill().padding(top = top).height(Sizes.topBar + Space.s).padding(horizontal = Space.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(Sizes.touch).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(NoteriIcons.Back, stringResource(R.string.back), tint = c.ink, modifier = Modifier.size(Sizes.icon))
            }
            Row(
                Modifier.weight(1f).height(Sizes.searchField).background(deskField(), Shapes.field).padding(horizontal = Space.m),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(NoteriIcons.Search, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall))
                Box(Modifier.weight(1f).padding(start = Space.s)) {
                    if (query.isEmpty()) Text(stringResource(R.string.search_hint), style = NoteriTheme.type.body, color = c.ink2)
                    BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = NoteriTheme.type.body.copy(color = c.ink), cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
            }
        }
    }
}
