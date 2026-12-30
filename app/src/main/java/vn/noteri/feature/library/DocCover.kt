package vn.noteri.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.design.CoverDims
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind

/** The icon of a kind, also next to its date and in lists. */
fun kindIcon(k: DocKind): ImageVector = when (k) {
    DocKind.NOTEBOOK -> NoteriIcons.Notebook
    DocKind.PDF -> NoteriIcons.Pdf
    DocKind.NOTE -> NoteriIcons.NoteBlank
    DocKind.IMAGE -> NoteriIcons.Image
    DocKind.AUDIO -> NoteriIcons.Wave
    DocKind.TEXT -> NoteriIcons.TextDoc
}

internal val Book = RoundedCornerShape(CoverDims.bookSpineRound, CoverDims.bookRound, CoverDims.bookRound, CoverDims.bookSpineRound)
private val Sheet = RoundedCornerShape(CoverDims.sheetRound)
private val Photo = RoundedCornerShape(CoverDims.photoRound)

/**
 * One silhouette per kind, so a glance is enough: notebook = bound book with a dark spine, PDF = sheet with a cut corner and a red
 * tab, text = plain sheet with a letter badge, photo = print with a white edge, recording = wide card with its waveform.
 * Quick notes draw their own words ([NoteCover]). [page] is the picture of the first page.
 */
@Composable
fun DocCover(doc: Doc, modifier: Modifier = Modifier, page: @Composable () -> Unit) {
    when (doc.kind) {
        DocKind.NOTEBOOK, DocKind.NOTE -> Box(modifier.fillMaxWidth().lift(Book).clip(Book).spine()) { page() }
        DocKind.PDF -> Box(modifier.fillMaxWidth().lift(Sheet).clip(Sheet).foldedCorner()) {
            page()
            Text(stringResource(R.string.tag_pdf), style = NoteriTheme.type.label, color = Color.White, maxLines = 1,
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = Space.m).background(CoverDims.pdf, RoundedCornerShape(topEnd = CoverDims.sheetRound, bottomEnd = CoverDims.sheetRound))
                    .padding(start = Space.m, end = Space.s, top = Space.xs / 2, bottom = Space.xs / 2))
        }
        DocKind.TEXT -> Box(modifier.fillMaxWidth().lift(Sheet).clip(Sheet)) {
            page()
            Box(Modifier.align(Alignment.BottomEnd).padding(Space.s).size(CoverDims.badge).background(NoteriTheme.colors.accent, RoundedCornerShape(CoverDims.sheetRound)), Alignment.Center) {
                Icon(NoteriIcons.Text, null, tint = NoteriTheme.colors.onAccent, modifier = Modifier.size(CoverDims.badgeIcon))
            }
        }
        DocKind.IMAGE -> Box(
            modifier.fillMaxWidth().lift(Photo).background(Color.White, Photo).padding(start = CoverDims.photoEdge, end = CoverDims.photoEdge, top = CoverDims.photoEdge, bottom = CoverDims.photoFoot),
        ) { page() }
        DocKind.AUDIO -> AudioCover(doc, modifier)
    }
}

@Composable
internal fun Modifier.lift(shape: Shape): Modifier {
    val c = NoteriTheme.colors
    // On a dark desk a shadow is invisible; a hairline keeps the shape.
    return if (c.isDark) border(Sizes.hairline, c.line, shape) else shadow(Sizes.shadow / 2, shape, clip = false, ambientColor = c.ink, spotColor = c.ink)
}

internal fun Modifier.spine() = drawWithContent {
    drawContent()
    drawRect(CoverDims.spineInk, size = Size(CoverDims.spine.toPx(), size.height))
    drawRect(CoverDims.spineInk.copy(alpha = 0.16f), Offset(CoverDims.spine.toPx(), 0f), Size(CoverDims.spineLine.toPx() * 2, size.height))
}

@Composable
private fun Modifier.foldedCorner(): Modifier {
    val desk = NoteriTheme.colors.bg; val path = remember { Path() }
    return drawWithContent {
        drawContent()
        val f = CoverDims.fold.toPx(); val w = size.width
        path.rewind(); path.moveTo(w - f, 0f); path.lineTo(w, 0f); path.lineTo(w, f); path.close(); drawPath(path, desk)
        path.rewind(); path.moveTo(w - f, 0f); path.lineTo(w, f); path.lineTo(w - f, f); path.close(); drawPath(path, CoverDims.foldShade)
    }
}

/** The recording itself: play mark, its real waveform and its length. */
@Composable
private fun AudioCover(doc: Doc, modifier: Modifier) {
    val app = LocalContext.current.applicationContext as? App
    val info = remember(doc.id, doc.updatedAt) { app?.let { vn.noteri.feature.audio.AudioFiles.readInfo(it.container.docFiles.dir(doc.id)) } }
    AudioCard(info?.wave.orEmpty(), info?.durMs ?: 0L, modifier)
}

@Composable
internal fun AudioCard(wave: List<Int>, durMs: Long, modifier: Modifier) =
    AudioFace(wave, durMs, modifier.fillMaxWidth().aspectRatio(CoverDims.AUDIO_ASPECT).clip(Shapes.pageThumb).background(NoteriTheme.colors.ink))

@Composable
fun AudioFace(wave: List<Int>, durMs: Long, modifier: Modifier) {
    val c = NoteriTheme.colors
    Column(modifier.padding(Space.m), verticalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth().weight(1f).drawWithContent {
            val n = CoverDims.WAVE_BARS; val step = size.width / n; val w = CoverDims.waveBar.toPx()
            for (i in 0 until n) {
                val v = if (wave.isEmpty()) 0.12f else (wave[i * wave.size / n] / 100f).coerceIn(0.08f, 1f)
                val h = size.height * v * 0.86f
                drawRoundRect(c.bg.copy(alpha = if (i < n / 4) 1f else 0.55f), Offset(i * step + (step - w) / 2, (size.height - h) / 2), Size(w, h), CornerRadius(w / 2))
            }
        }) {}
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(CoverDims.badge).background(c.accent, CircleShape), Alignment.Center) { Icon(NoteriIcons.Play, null, tint = c.onAccent, modifier = Modifier.size(CoverDims.badgeIcon)) }
            val s = durMs / 1000
            Text("%d:%02d".format(s / 60, s % 60), style = NoteriTheme.type.label.copy(fontFeatureSettings = "tnum"), color = c.bg, modifier = Modifier.padding(start = Space.s))
        }
    }
}
