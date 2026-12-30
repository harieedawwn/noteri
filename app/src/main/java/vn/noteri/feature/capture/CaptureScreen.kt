package vn.noteri.feature.capture

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import vn.noteri.R
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.editor.canvas.InkSurfaceView
import vn.noteri.feature.editor.canvas.SurfaceConfig

/** Pen colours of the popup: ink, the accent and a red; kept to three so the card stays small. */
private val CAPTURE_COLORS = listOf(0xFF1C1C1E.toInt(), 0xFF243BB2.toInt(), 0xFFD93A3A.toInt())

/**
 * The quick-capture card: translucent scrim, a small ink page (the same [InkSurfaceView] as the editor), colour dots,
 * undo and "Xong". Tapping the scrim also finishes (the note is already saved by then).
 */
@Composable
fun CaptureScreen(session: CaptureSession, ink: InkSettings, onDone: () -> Unit, onKeyboard: (() -> Unit)? = null) {
    val c = NoteriTheme.colors
    var color by remember { mutableIntStateOf(CAPTURE_COLORS[0]) }
    var tick by remember { mutableIntStateOf(0) }
    val config = SurfaceConfig(
        argb = color, size = 2f, stylusOffset = ink.stylusOffset, fingerOffset = ink.fingerOffset,
        drawWithFinger = true, palmRejection = ink.palmRejection, smoothing = ink.smoothing, reducedMotion = NoteriTheme.reducedMotion,
        deskArgb = c.surface.toArgb(), lineArgb = c.line.toArgb(), accentArgb = c.accent.toArgb(),
    )
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.statusBarsPadding().navigationBarsPadding().padding(Space.m).widthIn(max = Sizes.sheetMaxWidth).fillMaxWidth().fillMaxHeight(0.8f)
                .clip(Shapes.sheet).background(c.surface)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = Space.l, end = Space.l, top = Space.s), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.capture_title), style = NoteriTheme.type.title, color = c.ink, maxLines = 1, modifier = Modifier.weight(1f))
                Box(
                    Modifier.heightIn(min = Sizes.touchMin).clip(Shapes.capsule).background(c.accent).clickable(onClick = onDone).padding(horizontal = Space.l),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.capture_done), style = NoteriTheme.type.label, color = c.onAccent) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                CAPTURE_COLORS.forEach { col ->
                    Box(Modifier.size(Sizes.touchMin).clip(CircleShape).clickable { color = col }.semantics { role = Role.RadioButton }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(if (color == col) Sizes.icon else Sizes.iconSmall).clip(CircleShape).background(Color(col)))
                    }
                }
                Box(Modifier.weight(1f))
                if (onKeyboard != null && session.isEmpty) Box(Modifier.size(Sizes.touchMin).clip(CircleShape).clickable(onClick = onKeyboard), contentAlignment = Alignment.Center) {
                    Icon(NoteriIcons.Text, stringResource(R.string.note_keyboard), tint = c.ink, modifier = Modifier.size(Sizes.icon))
                }
                Box(Modifier.size(Sizes.touchMin).clip(CircleShape).clickable(enabled = session.canUndo) { session.undo(); tick++ }, contentAlignment = Alignment.Center) {
                    Icon(NoteriIcons.Undo, stringResource(R.string.editor_undo), tint = if (session.canUndo) c.ink else c.ink2.copy(alpha = 0.4f), modifier = Modifier.size(Sizes.icon))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = { ctx -> InkSurfaceView(ctx).also { v -> v.callbacks = session; v.bind(session.document, CaptureStore.PAPER, 0) } },
                    modifier = Modifier.fillMaxSize(),
                    update = { v -> v.config = config; if (tick >= 0) v.refresh() },
                )
            }
        }
    }
}
