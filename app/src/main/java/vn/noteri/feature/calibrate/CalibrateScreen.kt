package vn.noteri.feature.calibrate

import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.StatusColors
import vn.noteri.core.design.components.IconTapBack
import vn.noteri.core.design.components.UndoSnack
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.model.PenOffset

/**
 * Route entry. Every change is saved at once ([onSave] runs on the app scope, so it survives leaving the screen);
 * the editor and settings read the same flow, so the new offset is live without a restart.
 */
@Composable
fun CalibrateHost(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val container = (ctx.applicationContext as App).container
    var loaded by remember { mutableStateOf<Pair<PenOffset, PenOffset>?>(null) }
    LaunchedEffect(Unit) { container.inkPrefs.flow.first().let { loaded = it.stylusOffset to it.fingerOffset } }
    val l = loaded ?: return Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg))
    CalibrateContent(l.first, l.second, onBack, onSave = { stylus, offset ->
        container.appScope.launch { container.inkPrefs.setOffset(stylus, offset) }
    })
}

/** Offset as it is stored: identity = off. */
internal fun PenOffset.stored(): PenOffset = if (isIdentity) PenOffset.Identity else copy(enabled = true)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CalibrateContent(
    stylusSaved: PenOffset,
    fingerSaved: PenOffset,
    onBack: () -> Unit,
    onSave: (stylus: Boolean, PenOffset) -> Unit,
    /** Screenshot tests: raw hits relative to each target, applied in order. */
    preset: List<Offset> = emptyList(),
    /** Screenshot tests: start on this step (0 tap, 1 fine-tune, 2 try); null = by the saved offset. */
    startStep: Int? = null,
) {
    val c = NoteriTheme.colors
    val type = NoteriTheme.type
    val density = LocalDensity.current
    var stylus by remember { mutableStateOf(false) }
    var detected by remember { mutableStateOf<Boolean?>(null) }
    // What each tab last saved: switching tabs must show these, not the values the screen was opened with.
    var latestStylus by remember { mutableStateOf(stylusSaved) }
    var latestFinger by remember { mutableStateOf(fingerSaved) }
    var offset by remember(stylus) { mutableStateOf(if (stylus) latestStylus else latestFinger) }
    var lastSaved by remember(stylus) { mutableStateOf(offset) }
    var touched by remember { mutableStateOf(false) }
    var measuring by remember(stylus) { mutableStateOf(startStep?.let { it == 0 } ?: offset.isIdentity) }
    var wrote by remember(stylus) { mutableStateOf(startStep == 2) }
    var closing by remember { mutableStateOf(false) }
    var board by remember { mutableStateOf(IntSize.Zero) }
    var boardPos by remember { mutableStateOf(Offset.Zero) }
    var padPos by remember { mutableStateOf(Offset.Zero) }
    var tick by remember { mutableIntStateOf(0) }
    val centre = rememberWindowCentre()
    val nearPx = with(density) { EditorTokens.calTarget.toPx() }
    // Board coordinates: the page scrolls, so anything keyed on the board's window position would restart the session.
    val targets = remember(board) {
        CalibrationSession.LAYOUT.map { (fx, fy) -> fx * board.width to fy * board.height }
    }
    val session = remember(targets, stylus) {
        CalibrationSession(targets, nearPx).also { s ->
            if (board.width > 0) preset.take(targets.size).forEachIndexed { i, d ->
                s.tap(targets[i].first + d.x, targets[i].second + d.y, i * CalibrationSession.REPEAT_MS * 2)
            }
        }
    }
    @Suppress("UNUSED_EXPRESSION") tick

    // Save a moment after the last change, at once when leaving.
    fun commit() {
        onSave(stylus, offset.stored()); lastSaved = offset
        if (stylus) latestStylus = offset else latestFinger = offset
    }
    LaunchedEffect(offset, stylus) {
        if (offset != lastSaved) { delay(SAVE_DEBOUNCE_MS); commit() }
    }
    fun flush() { if (offset != lastSaved) commit() }
    fun change(next: PenOffset) { offset = next; touched = true }
    LaunchedEffect(closing) { if (closing) { delay(DONE_SNACK_MS); onBack() } }

    val step = when { measuring -> 0; wrote -> 2; else -> 1 }
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.padding(horizontal = Space.s), verticalAlignment = Alignment.CenterVertically) {
                IconTapBack(onBack = { flush(); onBack() })
                Text(stringResource(R.string.settings_calibrate), style = type.headline, color = c.ink, modifier = Modifier.weight(1f))
                if (lastSaved == offset && (touched || !offset.isIdentity)) SavedChip(Modifier.padding(end = Space.m))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.screen),
                verticalArrangement = Arrangement.spacedBy(Space.l)) {
                Segmented(stylus) { flush(); stylus = it }
                DetectChip(detected)
                Steps(step)
                if (measuring) {
                    Board(session, targets, Offset.Zero, stylus,
                        Modifier.onGloballyPositioned { board = it.size; boardPos = it.positionInWindow() }
                            .pointerInteropFilter { ev ->
                                if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
                                    val i = ev.actionIndex
                                    detected = isStylus(ev, i)
                                    session.tap(ev.getX(i), ev.getY(i), ev.eventTime)
                                    if (session.done) { change(session.fit(boardPos.x, boardPos.y)); measuring = false }
                                    tick++
                                }
                                true
                            })
                } else {
                    Box(Modifier.onGloballyPositioned { padPos = it.positionInWindow() }) {
                        TryPad(stringResource(R.string.cal_try_here), offset, { padPos }, onDrawn = { wrote = true }, onTool = { detected = it })
                    }
                    TryLegend(stringResource(R.string.cal_legend_raw), stringResource(R.string.cal_legend_fixed))
                    Row(
                        Modifier.fillMaxWidth().background(c.surface, Shapes.card).padding(Space.l),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.l),
                    ) {
                        FineTunePad(listOf(stringResource(R.string.cal_up), stringResource(R.string.cal_down),
                            stringResource(R.string.cal_left), stringResource(R.string.cal_right))) { dx, dy -> change(offset.nudged(dx, dy)) }
                        Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                            Readout(stringResource(R.string.cal_horizontal), offset.shiftX(centre.x, centre.y))
                            Readout(stringResource(R.string.cal_vertical), offset.shiftY(centre.x, centre.y))
                            Text(stringResource(R.string.cal_reset_zero), style = type.label.copy(fontWeight = FontWeight.SemiBold), color = c.danger,
                                modifier = Modifier.heightIn(min = Sizes.touchMin).pressScale({ change(PenOffset.Identity) }, role = Role.Button)
                                    .padding(vertical = Space.m))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.screen, vertical = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                Button(stringResource(R.string.cal_redo), primary = false) {
                    session.reset(); change(PenOffset.Identity); measuring = true; wrote = false; tick++
                }
                Button(stringResource(R.string.cal_done), primary = true, Modifier.weight(1f)) { flush(); closing = true }
            }
        }
        if (closing) UndoSnack(stringResource(R.string.cal_applied), null, {}, {},
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = EditorTokens.actionHeight + Space.xxl))
    }
}

@Composable
private fun SavedChip(modifier: Modifier = Modifier) {
    val s = StatusColors.on
    Row(modifier.height(Space.xl + Space.xs).background(s.bg, Shapes.capsule).padding(horizontal = Space.m),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        Icon(NoteriIcons.Check, null, tint = s.fg, modifier = Modifier.size(Space.l))
        Text(stringResource(R.string.cal_chip_saved), style = NoteriTheme.type.label.copy(fontWeight = FontWeight.Bold), color = s.fg)
    }
}

@Composable
private fun Steps(current: Int) {
    val c = NoteriTheme.colors
    val labels = listOf(R.string.cal_step_tap, R.string.cal_step_fine, R.string.cal_step_try)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        labels.forEachIndexed { i, l ->
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().height(Sizes.progress).background(if (i <= current) c.accent else c.line, Shapes.capsule))
                Text(stringResource(l), style = NoteriTheme.type.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = if (i == current) c.ink else c.ink2, maxLines = 1, modifier = Modifier.padding(top = Space.s))
            }
        }
    }
}

@Composable
private fun Readout(label: String, px: Float) {
    val c = NoteriTheme.colors
    Column {
        Text(label, style = NoteriTheme.type.label, color = c.ink2)
        Text(stringResource(R.string.cal_px, CalibrationSession.signed(px)),
            style = NoteriTheme.type.title.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = c.ink)
    }
}

@Composable
private fun Segmented(stylus: Boolean, onPick: (Boolean) -> Unit) {
    val c = NoteriTheme.colors
    Row(Modifier.fillMaxWidth().background(c.surface2, Shapes.button).padding(Space.xs), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        for ((on, label) in listOf(false to R.string.cal_finger, true to R.string.cal_stylus)) {
            val sel = on == stylus
            Box(
                Modifier.weight(1f).heightIn(min = Sizes.touchMin).background(if (sel) c.surface else c.surface2, Shapes.field)
                    .pressScale({ onPick(on) }, role = Role.Tab).semantics { selected = sel; role = Role.Tab },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = Space.xs)) {
                    Text(stringResource(label), style = NoteriTheme.type.label.copy(fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (sel) c.ink else c.ink2)
                    if (!on) Text(stringResource(R.string.cal_finger_sub), style = NoteriTheme.type.caption, color = c.ink2)
                }
            }
        }
    }
}

/** Live "what the screen reports" chip, so a passive rubber-tip pen (reported as a finger) is understood. */
@Composable
private fun DetectChip(stylus: Boolean?) {
    val c = NoteriTheme.colors
    val text = when (stylus) {
        null -> stringResource(R.string.cal_detect_none)
        true -> stringResource(R.string.cal_detect, stringResource(R.string.cal_detect_stylus))
        false -> stringResource(R.string.cal_detect, stringResource(R.string.cal_detect_finger))
    }
    Text(text, style = NoteriTheme.type.label, color = c.ink2,
        modifier = Modifier.background(c.surface2, Shapes.capsule).padding(horizontal = Space.m, vertical = Space.xs))
}

@Composable
private fun Button(label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Box(
        modifier.height(EditorTokens.actionHeight).background(if (primary) c.accent else c.surface2, Shapes.button)
            .pressScale(onClick, role = Role.Button).padding(horizontal = Space.xl),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = if (primary) c.onAccent else c.ink)
    }
}

private const val SAVE_DEBOUNCE_MS = 120L
private const val DONE_SNACK_MS = 900L
