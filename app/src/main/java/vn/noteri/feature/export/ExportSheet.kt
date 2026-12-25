package vn.noteri.feature.export

import vn.noteri.core.sound.UiSound
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.settings.Segmented
import vn.noteri.feature.settings.SettingsSwitch
import java.io.File
import java.io.OutputStream

/** "Xuất" sheet of the editor: format, page scope, outside-edge option, then share or save. */
@Composable
fun ExportSheet(source: ExportSource, current: Int, title: String, isPdfDoc: Boolean, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = NoteriTheme.colors
    var o by remember { mutableStateOf(ExportOptions(from = current, to = current)) }
    var busy by remember { mutableStateOf(false) }
    val exporter = remember { PageExporter() }
    val last = (source.pageCount - 1).coerceAtLeast(0)
    val failed = stringResource(R.string.export_failed)
    val empty = stringResource(R.string.export_empty)
    val ext = ExportFiles.extension(o, source.pageCount)
    val mimeNow = rememberUpdatedState(ExportFiles.mime(ext))
    // The contract is created once, so the MIME type is read at launch time (PNG/ZIP must not stay "application/pdf").
    val contract = remember { ExportFiles.createContract { mimeNow.value } }
    val save = rememberLauncherForActivityResult(contract) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val ok = ExportFiles.write(exporter, source, o, current, title) { ctx.contentResolver.openOutputStream(uri, "wt") }
            busy = false
            if (ok == null) Toast.makeText(ctx, empty, Toast.LENGTH_SHORT).show()
            else if (!ok) Toast.makeText(ctx, failed, Toast.LENGTH_LONG).show() else { UiSound.Success.play(); onDismiss() }
        }
    }

    // Swiping the sheet away mid-export would cancel the coroutine and leave a half-written file.
    NoteriSheet({ if (!busy) onDismiss() }, title = stringResource(R.string.export_title)) {
        Segmented(listOf(ExportFormat.PDF to stringResource(R.string.export_pdf), ExportFormat.PNG to stringResource(R.string.export_png)),
            o.format, { o = o.copy(format = it) })
        Box(Modifier.padding(top = Space.m))
        Segmented(listOf(
            ExportScope.CURRENT to stringResource(R.string.export_scope_current),
            ExportScope.RANGE to stringResource(R.string.export_scope_range),
            ExportScope.ALL to stringResource(R.string.export_scope_all),
        ), o.scope, { o = o.copy(scope = it) })
        if (o.scope == ExportScope.RANGE) {
            Row(Modifier.fillMaxWidth().padding(top = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.l)) {
                Stepper(stringResource(R.string.export_from), o.from + 1, Modifier.weight(1f)) { o = o.copy(from = (o.from + it).coerceIn(0, last)) }
                Stepper(stringResource(R.string.export_to), o.to + 1, Modifier.weight(1f)) { o = o.copy(to = (o.to + it).coerceIn(0, last)) }
            }
        }
        OptionRow(stringResource(R.string.export_outside), o.includeOutside) { o = o.copy(includeOutside = it) }
        if (isPdfDoc && o.format == ExportFormat.PDF) OptionRow(stringResource(R.string.export_only_annotated), o.onlyAnnotated) { o = o.copy(onlyAnnotated = it) }
        if (remember(source) { source.hasTape() }) {
            Box(Modifier.padding(top = Space.m))
            Segmented(listOf(false to stringResource(R.string.export_tape_off), true to stringResource(R.string.export_tape_on)), o.tape, { o = o.copy(tape = it) })
        }
        Row(Modifier.fillMaxWidth().padding(top = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            ActionButton(stringResource(R.string.export_save), false, !busy, Modifier.weight(1f)) {
                save.launch(ExportFiles.fileName(title, ext))
            }
            ActionButton(stringResource(if (busy) R.string.export_working else R.string.export_share), true, !busy, Modifier.weight(1f)) {
                scope.launch {
                    busy = true
                    val f = File(File(ctx.cacheDir, "editor").apply { mkdirs() }, ExportFiles.fileName(title, ext))
                    val ok = ExportFiles.write(exporter, source, o, current, title) { f.outputStream() }
                    busy = false
                    if (ok == null) Toast.makeText(ctx, empty, Toast.LENGTH_SHORT).show()
                    else if (!ok) Toast.makeText(ctx, failed, Toast.LENGTH_LONG).show()
                    else { UiSound.Success.play(); ExportFiles.share(ctx, f, ExportFiles.mime(ext)); onDismiss() }
                }
            }
        }
    }
}

@Composable
private fun OptionRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = Sizes.touch).padding(top = Space.xs).clickable { onChange(!on) },
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = NoteriTheme.type.body, color = NoteriTheme.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = Space.m))
        SettingsSwitch(on, onChange)
    }
}

@Composable
private fun Stepper(label: String, value: Int, modifier: Modifier, onStep: (Int) -> Unit) {
    val c = NoteriTheme.colors
    Row(modifier.heightIn(min = Sizes.touch).clip(Shapes.field).background(c.surface2), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(Sizes.touch).clickable { onStep(-1) }, contentAlignment = Alignment.Center) {
            Text("−", style = NoteriTheme.type.title, color = c.ink)
        }
        Text("$label $value", style = NoteriTheme.type.body, color = c.ink, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        Box(Modifier.size(Sizes.touch).clickable { onStep(1) }, contentAlignment = Alignment.Center) {
            Icon(NoteriIcons.Plus, stringResource(R.string.export_next), tint = c.ink, modifier = Modifier.size(Sizes.iconSmall))
        }
    }
}

@Composable
internal fun ActionButton(text: String, primary: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Box(
        modifier.heightIn(min = Sizes.touch).alpha(if (enabled) 1f else DISABLED).clip(Shapes.button).background(if (primary) c.accent else c.surface2)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = Space.l),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = NoteriTheme.type.body, color = if (primary) c.onAccent else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private const val DISABLED = 0.45f

/** File naming, writing and sharing for exports. */
object ExportFiles {
    fun extension(o: ExportOptions, pages: Int): String = when {
        o.format == ExportFormat.PDF -> "pdf"
        ExportPlan.pages(o, 0, pages).size > 1 -> "zip"
        else -> "png"
    }
    fun createContract(mime: () -> String) = object : ActivityResultContracts.CreateDocument("*/*") {
        override fun createIntent(context: Context, input: String): Intent = super.createIntent(context, input).setType(mime())
    }
    fun mime(ext: String) = when (ext) { "pdf" -> "application/pdf"; "zip" -> "application/zip"; else -> "image/png" }

    /** Title made safe for a file name; keeps Vietnamese letters. */
    fun fileName(title: String, ext: String): String {
        val base = title.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").trim().replace(Regex("\\s+"), " ").take(60).ifEmpty { "Noteri" }
        return "$base.$ext"
    }

    /** true = written, false = failed, null = nothing to export. Runs off the main thread. */
    suspend fun write(exporter: PageExporter, source: ExportSource, o: ExportOptions, current: Int, title: String, open: () -> OutputStream?): Boolean? =
        withContext(Dispatchers.Default) {
            val src = if (o.tape) source else source.withoutTape()
            val pages = exporter.plan(src, o, current)
            if (pages.isEmpty()) return@withContext null
            runCatching {
                (open() ?: error("no stream")).buffered().use { out ->
                    if (o.format == ExportFormat.PDF) exporter.writePdf(src, pages, out)
                    else exporter.writePng(src, pages, out) { i -> fileName("$title ${i + 1}", "png") }
                }
                true
            }.getOrDefault(false)
        }

    fun share(context: Context, file: File, mime: String) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
