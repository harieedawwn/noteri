package vn.noteri.feature.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.CreateDims
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.rememberCreateTones
import vn.noteri.core.design.isCompactHeight
import vn.noteri.core.design.components.pressScale

/**
 * "Tạo mới" sheet body (P26): one wide hero tile (Trang mới) then rows of two, each tile tinted by kind
 * with its own small illustration. Tiles rise and fade in one after another (transform/alpha only); reduced
 * motion shows them at once. The audio tile takes [audioPress] (hold to record) instead of a click.
 */
@Composable
fun CreateTiles(
    onPage: () -> Unit, onNote: () -> Unit, onPdf: () -> Unit, onImage: () -> Unit, onAudio: () -> Unit, onFolder: () -> Unit, onText: () -> Unit = {},
    audioPress: Modifier? = null, audioRecording: Boolean = false,
) {
    val rec = if (audioRecording) R.string.audio_hold_recording else R.string.create_audio
    if (isCompactHeight()) {
        // Phone landscape: two rows of compact tiles so all seven show without scrolling (QA §I.1).
        Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                CreateTile(CreateKind.PAGE, R.string.create_page, R.string.create_page_sub, 0, onClick = onPage, modifier = Modifier.weight(1f), compact = true)
                CreateTile(CreateKind.AUDIO, rec, R.string.create_audio_sub, 1, onClick = onAudio, press = audioPress, alert = audioRecording, modifier = Modifier.weight(1f), compact = true)
                CreateTile(CreateKind.TEXT, R.string.create_text, R.string.create_text_sub, 2, onClick = onText, modifier = Modifier.weight(1f), compact = true)
                CreateTile(CreateKind.NOTE, R.string.create_note, R.string.create_note_sub, 3, onClick = onNote, modifier = Modifier.weight(1f), compact = true)
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                CreateTile(CreateKind.PDF, R.string.create_pdf, R.string.create_pdf_sub, 4, onClick = onPdf, modifier = Modifier.weight(1f), compact = true)
                CreateTile(CreateKind.IMAGE, R.string.create_image, R.string.create_image_sub, 5, onClick = onImage, modifier = Modifier.weight(1f), compact = true)
                CreateTile(CreateKind.FOLDER, R.string.create_folder, R.string.create_folder_sub, 6, onClick = onFolder, modifier = Modifier.weight(1f), compact = true)
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        CreateTile(CreateKind.PAGE, R.string.create_page, R.string.create_page_sub, 0, hero = true, onClick = onPage)
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            CreateTile(CreateKind.AUDIO, rec, R.string.create_audio_sub, 1, onClick = onAudio, press = audioPress, alert = audioRecording, modifier = Modifier.weight(1f))
            CreateTile(CreateKind.TEXT, R.string.create_text, R.string.create_text_sub, 2, onClick = onText, modifier = Modifier.weight(1f))
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            CreateTile(CreateKind.NOTE, R.string.create_note, R.string.create_note_sub, 3, onClick = onNote, modifier = Modifier.weight(1f))
            CreateTile(CreateKind.PDF, R.string.create_pdf, R.string.create_pdf_sub, 4, onClick = onPdf, modifier = Modifier.weight(1f))
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            CreateTile(CreateKind.IMAGE, R.string.create_image, R.string.create_image_sub, 5, onClick = onImage, modifier = Modifier.weight(1f))
            CreateTile(CreateKind.FOLDER, R.string.create_folder, R.string.create_folder_sub, 6, onClick = onFolder, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun CreateTile(
    kind: CreateKind, title: Int, sub: Int, index: Int, onClick: () -> Unit,
    modifier: Modifier = Modifier, hero: Boolean = false, press: Modifier? = null, alert: Boolean = false, compact: Boolean = false,
) {
    val c = NoteriTheme.colors
    val tint = kind.tint(rememberCreateTones())
    val reduced = NoteriTheme.reducedMotion
    val shown = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) shown.animateTo(1f, tween(Motion.MEDIUM_MS, delayMillis = index * Motion.STAGGER_MS, easing = Motion.emphasized))
    }
    val risePx = with(LocalDensity.current) { CreateDims.rise.toPx() }
    val fill = tint.copy(alpha = if (c.isDark) CreateDims.FILL_ALPHA_DARK else CreateDims.FILL_ALPHA_LIGHT)
    val label = stringResource(title)
    val action = press?.semantics { role = Role.Button; onClick(label) { onClick(); true } } ?: Modifier.pressScale(onClick, role = Role.Button)
    Box(
        modifier.fillMaxWidth()
            .graphicsLayer {
                val p = shown.value
                alpha = p
                translationY = (1f - p) * risePx
                val s = CreateDims.ENTER_SCALE + (1f - CreateDims.ENTER_SCALE) * p
                scaleX = s; scaleY = s
            }
            .then(action)
            .clip(Shapes.card).background(fill)
            .drawBehind {
                // One soft disc in the bottom-right corner (flat colour); drawn, so it never sizes the tile.
                val r = CreateDims.disc.toPx() / 2f
                drawCircle(tint.copy(alpha = CreateDims.DISC_ALPHA), r, Offset(size.width - r / 3f, size.height - r / 3f))
            }
            .border(Sizes.hairline, tint.copy(alpha = CreateDims.BORDER_ALPHA), Shapes.card)
            .heightIn(min = when { hero -> CreateDims.heroMinHeight; compact -> CreateDims.compactMinHeight; else -> CreateDims.tileMinHeight }),
    ) {
        Box(
            Modifier.align(Alignment.TopEnd).padding(Space.m).size(CreateDims.plus)
                .background(tint.copy(alpha = CreateDims.PLUS_ALPHA), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(NoteriIcons.Plus, null, tint = tint, modifier = Modifier.size(CreateDims.plusIcon)) }
        val titleColor = if (alert) c.danger else c.ink
        if (hero) {
            Row(Modifier.fillMaxWidth().padding(Space.l).padding(end = CreateDims.plus), verticalAlignment = Alignment.CenterVertically) {
                CreateArt(kind, Modifier.size(CreateDims.heroArt))
                Column(Modifier.weight(1f).padding(start = Space.l)) {
                    Text(label, style = NoteriTheme.type.headline, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(sub), style = NoteriTheme.type.caption, color = c.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            Column(Modifier.fillMaxHeight().padding(if (compact) Space.m else Space.l)) {
                CreateArt(kind, Modifier.size(if (compact) CreateDims.compactArt else CreateDims.art))
                Spacer(Modifier.weight(1f).heightIn(min = if (compact) Space.s else Space.m))
                Text(label, style = NoteriTheme.type.headline, color = titleColor, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(sub), style = NoteriTheme.type.caption, color = c.ink2, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
