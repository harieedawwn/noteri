package vn.noteri.core.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import androidx.annotation.RawRes
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import vn.noteri.R

/** The nine UI sound slots (docs/spec/brand-and-sound.md). Nothing else in the app makes a UI sound. */
enum class UiSound(@RawRes val res: Int) {
    Tap(R.raw.ui_tap), Page(R.raw.ui_page), Open(R.raw.ui_open), Close(R.raw.ui_close), Sheet(R.raw.ui_sheet),
    Toggle(R.raw.ui_toggle), Tool(R.raw.ui_tool), Success(R.raw.ui_success), Delete(R.raw.ui_delete);

    fun play() = UiSoundPlayer.play(this)
}

/** SoundPool engine. Loaded lazily after the intro ([load]); silent until then or when the setting is off. */
object UiSoundPlayer {
    private val gate = SoundGate({ SystemClock.elapsedRealtime() })
    private var pool: SoundPool? = null
    private var audio: AudioManager? = null
    private val ids = IntArray(UiSound.entries.size)
    private val ready = BooleanArray(UiSound.entries.size)

    fun setEnabled(on: Boolean) { gate.enabled = on }
    fun setMuteInSilent(on: Boolean) { gate.muteInSilent = on }

    fun load(context: Context) {
        if (pool != null) return
        val app = context.applicationContext
        audio = app.getSystemService(AudioManager::class.java)
        val p = SoundPool.Builder().setMaxStreams(SoundGate.MAX_STREAMS)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
        p.setOnLoadCompleteListener { _, id, status ->
            if (status == 0) UiSound.entries.forEachIndexed { i, _ -> if (ids[i] == id) ready[i] = true }
        }
        UiSound.entries.forEachIndexed { i, s -> ids[i] = p.load(app, s.res, 1) }
        pool = p
    }

    fun play(slot: UiSound) {
        val p = pool ?: return
        if (!ready[slot.ordinal]) return
        gate.ringerAudible = audio?.ringerMode == AudioManager.RINGER_MODE_NORMAL
        if (!gate.allow(slot)) return
        p.play(ids[slot.ordinal], SoundGate.VOLUME, SoundGate.VOLUME, 1, 0, gate.rate())
    }
}

/**
 * Plays [slot] on a completed tap (finger lifts near where it landed). Watches in the Initial pass and consumes nothing,
 * so it sits on top of any clickable. Drags, scrolls and long presses that move stay silent.
 */
fun Modifier.soundClick(slot: UiSound = UiSound.Tap): Modifier = pointerInput(slot) {
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val up = waitForUpOrCancellation(PointerEventPass.Initial)
        if (up != null && (up.position - down.position).getDistance() <= slop) slot.play()
    }
}
