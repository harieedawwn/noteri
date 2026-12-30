package vn.noteri.feature.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.CreateDims
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.mini
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.design.isCompactHeight
import vn.noteri.core.model.Paper

/**
 * "Tạo mới": the notebook first, on the [lastPaper] used ("Viết ngay" makes another one in one tap, anywhere else on it opens the setup),
 * then the other kinds, each shown as the cover it gets in the library. The recording tile takes [audioPress] (hold to record) instead
 * of a click.
 */
@Composable
fun CreateTiles(
    onPage: () -> Unit, onNote: () -> Unit, onPdf: () -> Unit, onImage: () -> Unit, onAudio: () -> Unit, onFolder: () -> Unit, onText: () -> Unit = {},
    audioPress: Modifier? = null, audioRecording: Boolean = false, lastPaper: Paper = Paper(), onRepeat: () -> Unit = {},
) {
    val compact = isCompactHeight()
    val tile: @Composable (CreateKind, Modifier) -> Unit = { k, m ->
        when (k) {
            CreateKind.NOTE -> Tile(k, R.string.create_note, R.string.create_note_sub, onNote, m, compact)
            CreateKind.AUDIO -> Tile(k, if (audioRecording) R.string.audio_hold_recording else R.string.create_audio, R.string.create_audio_sub, onAudio, m, compact, audioPress, audioRecording)
            CreateKind.PDF -> Tile(k, R.string.create_pdf, R.string.create_pdf_sub, onPdf, m, compact)
            CreateKind.IMAGE -> Tile(k, R.string.create_image, R.string.create_image_sub, onImage, m, compact)
            CreateKind.TEXT -> Tile(k, R.string.create_text, R.string.create_text_sub, onText, m, compact)
            CreateKind.FOLDER -> Tile(k, R.string.create_folder_kind, R.string.create_folder_sub, onFolder, m, compact)
        }
    }
    val grid: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
            for (row in CreateKind.entries.chunked(PER_ROW)) Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(Space.s)) {
                for (k in row) tile(k, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
    // A phone on its side: the notebook left, the rest right, nothing to scroll.
    if (compact) Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(Space.s)) {
        Hero(lastPaper, onPage, onRepeat, true, Modifier.weight(HERO_SHARE).fillMaxHeight())
        Box(Modifier.weight(1f)) { grid() }
    } else Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Hero(lastPaper, onPage, onRepeat, false, Modifier.fillMaxWidth())
        grid()
    }
}

@Composable
private fun Hero(paper: Paper, onPick: () -> Unit, onRepeat: () -> Unit, compact: Boolean, modifier: Modifier) {
    val c = NoteriTheme.colors
    Row(
        modifier.entrance(0).pressScale(onPick, role = Role.Button).clip(Shapes.card).background(c.surface2).padding(Space.l),
        Arrangement.spacedBy(Space.l), Alignment.CenterVertically,
    ) {
        val w = if (compact) CreateDims.heroBookCompact else CreateDims.heroBook
        Box(Modifier.clearAndSetSemantics {}.mini(CreateDims.natural, w)) { PaperBook(paper, CreateDims.natural, CreateDims.natural * 2) }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.create_page), style = NoteriTheme.type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(paperName(paper), style = NoteriTheme.type.label, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Pill(R.string.create_now, c.accent, c.onAccent, onRepeat, Modifier.padding(top = Space.m))
            Pill(R.string.create_choose, c.surface, c.ink, onPick, Modifier.padding(top = Space.s))
        }
    }
}

@Composable
private fun Pill(label: Int, fill: Color, ink: Color, onClick: () -> Unit, modifier: Modifier) = Box(
    modifier.fillMaxWidth().heightIn(min = Sizes.touchMin).clip(Shapes.button).background(fill).clickable(role = Role.Button, onClick = onClick), Alignment.Center,
) { Text(stringResource(label), style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = ink, maxLines = 1) }

@Composable
private fun Tile(
    kind: CreateKind, title: Int, sub: Int, onClick: () -> Unit, modifier: Modifier, compact: Boolean, press: Modifier? = null, alert: Boolean = false,
) {
    val c = NoteriTheme.colors
    val label = stringResource(title)
    val action = press?.semantics(mergeDescendants = true) { role = Role.Button; onClick(label) { onClick(); true } } ?: Modifier.pressScale(onClick, role = Role.Button)
    Column(
        modifier.entrance(kind.ordinal + 1).then(action).clip(Shapes.card).background(c.surface2).padding(horizontal = Space.xs, vertical = if (compact) Space.s else Space.m),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Every cover stands on the same line, like things on a shelf.
        Box(Modifier.height(if (compact) CreateDims.stageCompact else CreateDims.stage).clearAndSetSemantics {}, Alignment.BottomCenter) {
            CreateArt(kind, scale = if (compact) CreateDims.stageCompact / CreateDims.stage else 1f)
        }
        Text(label, style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = if (alert) c.danger else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Space.s))
        if (!compact) Text(stringResource(sub), style = NoteriTheme.type.caption, color = c.ink2, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Rises and fades in, one after another; transform and alpha only. */
@Composable
private fun Modifier.entrance(index: Int): Modifier {
    val reduced = NoteriTheme.reducedMotion
    val shown = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduced) shown.animateTo(1f, tween(Motion.MEDIUM_MS, delayMillis = index * Motion.STAGGER_MS, easing = Motion.emphasized)) }
    val rise = with(LocalDensity.current) { CreateDims.rise.toPx() }
    return graphicsLayer {
        val p = shown.value; val s = CreateDims.ENTER_SCALE + (1f - CreateDims.ENTER_SCALE) * p
        alpha = p; translationY = (1f - p) * rise; scaleX = s; scaleY = s
    }
}

private const val PER_ROW = 3
private const val HERO_SHARE = 0.72f
