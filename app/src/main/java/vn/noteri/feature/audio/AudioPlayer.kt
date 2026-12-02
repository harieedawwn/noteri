package vn.noteri.feature.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

/** Plays one clip. Position updates ~30/s while playing; [seekTo]/[playFrom] work before and during playback. */
class AudioPlayer(private val scope: CoroutineScope) {
    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing
    private val _pos = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _pos
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready
    private var mp: MediaPlayer? = null
    private var tick: Job? = null
    var durationMs: Long = 0; private set
    private val _speed = MutableStateFlow(1f)
    val speed: StateFlow<Float> = _speed

    /** Playback speed (1, 1.5, 2). Applied on the next [play] when paused: setting it on a paused MediaPlayer can start it. */
    fun setSpeed(v: Float) { _speed.value = v; if (_playing.value) applySpeed() }
    private fun applySpeed() { runCatching { mp?.let { it.playbackParams = it.playbackParams.setSpeed(_speed.value) } } }

    fun load(file: File, knownDurMs: Long): Boolean {
        release()
        durationMs = knownDurMs
        return try {
            val p = MediaPlayer()
            p.setAudioAttributes(AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build())
            p.setDataSource(file.path); p.prepare()
            p.setOnCompletionListener { _playing.value = false; _pos.value = 0; tick?.cancel(); runCatching { it.seekTo(0) } }
            mp = p; _ready.value = true
            if (durationMs <= 0) durationMs = p.duration.toLong()
            true
        } catch (e: Exception) { _ready.value = false; false }
    }

    fun toggle() { if (_playing.value) pause() else play() }

    fun play() {
        val p = mp ?: return
        p.start(); _playing.value = true; if (_speed.value != 1f) applySpeed()
        tick?.cancel()
        tick = scope.launch { while (true) { _pos.value = runCatching { p.currentPosition.toLong() }.getOrDefault(0); delay(TICK_MS) } }
    }

    fun pause() { runCatching { mp?.pause() }; _playing.value = false; tick?.cancel() }

    fun seekTo(ms: Long) {
        val d = durationMs.coerceAtLeast(1)
        val t = ms.coerceIn(0, d)
        runCatching { mp?.seekTo(t.toInt()) }
        _pos.value = t
    }

    fun playFrom(ms: Long) { seekTo(ms); play() }

    fun release() {
        tick?.cancel(); _playing.value = false; _pos.value = 0; _ready.value = false
        runCatching { mp?.release() }; mp = null
    }

    private companion object { const val TICK_MS = 33L }
}
