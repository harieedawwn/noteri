package vn.noteri.feature.editor.ui

import android.view.MotionEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import vn.noteri.R
import vn.noteri.core.data.settings.InkSettings
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.model.LeanSample
import vn.noteri.core.model.OffsetSample
import vn.noteri.core.model.PenOffset
import vn.noteri.feature.calibrate.Target
import vn.noteri.feature.calibrate.isStylus
import vn.noteri.feature.editor.input.TiltAim
import vn.noteri.feature.settings.Segmented

/** "Canh nhanh": three taps on one cross move only the translation of the offset in use. */
object QuickAimMath {
    const val TAPS = 3

    /** [now] shifted so the taps land on the cross on average; its shape and tilt part stay. */
    fun moved(now: PenOffset, taps: List<LeanSample>): PenOffset {
        val k = now.activeTilt
        val dx = taps.map { it.tap.x - now.mapX(it.tap.rawX, it.tap.rawY) - (k?.dx(it.hx, it.hy) ?: 0f) }.average().toFloat()
        val dy = taps.map { it.tap.y - now.mapY(it.tap.rawX, it.tap.rawY) - (k?.dy(it.hx, it.hy) ?: 0f) }.average().toFloat()
        // A switched-off or empty offset does nothing now, so it starts from zero.
        return (if (now.enabled) now else PenOffset.Identity).nudged(dx, dy)
    }
}

/** The cross over the middle of the page. It takes every touch until three taps are in or it is cancelled. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun QuickAim(ink: InkSettings, onDone: (stylus: Boolean, PenOffset) -> Unit, onCancel: () -> Unit) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var stylus by remember { mutableStateOf(false) }
    var taps by remember { mutableStateOf(emptyList<LeanSample>()) }
    val near = with(LocalDensity.current) { EditorTokens.calTarget.toPx() }
    val cross = Offset(box.width / 2f, box.height * CROSS_Y)
    Box(Modifier.fillMaxSize().onGloballyPositioned { box = it.size; origin = it.positionInWindow() }.testTag("quick-aim")) {
        Box(Modifier.matchParentSize().pointerInteropFilter { ev ->
            if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
                val pen = isStylus(ev)
                // Far from the cross = a palm or a slip, not an aim. Another input type starts over.
                if ((Offset(ev.x, ev.y) - cross).getDistance() <= near * REACH) {
                    val s = LeanSample(OffsetSample(ev.x + origin.x, ev.y + origin.y, cross.x + origin.x, cross.y + origin.y), TiltAim.leanX(ev, 0), TiltAim.leanY(ev, 0))
                    taps = if (pen == stylus) taps + s else listOf(s)
                    stylus = pen
                    if (taps.size == QuickAimMath.TAPS) onDone(pen, QuickAimMath.moved(if (pen) ink.stylusOffset else ink.fingerOffset, taps))
                }
            }
            true
        })
        if (box != IntSize.Zero) Target(cross, active = true, measured = false, hits = taps.map { Offset(it.tap.rawX, it.tap.rawY) - origin - cross })
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = Space.l).surface(Shapes.capsule, flat = false).heightIn(min = Sizes.touch).padding(horizontal = Space.l),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.l),
        ) {
            Text(stringResource(R.string.aim_hint, QuickAimMath.TAPS - taps.size), style = NoteriTheme.type.label, color = NoteriTheme.colors.ink)
            PanelAction(stringResource(R.string.cancel), onClick = onCancel)
        }
    }
}

/** "Kiểu cầm": one tap switches the saved offset to the way the pen is held now. */
@Composable
fun GripChips(ink: InkSettings, stylus: Boolean, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val g = ink.grips(stylus)
    Segmented(g.grips.indices.map { it to gripName(ink, stylus, it) }, g.active, onPick, modifier)
}

@Composable
fun gripName(ink: InkSettings, stylus: Boolean, i: Int): String = ink.grips(stylus).grips[i].name.ifEmpty {
    stringResource(when (i) { 0 -> R.string.grip_desk; 1 -> R.string.grip_lying; else -> R.string.grip_rest })
}

/** Slightly above the middle, clear of a bottom dock and of the hand. */
private const val CROSS_Y = 0.42f
/** Taps count within this many target sizes of the cross. */
private const val REACH = 1.5f
