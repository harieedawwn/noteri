package vn.noteri.feature.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import vn.noteri.R
import vn.noteri.core.design.CreateDims
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.components.FolderPocket
import vn.noteri.core.design.components.mini
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Paper
import vn.noteri.feature.notes.NoteCover
import vn.noteri.feature.notes.NoteLine

/** What can be made, in the order people reach for it. */
enum class CreateKind { NOTE, AUDIO, PDF, IMAGE, TEXT, FOLDER }

/** The kind as it will stand in the library: the real cover ([DocCover], [NoteCover], [AudioCard], [FolderPocket]), made small. */
@Composable
fun CreateArt(kind: CreateKind, scale: Float = 1f) {
    val n = CreateDims.natural
    fun at(w: Dp) = Modifier.mini(n, w * scale)
    when (kind) {
        CreateKind.NOTE -> {
            val lines = listOf(NoteLine(stringResource(R.string.create_note_l1)), NoteLine(stringResource(R.string.create_note_l2), true), NoteLine(stringResource(R.string.create_note_l3), false), NoteLine(stringResource(R.string.create_note_l4), false))
            NoteCover(lines, NOTE_YELLOW, at(CreateDims.note))
        }
        CreateKind.AUDIO -> AudioCard(WAVE, AUDIO_MS, at(CreateDims.audio))
        CreateKind.PDF -> DocCover(sample(DocKind.PDF), at(CreateDims.sheet)) { Print(true) }
        CreateKind.TEXT -> DocCover(sample(DocKind.TEXT), at(CreateDims.sheet)) { Print(false) }
        CreateKind.IMAGE -> DocCover(sample(DocKind.IMAGE), at(CreateDims.photo)) { Photo() }
        CreateKind.FOLDER -> FolderPocket("", 1, emptyList(), 2, null, at(CreateDims.folder)) { _, m -> Box(m.aspectRatio(Paper().aspect).background(Color.White)) }
    }
}

private fun sample(kind: DocKind) = Doc("", null, kind, "", Paper(), 1, 0, 0, 0, 0, 0)

@Composable
private fun Photo() {
    val path = remember { Path() }
    Canvas(Modifier.fillMaxWidth().aspectRatio(1.25f).clipToBounds()) {
        val w = size.width; val h = size.height
        drawRect(CreateDims.sky)
        drawCircle(CreateDims.sun, w * 0.09f, Offset(w * 0.72f, h * 0.3f))
        path.rewind(); path.moveTo(0f, h * 0.72f); path.cubicTo(w * 0.18f, h * 0.36f, w * 0.3f, h * 0.34f, w * 0.46f, h * 0.6f)
        path.cubicTo(w * 0.62f, h * 0.46f, w * 0.78f, h * 0.5f, w, h * 0.68f); path.lineTo(w, h); path.lineTo(0f, h); path.close(); drawPath(path, CreateDims.hillBack)
        path.rewind(); path.moveTo(0f, h * 0.84f); path.cubicTo(w * 0.3f, h * 0.62f, w * 0.6f, h * 0.98f, w, h * 0.74f); path.lineTo(w, h); path.lineTo(0f, h); path.close(); drawPath(path, CreateDims.hillFront)
    }
}

/** A printed page; [marked] = with the reader's highlighter and a pen ring on it, else a typed one with a covered word. */
@Composable
private fun Print(marked: Boolean) = Canvas(Modifier.fillMaxWidth().aspectRatio(Paper().aspect).background(Color.White)) {
    val w = size.width; val x = w * 0.13f; val r = w * 0.74f; val row = w * 0.095f; var y = w * 0.2f
    bar(x, y, r * 0.62f, w * 0.05f, 0.85f); y += row * 1.6f
    if (marked) drawRect(CreateDims.markPen, Offset(x - w * 0.02f, y + row * 0.72f), Size(r * 0.8f, row * 0.72f))
    for ((i, k) in LINES.withIndex()) { bar(x, y, r * k, w * 0.026f, 0.5f); if (!marked && i == 3) drawRoundRect(InkColors.all[1], Offset(x + r * 0.4f, y - row * 0.3f), Size(r * 0.42f, row * 0.6f), CornerRadius(w * 0.02f)); y += row }
    if (marked) drawOval(InkColors.all[2], Offset(x + r * 0.3f, w * 0.72f), Size(r * 0.52f, row * 1.7f), style = Stroke(w * 0.022f))
}

private fun DrawScope.bar(x: Float, y: Float, w: Float, h: Float, alpha: Float) = drawLine(CreateDims.print, Offset(x, y), Offset(x + w, y), h, StrokeCap.Round, alpha = alpha)

private val LINES = floatArrayOf(1f, 0.94f, 0.7f, 1f, 0.9f, 0.97f, 0.55f)
private val WAVE = listOf(18, 30, 52, 40, 66, 90, 58, 34, 46, 72, 98, 80, 54, 30, 22, 44, 68, 86, 60, 38, 50, 74, 42, 28, 36, 20)
private const val AUDIO_MS = 84_000L
private const val NOTE_YELLOW = 5
