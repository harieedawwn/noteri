package vn.noteri.feature.calibrate

import android.view.MotionEvent
import android.widget.Toast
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.IconTapBack
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.model.PenOffset

/** Route entry: loads the saved offsets and saves the chosen one. */
@Composable
fun CalibrateHost(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val container = (ctx.applicationContext as App).container
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf<Pair<PenOffset, PenOffset>?>(null) }
    LaunchedEffect(Unit) { container.inkPrefs.flow.first().let { loaded = it.stylusOffset to it.fingerOffset } }
    val l = loaded ?: return Box(Modifier.fillMaxSize().background(NoteriTheme.colors.bg))
    val saved = stringResource(R.string.cal_saved)
    CalibrateContent(l.first, l.second, onBack, onSave = { stylus, offset ->
        scope.launch {
            container.inkPrefs.setOffset(stylus, offset)
            Toast.makeText(ctx, saved, Toast.LENGTH_SHORT).show()
            onBack()
        }
    })
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CalibrateContent(
    stylusSaved: PenOffset,
    fingerSaved: PenOffset,
    onBack: () -> Unit,
    onSave: (stylus: Boolean, PenOffset) -> Unit,
    /** Screenshot tests: raw hits relative to each target, applied in order. */
    preset: List<Offset> = emptyList(),
) {
    val c = NoteriTheme.colors
    val type = NoteriTheme.type
    val density = LocalDensity.current
    var stylus by remember { mutableStateOf(true) }
    var offset by remember(stylus) { mutableStateOf(if (stylus) stylusSaved else fingerSaved) }
    var board by remember { mutableStateOf(IntSize.Zero) }
    var boardPos by remember { mutableStateOf(Offset.Zero) }
    var tryPos by remember { mutableStateOf(Offset.Zero) }
    var tick by remember { mutableIntStateOf(0) }
    val nearPx = with(density) { EditorTokens.calTarget.toPx() }
    val targets = remember(board, boardPos) {
        CalibrationSession.LAYOUT.map { (fx, fy) -> boardPos.x + fx * board.width to boardPos.y + fy * board.height }
    }
    val session = remember(targets, stylus) {
        CalibrationSession(targets, nearPx).also { s ->
            if (board.width > 0) preset.take(targets.size).forEachIndexed { i, d ->
                s.tap(targets[i].first + d.x, targets[i].second + d.y, i * CalibrationSession.REPEAT_MS * 2)
            }
        }
    }
    @Suppress("UNUSED_EXPRESSION") tick
    val cx = boardPos.x + board.width / 2f; val cy = boardPos.y + board.height / 2f

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(horizontal = Space.s), verticalAlignment = Alignment.CenterVertically) {
            IconTapBack(onBack)
            Text(stringResource(R.string.settings_calibrate), style = type.headline, color = c.ink)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.l)) {
            Segmented(stylus) { stylus = it }
            Box(
                Modifier.fillMaxWidth().height(EditorTokens.calBoardHeight)
                    .then(if (c.isDark) Modifier else Modifier.shadow(Sizes.shadow, Shapes.card, ambientColor = c.ink, spotColor = c.ink))
                    .clip(Shapes.card).background(c.surface)
                    .onGloballyPositioned { board = it.size; boardPos = it.positionInWindow() }
                    .pointerInteropFilter { ev ->
                        if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
                            val i = ev.actionIndex
                            session.tap(ev.getX(i) + boardPos.x, ev.getY(i) + boardPos.y, ev.eventTime)
                            if (session.done) offset = session.fit()
                            tick++
                        }
                        true
                    },
            ) {
                GridBackground(Modifier.matchParentSize())
                Text(stringResource(if (stylus) R.string.cal_hint_stylus else R.string.cal_hint_finger), style = type.label,
                    color = c.ink2, modifier = Modifier.padding(Space.l))
                targets.forEachIndexed { i, (tx, ty) ->
                    Target(Offset(tx - boardPos.x, ty - boardPos.y), active = i == session.active, measured = i < session.active,
                        hits = session.hitsFor(i).map { Offset(it.first - tx, it.second - ty) })
                }
                Text(stringResource(R.string.cal_progress, session.measured, targets.size), style = type.label.copy(fontFeatureSettings = "tnum"),
                    color = c.ink2, modifier = Modifier.align(Alignment.BottomEnd).padding(Space.m))
            }
            Row(
                Modifier.fillMaxWidth().then(if (c.isDark) Modifier else Modifier.shadow(Sizes.shadow, Shapes.card, ambientColor = c.ink, spotColor = c.ink))
                    .background(c.surface, Shapes.card).padding(Space.l),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.l),
            ) {
                FineTunePad(listOf(stringResource(R.string.cal_up), stringResource(R.string.cal_down),
                    stringResource(R.string.cal_left), stringResource(R.string.cal_right))) { dx, dy -> offset = offset.nudged(dx, dy) }
                Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    Readout(stringResource(R.string.cal_horizontal), offset.shiftX(cx, cy))
                    Readout(stringResource(R.string.cal_vertical), offset.shiftY(cx, cy))
                }
            }
            Box(Modifier.onGloballyPositioned { tryPos = it.positionInWindow() }) {
                TryStrip(stringResource(R.string.cal_try), offset) { tryPos }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.screen, vertical = Space.l), horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            Button(stringResource(R.string.cal_redo), primary = false) { session.reset(); offset = PenOffset.Identity; tick++ }
            Button(stringResource(R.string.cal_save), primary = true, Modifier.weight(1f)) { onSave(stylus, offset.copy(enabled = true)) }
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
        for ((on, label) in listOf(true to R.string.cal_stylus, false to R.string.cal_finger)) {
            val sel = on == stylus
            Box(
                Modifier.weight(1f).heightIn(min = Sizes.touchMin).background(if (sel) c.surface else c.surface2, Shapes.field)
                    .pressScale({ onPick(on) }, role = Role.Tab).semantics { selected = sel; role = Role.Tab },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(label), style = NoteriTheme.type.label.copy(fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (sel) c.ink else c.ink2)
            }
        }
    }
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
