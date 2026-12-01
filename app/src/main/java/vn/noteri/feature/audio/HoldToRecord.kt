package vn.noteri.feature.audio

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import vn.noteri.App

/** A short press calls [onTap]; holding past the system long-press time calls `onHold(true)`, releasing `onHold(false)`. */
fun Modifier.tapOrHold(onTap: () -> Unit, onHold: (Boolean) -> Unit): Modifier = pointerInput(onTap, onHold) {
    awaitEachGesture {
        awaitFirstDown()
        when (withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() != null }) {
            true -> onTap()
            false -> Unit // cancelled (scrolled away)
            null -> { onHold(true); waitForUpOrCancellation(); onHold(false) }
        }
    }
}

/**
 * Quick record from the create sheet: hold to record, release to save as a new audio doc in [folderId].
 * Without the microphone permission a hold falls back to [openSheet] (the recorder sheet asks for it).
 * [onSaved] gets the new doc id once saved.
 */
@Composable
fun rememberQuickRecord(folderId: String?, openSheet: () -> Unit, onSaved: (String) -> Unit): (Boolean) -> Unit {
    val ctx = LocalContext.current
    val container = remember { (ctx.applicationContext as App).container }
    val scope = rememberCoroutineScope()
    return remember(folderId) {
        { down: Boolean ->
            val rec = container.recorder
            if (down) {
                val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (!ok || !rec.start(container.audio.tempFile())) openSheet()
            } else if (rec.state.value != AudioRecorder.State.Idle) {
                val r = rec.stop()
                if (r != null) scope.launch { onSaved(container.audio.saveRecording(r, folderId)) }
            }
        }
    }
}
