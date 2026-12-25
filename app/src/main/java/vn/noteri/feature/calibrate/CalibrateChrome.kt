package vn.noteri.feature.calibrate

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import vn.noteri.R
import vn.noteri.core.design.horizontalSafeArea
import vn.noteri.core.design.isCompactHeight
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.StatusColors
import vn.noteri.core.design.components.IconTap
import vn.noteri.core.design.components.pressScale
import vn.noteri.feature.editor.ui.GripChips
import vn.noteri.feature.editor.ui.gripName
import vn.noteri.feature.library.NameDialog

@Composable
internal fun SavedChip(modifier: Modifier = Modifier) {
    val s = StatusColors.on
    Row(modifier.height(Space.xl + Space.xs).background(s.bg, Shapes.capsule).padding(horizontal = Space.m),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
        Icon(NoteriIcons.Check, null, tint = s.fg, modifier = Modifier.size(Space.l))
        Text(stringResource(R.string.cal_chip_saved), style = NoteriTheme.type.label.copy(fontWeight = FontWeight.Bold), color = s.fg)
    }
}

@Composable
internal fun Steps(current: CalStep, tilt: Boolean) {
    val c = NoteriTheme.colors
    val steps = CalStep.entries.filter { it != CalStep.LEAN || tilt }
    val at = steps.indexOf(current)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        steps.forEachIndexed { i, s ->
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().height(Sizes.progress).background(if (i <= at) c.accent else c.line, Shapes.capsule))
                Text(stringResource(s.label), style = NoteriTheme.type.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = if (i == at) c.ink else c.ink2, maxLines = 1, modifier = Modifier.padding(top = Space.s))
            }
        }
    }
}

@Composable
internal fun Readout(label: String, px: Float) {
    val c = NoteriTheme.colors
    Column {
        Text(label, style = NoteriTheme.type.label, color = c.ink2)
        Text(stringResource(R.string.cal_px, CalibrationSession.signed(px)),
            style = NoteriTheme.type.title.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = c.ink)
    }
}

@Composable
internal fun InputTabs(stylus: Boolean, onPick: (Boolean) -> Unit) {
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

/** Live "what the screen reports" chip, so a passive rubber-tip pen (reported as a finger) is understood, and what follows from it. */
@Composable
internal fun DetectChip(stylus: Boolean?, tilt: Boolean?, flat: Boolean, missing: String?) {
    val c = NoteriTheme.colors
    val text = when (stylus) {
        null -> stringResource(R.string.cal_detect_none)
        true -> stringResource(R.string.cal_detect, stringResource(R.string.cal_detect_stylus))
        false -> stringResource(R.string.cal_detect, stringResource(R.string.cal_detect_finger))
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text(text, style = NoteriTheme.type.label, color = c.ink2,
            modifier = Modifier.background(c.surface2, Shapes.capsule).padding(horizontal = Space.m, vertical = Space.xs))
        val more = listOfNotNull(missing, if (flat) stringResource(R.string.cal_tilt_flat) else tilt?.let { stringResource(if (it) R.string.cal_tilt_yes else R.string.cal_tilt_no) })
        for (t in more) Text(t, style = NoteriTheme.type.label, color = c.ink)
    }
}

@Composable
internal fun Button(label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Box(
        modifier.height(EditorTokens.actionHeight).background(if (primary) c.accent else c.surface2, Shapes.button)
            .pressScale(onClick, role = Role.Button).padding(horizontal = Space.xl),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = NoteriTheme.type.body.copy(fontWeight = FontWeight.SemiBold), color = if (primary) c.onAccent else c.ink)
    }
}


/** Grips of this input type; the pencil renames the one in use. */
@Composable
internal fun GripRow(ink: InkSettings, stylus: Boolean, onPick: (Int) -> Unit, onRename: (Int, String) -> Unit) {
    var naming by remember { mutableStateOf(false) }
    val active = ink.grips(stylus).active
    Row(verticalAlignment = Alignment.CenterVertically) {
        GripChips(ink, stylus, onPick, Modifier.weight(1f))
        IconTap(NoteriIcons.Edit, stringResource(R.string.grip_rename), { naming = true })
    }
    if (naming) NameDialog(stringResource(R.string.grip_rename), gripName(ink, stylus, active), stringResource(R.string.save),
        { onRename(active, it.take(MAX_GRIP_NAME)); naming = false }, { naming = false })
}

/** The offset in use has nothing of its own for this rotation and grip, though another one was calibrated. */
internal fun borrowed(ink: InkSettings, stylus: Boolean): Boolean =
    ink.grips(stylus).let { g -> g.own(ink.rotation) == null && g.grips.any { it.byRotation.isNotEmpty() } }

/** Says what is missing when the offset is [borrowed]. */
@Composable
internal fun missingText(ink: InkSettings, stylus: Boolean): String? {
    if (!borrowed(ink, stylus)) return null
    val g = ink.grips(stylus)
    if (g.grips.any { ink.rotation in it.byRotation }) return stringResource(R.string.cal_missing_grip)
    val wide = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    return stringResource(if (wide) R.string.cal_missing_landscape else R.string.cal_missing_portrait)
}

internal enum class CalStep(@androidx.annotation.StringRes val label: Int) {
    TAP(R.string.cal_step_tap), LEAN(R.string.cal_step_lean), FINE(R.string.cal_step_fine), TRY(R.string.cal_step_try)
}

/**
 * Layout of the screen: one scrolling column, or in a short window (phone landscape) the controls on the left and the
 * [board] filling the right, so every target is on screen. [board] gets the size it should take.
 */
@Composable
internal fun CalibrateFrame(header: @Composable () -> Unit, controls: @Composable () -> Unit, board: @Composable (Modifier) -> Unit,
    below: @Composable () -> Unit, buttons: @Composable () -> Unit) {
    val base = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
    if (isCompactHeight()) Row(base.horizontalSafeArea()) {
        Column(Modifier.width(EditorTokens.calSide)) {
            header()
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.screen), verticalArrangement = Arrangement.spacedBy(Space.m)) { controls(); below() }
            buttons()
        }
        Box(Modifier.weight(1f).fillMaxHeight().padding(top = Space.m, end = Space.m, bottom = Space.m)) { board(Modifier.fillMaxHeight()) }
    } else Column(base) {
        header()
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Space.screen), verticalArrangement = Arrangement.spacedBy(Space.l)) {
            controls(); board(Modifier.height(EditorTokens.calBoardHeight)); below()
        }
        buttons()
    }
}

private const val MAX_GRIP_NAME = 14
