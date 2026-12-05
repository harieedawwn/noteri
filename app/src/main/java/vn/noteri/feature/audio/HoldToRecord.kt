package vn.noteri.feature.audio

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import kotlinx.coroutines.withTimeoutOrNull
import vn.noteri.App

/** What a finished hold asks the library to open: the recorder sheet, either locked or ready to name. */
enum class RecordNext { Locked, Finish }

/** The audio tile's gesture plus the live [zone] the floating bar highlights. */
class HoldRecord(val modifier: Modifier, val zone: State<RecGesture.Zone>)

/**
 * Hold the audio tile: recording starts after 140ms, slide left to cancel, right to lock, release to stop and name.
 * A quick tap starts a hands-free (locked) recording. [openRecorder] shows the sheet that owns the running recording
 * (also used when the microphone permission is missing: the sheet asks for it). [onCancelled] fires after a slide-cancel.
 */
@Composable
fun rememberHoldRecord(openRecorder: (RecordNext) -> Unit, onCancelled: () -> Unit = {}): HoldRecord {
    val ctx = LocalContext.current
    val container = remember { (ctx.applicationContext as App).container }
    val haptic = LocalHapticFeedback.current
    val zone = remember { mutableStateOf(RecGesture.Zone.None) }
    val shift = remember { mutableStateOf(0f) }
    // Closing the sheet mid-hold (Back, swipe down) must not leave the microphone running; a hand-off to the recorder sheet is fine.
    val handedOff = remember { mutableStateOf(true) }
    DisposableEffect(Unit) { onDispose { if (!handedOff.value) container.recorder.cancel() } }
    val modifier = Modifier.pointerInput(Unit) {
        val slidePx = RecGesture.SLIDE_DP * density
        fun begin(): Boolean {
            val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            return ok && container.recorder.start(container.audio.tempFile())
        }
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val t0 = down.uptimeMillis
            val early = withTimeoutOrNull(RecGesture.HOLD_DELAY_MS) { waitForUpOrCancellation() != null }
            if (early == false) return@awaitEachGesture
            if (early == true) { // lifted before the hold delay: a quick tap locks a hands-free recording
                if (begin()) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); openRecorder(RecordNext.Locked) }
                else openRecorder(RecordNext.Locked)
                return@awaitEachGesture
            }
            val running = begin()
            handedOff.value = !running
            if (running) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            var z = RecGesture.Zone.None
            var upAt = t0
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Main)
                val ch = ev.changes.firstOrNull { it.id == down.id }
                if (ch == null) { z = RecGesture.Zone.None; upAt = Long.MAX_VALUE; break } // cancelled by the system
                if (ch.changedToUp()) { upAt = ch.uptimeMillis; break }
                ch.consume()
                val dx = (ch.position.x - down.position.x)
                shift.value = dx
                val nz = RecGesture.zone(dx / density)
                if (nz != z) { z = nz; zone.value = nz; if (nz != RecGesture.Zone.None) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            }
            zone.value = RecGesture.Zone.None; shift.value = 0f
            handedOff.value = true
            if (!running) { openRecorder(RecordNext.Locked); return@awaitEachGesture }
            // System cancel of a running recording locks it instead of losing it.
            val out = if (upAt == Long.MAX_VALUE) RecGesture.Outcome.Lock else RecGesture.release(z, upAt - t0)
            when (out) {
                RecGesture.Outcome.Cancel -> { container.recorder.cancel(); onCancelled() }
                RecGesture.Outcome.Lock -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); openRecorder(RecordNext.Locked) }
                RecGesture.Outcome.Save -> openRecorder(RecordNext.Finish)
            }
        }
    }.graphicsLayer { translationX = RecGesture.tileShiftDp(shift.value / density) * density }
    return remember { HoldRecord(modifier, zone) }
}
