package vn.noteri.feature.text

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.AppContainer
import vn.noteri.R

/** `.md` often arrives without a text type, so the picker also offers files of a generic type; [TextDecode] refuses what is not text. */
private val PICK_TYPES = arrayOf("text/*", "application/octet-stream", "application/markdown", "application/x-markdown")

private fun reason(e: Throwable) = when (e) {
    is NotTextException -> R.string.text_not_text
    is TooLongException -> R.string.text_too_long
    else -> R.string.text_open_failed
}

/** "Mở file": returns the function that opens the picker. The picked file becomes a new document in [parentId]. */
@Composable
fun rememberTextOpen(parentId: String?, onCreated: (String) -> Unit, onFailed: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as App).container }
    val scope = rememberCoroutineScope()
    val parent by rememberUpdatedState(parentId)
    val created by rememberUpdatedState(onCreated)
    val failed by rememberUpdatedState(onFailed)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try { created(container.texts.import(context.contentResolver, uri, parent).id) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { failed(context.getString(reason(e))) }
        }
    }
    return remember(picker) { { picker.launch(PICK_TYPES) } }
}

/** Texts shared to the app or opened with it: each becomes a document; [onOpen] shows it. */
@Composable
fun IncomingTexts(c: AppContainer, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val item by c.incomingText.collectAsState()
    val open by rememberUpdatedState(onOpen)
    // The app scope finishes the import even when the screen goes away meanwhile.
    LaunchedEffect(item) {
        val t = item ?: return@LaunchedEffect
        c.incomingText.value = null
        c.appScope.launch {
            try {
                open(when (t) {
                    is IncomingText.OfFile -> c.texts.import(context.contentResolver, t.uri, null)
                    is IncomingText.OfText -> c.texts.create(t.title, t.text.replace("\r\n", "\n"), null)
                }.id)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Toast.makeText(context, reason(e), Toast.LENGTH_LONG).show() }
        }
    }
}
