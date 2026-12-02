package vn.noteri.core.sound

import kotlin.random.Random

/** Pure rule set for UI sounds: setting, ringer mode, per-slot rate limit, pitch jitter. No Android types, so it is unit-tested. */
class SoundGate(private val now: () -> Long, private val random: Random = Random.Default) {
    var enabled = true
    var ringerAudible = true
    /** Setting "Im khi máy để im lặng"; off by default, so UI sounds follow the media volume only. */
    var muteInSilent = false
    private val last = LongArray(UiSound.entries.size) { Long.MIN_VALUE / 2 }

    /** True when [slot] may play now; records the play. */
    fun allow(slot: UiSound): Boolean {
        if (!enabled || (muteInSilent && !ringerAudible)) return false
        val t = now()
        if (t - last[slot.ordinal] < MIN_GAP_MS) return false
        last[slot.ordinal] = t
        return true
    }

    /** Playback rate 0.97..1.03. */
    fun rate(): Float = MIN_RATE + random.nextFloat() * (MAX_RATE - MIN_RATE)

    companion object {
        const val MIN_GAP_MS = 50L
        const val MIN_RATE = 0.97f
        const val MAX_RATE = 1.03f
        const val VOLUME = 0.6f
        const val MAX_STREAMS = 4
    }
}
