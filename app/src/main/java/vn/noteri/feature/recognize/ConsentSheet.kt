package vn.noteri.feature.recognize

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet

/** Asks once before the ~20 MB model is downloaded: the sheet says what is read, where, and the only network use. */
@Composable
fun RecognizeConsentSheet(onAgree: () -> Unit, onLater: () -> Unit) {
    NoteriSheet(onLater, stringResource(R.string.recog_title)) { RecognizeConsentBody(onAgree, onLater) }
}

/** The sheet's content, separate so screenshot tests can draw it without a modal window. */
@Composable
fun RecognizeConsentBody(onAgree: () -> Unit, onLater: () -> Unit) {
    val c = NoteriTheme.colors
    Column {
        Text(stringResource(R.string.recog_what), style = NoteriTheme.type.body, color = c.ink)
        Text(stringResource(R.string.recog_where), style = NoteriTheme.type.body, color = c.ink, modifier = Modifier.padding(top = Space.m))
        Text(stringResource(R.string.recog_network), style = NoteriTheme.type.caption, color = c.ink2, modifier = Modifier.padding(top = Space.m))
        Button(
            onClick = onAgree, shape = Shapes.button, modifier = Modifier.fillMaxWidth().padding(top = Space.xl).heightIn(min = Sizes.touch),
            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
        ) { Text(stringResource(R.string.recog_agree), style = NoteriTheme.type.headline) }
        TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.touch)) {
            Text(stringResource(R.string.recog_later), color = c.ink2)
        }
    }
}
