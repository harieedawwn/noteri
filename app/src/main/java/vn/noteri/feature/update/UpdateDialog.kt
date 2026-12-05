package vn.noteri.feature.update

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.clip
import vn.noteri.R
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.material

private const val DIM = 0.35f
private const val MAX_CARD_FRACTION = 0.86f

/** The one update dialog: Có bản mới / Đang tải / Sẵn sàng (+ "Có gì mới" after an update). */
@Composable
fun UpdateDialog(state: UpdateUi, hero: ImageBitmap?, actions: UpdateActions, downloadFailed: Boolean = false) {
    val shown = when (state) {
        is UpdateUi.Available, is UpdateUi.Downloading, is UpdateUi.Ready, is UpdateUi.WhatsNew -> state
        else -> return
    }
    val c = NoteriTheme.colors
    BackHandler { if (shown is UpdateUi.WhatsNew) actions.close() else actions.later() }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = DIM))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = Space.xl).fillMaxWidth().heightIn(max = Sizes.updateCardMax)
                .material(Shapes.dialog).clip(Shapes.dialog)
                .then(if (NoteriTheme.reducedMotion) Modifier else Modifier.animateContentSize(Motion.standard(Motion.MEDIUM_MS))),
        ) {
            val info = when (shown) {
                is UpdateUi.Available -> shown.info
                is UpdateUi.Downloading -> shown.info
                is UpdateUi.Ready -> shown.info
                is UpdateUi.WhatsNew -> shown.info
                else -> return
            }
            Header(shown, info, downloadFailed && shown is UpdateUi.Available)
            Hairline()
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(Space.l)) {
                Text(stringResource(R.string.update_whats_new), style = NoteriTheme.type.label, color = c.ink2)
                if (hero != null) {
                    Image(
                        hero, null, contentScale = ContentScale.Crop,
                        modifier = Modifier.padding(top = Space.s).fillMaxWidth().height(Sizes.updateHero).clip(Shapes.card),
                    )
                }
                Text(
                    info.heading(stringResource(R.string.update_whats_new)),
                    style = NoteriTheme.type.headline.copy(fontWeight = FontWeight.Bold), color = c.ink,
                    modifier = Modifier.padding(top = Space.m),
                )
                info.bodyNotes().forEach {
                    Text(it, style = NoteriTheme.type.body, color = c.ink, modifier = Modifier.padding(top = Space.s))
                }
            }
            Buttons(shown, actions)
        }
    }
}

@Composable
private fun Header(state: UpdateUi, info: UpdateInfo, failed: Boolean = false) {
    val c = NoteriTheme.colors
    val name = info.versionName
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.l).padding(top = Space.xl, bottom = Space.l)) {
        Text(
            stringResource(if (state is UpdateUi.WhatsNew) R.string.update_whats_new else R.string.update_title),
            style = NoteriTheme.type.title, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        val sub = when (state) {
            is UpdateUi.Downloading -> stringResource(R.string.update_downloading, name)
            is UpdateUi.Ready -> stringResource(R.string.update_ready, name)
            is UpdateUi.WhatsNew -> stringResource(R.string.update_installed, name)
            else -> stringResource(R.string.update_available, name)
        }
        Text(sub, style = NoteriTheme.type.body, color = c.ink2, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = Space.xs))
        if (failed) Text(stringResource(R.string.update_download_failed), style = NoteriTheme.type.caption, color = c.danger,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = Space.xs))
        if (state is UpdateUi.Downloading) {
            val p = state.progress
            Box(Modifier.padding(top = Space.m).fillMaxWidth().height(Sizes.progress).clip(Shapes.capsule).background(c.surface2)) {
                if (p != null) Box(Modifier.fillMaxWidth(p.coerceIn(0f, 1f)).height(Sizes.progress).background(c.accent))
                else Box(Modifier.fillMaxWidth(INDETERMINATE).height(Sizes.progress).background(c.accent))
            }
        }
    }
}

private const val INDETERMINATE = 0.25f

@Composable
private fun Buttons(state: UpdateUi, a: UpdateActions) {
    when (state) {
        is UpdateUi.Available -> {
            Hairline(); DialogButton(stringResource(R.string.update_download), true, a.download)
            Hairline(); DialogButton(stringResource(R.string.later), false, a.later)
        }
        is UpdateUi.Downloading -> { Hairline(); DialogButton(stringResource(R.string.cancel), false, a.cancel) }
        is UpdateUi.Ready -> {
            Hairline(); DialogButton(stringResource(R.string.update_install), true, a.install)
            Hairline(); DialogButton(stringResource(R.string.later), false, a.later)
        }
        is UpdateUi.WhatsNew -> { Hairline(); DialogButton(stringResource(R.string.close), true, a.close) }
        else -> {}
    }
}

@Composable
private fun DialogButton(text: String, primary: Boolean, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Box(Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clickable(onClick = onClick).padding(vertical = Space.m), contentAlignment = Alignment.Center) {
        Text(text, style = NoteriTheme.type.headline.copy(fontWeight = if (primary) FontWeight.Bold else FontWeight.Normal),
            color = if (primary) c.accent else c.ink)
    }
}

@Composable
private fun Hairline() {
    Box(Modifier.fillMaxWidth().height(Sizes.hairline).background(NoteriTheme.colors.line))
}

class UpdateActions(
    val download: () -> Unit,
    val cancel: () -> Unit,
    val install: () -> Unit,
    val later: () -> Unit,
    val close: () -> Unit,
)
