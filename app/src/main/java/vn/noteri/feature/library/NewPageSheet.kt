package vn.noteri.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.PaperDims
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.model.Doc
import vn.noteri.core.model.Paper

/** "Trang vở": the notebook as it will be, its name on it, and one button. Starts with the paper used last. */
@Composable
fun NewPageSheet(start: Paper, onCreate: (Paper, String) -> Unit, onDismiss: () -> Unit) =
    NoteriSheet(onDismiss, roomy = true) { NewPageBody(start, onCreate) }

/** Sheet content, separate so screenshot tests can render it without a window-level bottom sheet. */
@Composable
fun NewPageBody(start: Paper, onCreate: (Paper, String) -> Unit, initialName: String = "") {
    var paper by remember { mutableStateOf(start) }
    var name by rememberSaveable { mutableStateOf(initialName) }
    PaperStudio(paper, { paper = it }, showSize = true, title = name.trim(), name = { NameField(name) { name = it } }) {
        SetupButton(R.string.create_confirm) { onCreate(paper, name.trim()) }
    }
}

/** "Đổi giấy" of a note that exists. */
@Composable
fun ChangePaperSheet(doc: Doc, onSave: (Paper) -> Unit, onDismiss: () -> Unit) = NoteriSheet(onDismiss, roomy = true) { ChangePaperBody(doc, onSave) }

@Composable
fun ChangePaperBody(doc: Doc, onSave: (Paper) -> Unit) {
    var paper by remember(doc.id) { mutableStateOf(doc.paper) }
    PaperStudio(paper, { paper = it }, showSize = false, title = doc.title, name = {
        Text(displayTitle(doc), style = NoteriTheme.type.title, color = NoteriTheme.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = Space.s))
    }) { SetupButton(R.string.save) { onSave(paper) } }
}

@Composable
private fun SetupButton(label: Int, onClick: () -> Unit) =
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = PaperDims.button), shape = Shapes.button) { Text(stringResource(label), style = NoteriTheme.type.headline) }

/** The sheet's heading is the name itself: type over it, or leave it. */
@Composable
private fun NameField(value: String, onChange: (String) -> Unit) {
    val c = NoteriTheme.colors; val hint = stringResource(R.string.page_name_hint); val focus = LocalFocusManager.current
    Row(Modifier.fillMaxWidth().height(Sizes.touch), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value, onChange, Modifier.weight(1f).semantics { contentDescription = hint }, singleLine = true, textStyle = NoteriTheme.type.title.copy(color = c.ink), cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        ) { field -> Box(contentAlignment = Alignment.CenterStart) { if (value.isEmpty()) Text(hint, style = NoteriTheme.type.title, color = c.ink2, maxLines = 1); field() } }
        Icon(NoteriIcons.Edit, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall))
    }
}
