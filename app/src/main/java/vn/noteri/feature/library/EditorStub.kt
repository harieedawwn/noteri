package vn.noteri.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.IconTapBack
import vn.noteri.core.design.components.PaperPreview

/** Placeholder editor until P04: the page full size, sharing bounds `doc-<id>` with the library cell. P04 replaces it. */
@Composable
fun EditorStub(vm: LibraryViewModel, docId: String, onBack: () -> Unit) {
    val data by vm.data.collectAsState()
    val doc = data.docs.firstOrNull { it.id == docId }
    LaunchedEffect(docId) { vm.opened(docId) }
    Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg)) {
        if (doc != null) {
            Box(Modifier.align(Alignment.Center).padding(horizontal = Space.screen).docBounds(docId)) {
                PaperPreview(doc.paper, Modifier.fillMaxWidth())
            }
        }
        IconTapBack(onBack, Modifier.align(Alignment.TopStart).padding(top = Space.xxxl, start = Space.s))
    }
}
