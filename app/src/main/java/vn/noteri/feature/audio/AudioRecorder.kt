package vn.noteri.feature.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

/** A finished recording waiting to become a library doc. */
class Recording(val file: File, val durMs: Long, val wave: List<Int>)

/**
 * AAC `.m4a` recorder with pause/resume. One instance per app ([vn.noteri.AppContainer.recorder]) so the create sheet's
 * hold-to-record and the recorder sheet share state. The amplitude sampler runs every [SAMPLE_MS] only while recording.
 */
class AudioRecorder(private val context: Context, private val scope: CoroutineScope) {
    enum class State { Idle, Recording, Paused }

    private val _state = MutableStateFlow(State.Idle)
    val state: StateFlow<State> = _state
    private val _elapsed = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsed
    /** Last [LIVE_BARS] levels, newest last, 0..1: what the live waveform draws. */
    private val _live = MutableStateFlow(FloatArray(LIVE_BARS))
    val live: StateFlow<FloatArray> = _live

    private var rec: MediaRecorder? = null
    private var file: File? = null
    private var job: Job? = null
    private val levels = ArrayList<Float>(1024)
    private var doneMs = 0L
    private var segStart = 0L

    /** Starts a new recording into [out]. Returns false when the microphone is busy or unavailable. */
    fun start(out: File): Boolean {
        if (_state.value != State.Idle) return false
        out.parentFile?.mkdirs()
        val r = if (android.os.Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(BITRATE); r.setAudioSamplingRate(SAMPLE_RATE); r.setAudioChannels(1)
            r.setOutputFile(out.path)
            r.prepare(); r.start()
            rec = r; file = out; levels.clear(); doneMs = 0; segStart = SystemClock.elapsedRealtime()
            _live.value = FloatArray(LIVE_BARS); _elapsed.value = 0
            _state.value = State.Recording
            sample()
            true
        } catch (e: Exception) {
            runCatching { r.release() }
            out.delete()
            false
        }
    }

    fun pause() {
        if (_state.value != State.Recording) return
        runCatching { rec?.pause() }
        doneMs += SystemClock.elapsedRealtime() - segStart
        _elapsed.value = doneMs
        _state.value = State.Paused
        job?.cancel()
    }

    fun resume() {
        if (_state.value != State.Paused) return
        runCatching { rec?.resume() }
        segStart = SystemClock.elapsedRealtime()
        _state.value = State.Recording
        sample()
    }

    /** Stops and returns the recording, or null when nothing usable was captured (the file is deleted). */
    fun stop(): Recording? {
        val f = file ?: return null
        if (_state.value == State.Recording) doneMs += SystemClock.elapsedRealtime() - segStart
        job?.cancel()
        val ok = runCatching { rec?.stop() }.isSuccess
        runCatching { rec?.release() }
        rec = null; file = null
        _state.value = State.Idle; _elapsed.value = 0
        if (!ok || doneMs < MIN_MS || !f.exists() || f.length() == 0L) { f.delete(); return null }
        return Recording(f, doneMs, Waveform.fromLevels(levels))
    }

    /** Throws the recording away. */
    fun cancel() {
        val f = file
        job?.cancel()
        runCatching { rec?.stop() }; runCatching { rec?.release() }
        rec = null; file = null
        _state.value = State.Idle; _elapsed.value = 0
        f?.delete()
    }

    private fun sample() {
        job?.cancel()
        job = scope.launch {
            while (true) {
                val a = (rec?.maxAmplitude ?: 0) / MAX_AMP
                levels += a * MAX_AMP
                val cur = _live.value
                val next = FloatArray(LIVE_BARS)
                System.arraycopy(cur, 1, next, 0, LIVE_BARS - 1)
                next[LIVE_BARS - 1] = a.coerceIn(0f, 1f)
                _live.value = next
                _elapsed.value = doneMs + SystemClock.elapsedRealtime() - segStart
                delay(SAMPLE_MS)
            }
        }
    }

    companion object {
        const val SAMPLE_MS = 60L
        const val LIVE_BARS = 56
        const val MIN_MS = 800L
        private const val BITRATE = 96_000
        private const val SAMPLE_RATE = 44_100
        private const val MAX_AMP = 32767f
    }
}
