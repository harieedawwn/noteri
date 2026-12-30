package vn.noteri.feature.editor.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperSize
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.library.PaperPicker

/** "Thêm trang giấy khác": the paper picker, for one page that goes in after page [page] (0-based). */
@Composable
fun AddPaperSheet(current: Paper, page: Int, onAdd: (Paper) -> Unit, onDismiss: () -> Unit) {
    // One page is never endless.
    var paper by remember { mutableStateOf(if (current.size == PaperSize.INFINITE) current.copy(size = PaperSize.A4) else current) }
    NoteriSheet(onDismiss, stringResource(R.string.editor_add_paper)) {
        PaperPicker(paper, { paper = it }, showSize = false)
        Button({ onAdd(paper) }, Modifier.fillMaxWidth().padding(top = Space.xl), shape = Shapes.button) {
            Text(stringResource(R.string.editor_add_paper_done, page + 1), style = NoteriTheme.type.headline)
        }
    }
}
