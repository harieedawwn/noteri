package vn.noteri.feature.pdf

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import vn.noteri.AppContainer
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet

sealed interface PdfImportUi {
    data object Idle : PdfImportUi
    /** [fraction] 0..1, or null while the size is unknown. */
    data class Working(val fraction: Float?) : PdfImportUi
    data object Failed : PdfImportUi
}

/** Runs one import at a time; [ui] drives the progress and error sheets. */
@Stable
class PdfImportController(
    private val repo: PdfRepository,
    private val scope: CoroutineScope,
    private val onOpen: (String) -> Unit,
    private val pickFile: () -> Unit,
) {
    var ui by mutableStateOf<PdfImportUi>(PdfImportUi.Idle); private set
    private var job: Job? = null
    private var folderId: String? = null

    /** Opens the system file picker; the result lands in [start]. */
    fun pick(folderId: String?) { this.folderId = folderId; pickFile() }

    fun start(uri: Uri, folderId: String? = this.folderId) {
        if (job?.isActive == true) return
        ui = PdfImportUi.Working(null)
        job = scope.launch {
            try {
                // The copy runs on IO: progress is posted back to this scope (main in the app), never written from IO.
                val doc = repo.import(uri, folderId) { p -> scope.launch { if (ui is PdfImportUi.Working) ui = PdfImportUi.Working(p.takeIf { it >= 0f }) } }
                ui = PdfImportUi.Idle
                onOpen(doc.id)
            } catch (e: CancellationException) {
                ui = PdfImportUi.Idle
                throw e
            } catch (e: Throwable) {
                // Also OutOfMemoryError / UnsatisfiedLinkError from the PDF library: never leave the sheet on Working.
                ui = PdfImportUi.Failed
            }
        }
    }

    fun cancel() { job?.cancel(); ui = PdfImportUi.Idle }
    fun dismiss() { ui = PdfImportUi.Idle }
}

val LocalPdfImport = staticCompositionLocalOf<PdfImportController?> { null }

/** Creates the controller, the SAF picker and the collector for PDFs shared to the app. Call once near the root. */
@Composable
fun rememberPdfImport(container: AppContainer, onOpen: (String) -> Unit): PdfImportController {
    val scope = rememberCoroutineScope()
    var controller by remember { mutableStateOf<PdfImportController?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) controller?.start(uri)
    }
    val c = remember(container, scope) {
        PdfImportController(container.pdf, scope, { onOpen(it) }, { picker.launch(arrayOf(MIME_PDF)) }).also { controller = it }
    }
    LaunchedEffect(c) {
        container.incomingPdf.filterNotNull().collect { uri -> container.incomingPdf.value = null; c.start(uri, null) }
    }
    return c
}

@Composable
fun PdfImportSheets(c: PdfImportController) {
    when (val ui = c.ui) {
        PdfImportUi.Idle -> Unit
        is PdfImportUi.Working -> ProgressSheet(ui.fraction, c::cancel)
        PdfImportUi.Failed -> ErrorSheet(c::dismiss)
    }
}

@Composable
fun ProgressSheet(fraction: Float?, onCancel: () -> Unit) {
    val c = NoteriTheme.colors
    NoteriSheet(onCancel, stringResource(R.string.pdf_importing)) {
        Box(Modifier.fillMaxWidth().height(Sizes.progress).clip(Shapes.capsule).background(c.surface2)) {
            Box(Modifier.fillMaxWidth(fraction?.coerceIn(0f, 1f) ?: INDETERMINATE).height(Sizes.progress).background(c.accent))
        }
        SheetButton(stringResource(R.string.cancel), primary = false, onClick = onCancel)
    }
}

@Composable
fun ErrorSheet(onDismiss: () -> Unit) {
    NoteriSheet(onDismiss) {
        Text(stringResource(R.string.pdf_open_failed), style = NoteriTheme.type.body, color = NoteriTheme.colors.ink)
        SheetButton(stringResource(R.string.close), primary = true, onClick = onDismiss)
    }
}

@Composable
private fun SheetButton(text: String, primary: Boolean, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Button(
        onClick = onClick, shape = Shapes.button,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) c.accent else c.surface2, contentColor = if (primary) c.onAccent else c.ink,
        ),
        modifier = Modifier.fillMaxWidth().padding(top = Space.xl),
    ) { Text(text, style = NoteriTheme.type.headline) }
}

private const val MIME_PDF = "application/pdf"
private const val INDETERMINATE = 0.35f
