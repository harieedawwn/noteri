package vn.noteri.feature.text

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.noteri.R
import vn.noteri.core.design.Space
import vn.noteri.core.sound.UiSound
import vn.noteri.feature.export.ActionButton
import vn.noteri.feature.export.ExportFiles
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.settings.Segmented
import java.io.File
import java.io.OutputStream

/** "Xuất" for text documents: Word, PDF, Markdown or plain text; share or save. */
@Composable
fun TextExportSheet(title: String, text: () -> String, onDismiss: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    NoteriSheet({ if (!busy) onDismiss() }, title = stringResource(R.string.export_title)) { TextExportContent(title, text, { busy = it }, onDismiss) }
}

/** Sheet body (separate so screenshot tests can draw it without a window). */
@Composable
fun TextExportContent(title: String, text: () -> String, onBusy: (Boolean) -> Unit = {}, onDone: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val look = rememberPaperLook()
    var format by remember { mutableStateOf(TextFormat.DOCX) }
    var busy by remember { mutableStateOf(false) }
    val failed = stringResource(R.string.export_failed)
    suspend fun run(open: () -> OutputStream?): Boolean {
        busy = true; onBusy(true)
        val source = text(); val f = format
        val ok = withContext(Dispatchers.IO) { runCatching { (open() ?: error("no stream")).buffered().use { TextExport.write(source, f, look, it) } }.isSuccess }
        busy = false; onBusy(false)
        if (ok) UiSound.Success.play() else Toast.makeText(ctx, failed, Toast.LENGTH_LONG).show()
        return ok
    }
    val mime = rememberUpdatedState(format.mime)
    val contract = remember { ExportFiles.createContract { mime.value } }
    val save = rememberLauncherForActivityResult(contract) { uri ->
        if (uri != null) scope.launch { if (run { ctx.contentResolver.openOutputStream(uri, "wt") }) onDone() }
    }
    Segmented(listOf(TextFormat.DOCX to stringResource(R.string.export_word), TextFormat.PDF to stringResource(R.string.export_pdf),
        TextFormat.MD to stringResource(R.string.export_md), TextFormat.TXT to stringResource(R.string.export_txt)), format, { format = it })
    Row(Modifier.fillMaxWidth().padding(top = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        ActionButton(stringResource(R.string.export_save), false, !busy, Modifier.weight(1f)) { save.launch(ExportFiles.fileName(title, format.ext)) }
        ActionButton(stringResource(if (busy) R.string.export_working else R.string.export_share), true, !busy, Modifier.weight(1f)) {
            scope.launch {
                val f = File(File(ctx.cacheDir, "editor").apply { mkdirs() }, ExportFiles.fileName(title, format.ext))
                if (run { f.outputStream() }) { ExportFiles.share(ctx, f, format.mime); onDone() }
            }
        }
    }
}
