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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.IconTapBack
import vn.noteri.core.design.components.UndoSnack
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.model.LeanSample
import vn.noteri.core.model.PenGrips
import vn.noteri.core.model.PenOffset
import vn.noteri.feature.editor.input.TiltAim
import vn.noteri.feature.editor.ui.PanelAction
import vn.noteri.feature.settings.SettingsSwitch

/**
 * Route entry. Every change is saved at once ([onSave] runs on the app scope, so it survives leaving the screen);
 * the editor and settings read the same flow, so the new offset is live without a restart.
 */
@Composable
fun CalibrateHost(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val container = (ctx.applicationContext as App).container
    val prefs = container.inkPrefs
    val ink = prefs.flow.collectAsState(null).value ?: return Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg))
    var tab by rememberSaveable { mutableStateOf(ink.stylusSeen) }
    // Another rotation or grip = another offset: the screen starts over with that one.
    key(ink.rotation, ink.stylusGrips.active, ink.fingerGrips.active) {
        CalibrateContent(ink.stylusOffset, ink.fingerOffset, onBack, onSave = { stylus, offset ->
            container.appScope.launch { prefs.setOffset(stylus, offset) }
        }, ink = ink, startStylus = tab, onTab = { tab = it },
            onGrips = { stylus, change -> container.appScope.launch { prefs.editGrips(stylus, change) } })
    }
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
    /** Grips and rotation; null hides them (tests). */
    ink: InkSettings? = null,
    startStylus: Boolean = false,
    onTab: (Boolean) -> Unit = {},
    onGrips: (stylus: Boolean, (PenGrips) -> PenGrips) -> Unit = { _, _ -> },
    /** Screenshot tests: open on the tilt step with this live lean. */
    leanPreset: Pair<LeanSession, Offset>? = null,
) {
    val c = NoteriTheme.colors
    val type = NoteriTheme.type
    val density = LocalDensity.current
    var stylus by remember { mutableStateOf(startStylus) }
    var detected by remember { mutableStateOf<Boolean?>(null) }
    // What each tab last saved: switching tabs must show these, not the values the screen was opened with.
    var latestStylus by remember { mutableStateOf(stylusSaved) }
    var latestFinger by remember { mutableStateOf(fingerSaved) }
    var offset by remember(stylus) { mutableStateOf(if (stylus) latestStylus else latestFinger) }
    var lastSaved by remember(stylus) { mutableStateOf(offset) }
    var touched by remember { mutableStateOf(false) }
    var measuring by remember(stylus) { mutableStateOf(startStep?.let { it == 0 } ?: (offset.isIdentity || (ink != null && borrowed(ink, stylus)))) }
    var wrote by remember(stylus) { mutableStateOf(startStep == 2) }
    var leaning by remember(stylus) { mutableStateOf(leanPreset?.first) }
    /** Whether the pen reports tilt; null until it has touched all five targets. */
    var tiltKnown by remember(stylus) { mutableStateOf(if (offset.tilt != null || leanPreset != null) true else null) }
    /** The tilt step ended without a correction. */
    var flat by remember(stylus) { mutableStateOf(false) }
    val leans = remember(stylus) { arrayOfNulls<Offset>(CalibrationSession.LAYOUT.size) }
    val pxPerMm = LocalContext.current.resources.displayMetrics.xdpi / MM_PER_INCH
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

    /** Five targets done: v1 is ready; a pen that reports tilt goes on to the four leans. */
    fun measured() {
        val base = session.fit(boardPos.x, boardPos.y)
        val five = session.samples(boardPos.x, boardPos.y).mapIndexed { i, s -> LeanSample(s, leans[i]?.x ?: 0f, leans[i]?.y ?: 0f) }
        change(base); measuring = false
        tiltKnown = stylus && LeanSession.reportsTilt(five)
        if (tiltKnown == true) leaning = LeanSession(base, five, pxPerMm)
    }
    fun leaned(s: LeanSession) {
        val t = s.fit()
        if (t != null) change(offset.copy(tilt = t)) else flat = true
        leaning = null
    }

    val step = when { leaning != null -> CalStep.LEAN; measuring -> CalStep.TAP; wrote -> CalStep.TRY; else -> CalStep.FINE }
    Box(Modifier.fillMaxSize().background(c.bg)) {
        CalibrateFrame(header = {
            Row(Modifier.padding(horizontal = Space.s), verticalAlignment = Alignment.CenterVertically) {
                IconTapBack(onBack = { flush(); onBack() })
                Text(stringResource(R.string.settings_calibrate), style = type.headline, color = c.ink, modifier = Modifier.weight(1f))
                if (lastSaved == offset && (touched || (!offset.isIdentity && (ink == null || !borrowed(ink, stylus))))) SavedChip(Modifier.padding(end = Space.m))
            }
        }, controls = {
            InputTabs(stylus) { flush(); stylus = it; onTab(it) }
            if (ink != null) GripRow(ink, stylus, onPick = { i -> flush(); onGrips(stylus) { it.use(i) } }, onRename = { i, n -> onGrips(stylus) { it.renamed(i, n) } })
            DetectChip(detected, if (detected == false) false else tiltKnown, flat, ink?.let { missingText(it, stylus) }?.takeIf { !touched })
            Steps(step, tilt = stylus && tiltKnown == true)
        }, board = { room ->
            val lean = leaning
            if (lean != null) {
                LeanBoard(lean, onDone = { leaned(lean) }, live = leanPreset?.second, room)
            } else if (measuring) {
                Board(session, targets, Offset.Zero, stylus,
                    Modifier.onGloballyPositioned { board = it.size; boardPos = it.positionInWindow() }
                        .pointerInteropFilter { ev ->
                            if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
                                val i = ev.actionIndex
                                detected = isStylus(ev, i)
                                session.tap(ev.getX(i), ev.getY(i), ev.eventTime)
                                leans[session.measured - 1] = Offset(TiltAim.leanX(ev, i), TiltAim.leanY(ev, i))
                                if (session.done) measured()
                                tick++
                            }
                            true
                        }, room)
            } else {
                Box(Modifier.onGloballyPositioned { padPos = it.positionInWindow() }) {
                    TryPad(stringResource(R.string.cal_try_here), offset, { padPos }, onDrawn = { wrote = true }, onTool = { detected = it }, size = room)
                }
            }
        }, below = {
            if (leaning != null) PanelAction(stringResource(R.string.cal_lean_skip)) { leaning = null }
            else if (!measuring) {
                offset.tilt?.let { t ->
                    Row(Modifier.fillMaxWidth().background(c.surface, Shapes.card).padding(horizontal = Space.l, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.cal_tilt_switch), style = type.body, color = c.ink, modifier = Modifier.weight(1f))
                        SettingsSwitch(t.on) { change(offset.copy(tilt = t.copy(on = it))) }
                    }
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
        }, buttons = {
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.screen, vertical = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
                Button(stringResource(R.string.cal_redo), primary = false) {
                    session.reset(); change(PenOffset.Identity); measuring = true; leaning = null; flat = false; wrote = false; tick++
                }
                Button(stringResource(R.string.cal_done), primary = true, Modifier.weight(1f)) { flush(); closing = true }
            }
        })
        if (closing) UndoSnack(stringResource(R.string.cal_applied), null, {}, {},
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = EditorTokens.actionHeight + Space.xxl))
    }
}

private const val SAVE_DEBOUNCE_MS = 120L
private const val MM_PER_INCH = 25.4f
private const val DONE_SNACK_MS = 900L
