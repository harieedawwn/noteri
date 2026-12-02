package vn.noteri.feature.audio

/** Pure rules of the hold-to-record gesture (port of the old app's recHold). Thresholds are the legacy ones. */
object RecGesture {
    const val HOLD_DELAY_MS = 140L
    const val QUICK_TAP_MS = 320L
    const val SLIDE_DP = 56f

    enum class Zone { None, Cancel, Lock }
    enum class Outcome { Save, Cancel, Lock }

    /** Slide left ≥ 56dp cancels, right ≥ 56dp locks. */
    fun zone(dxDp: Float): Zone = when {
        dxDp <= -SLIDE_DP -> Zone.Cancel
        dxDp >= SLIDE_DP -> Zone.Lock
        else -> Zone.None
    }

    /** What lifting the finger after [heldMs] in [zone] means. A quick tap locks (hands-free). */
    fun release(zone: Zone, heldMs: Long): Outcome = when {
        zone == Zone.Cancel -> Outcome.Cancel
        zone == Zone.Lock || heldMs < QUICK_TAP_MS -> Outcome.Lock
        else -> Outcome.Save
    }

    /** The audio tile shifts with the finger, at half speed and at most 40dp. */
    fun tileShiftDp(dxDp: Float): Float = (dxDp * 0.5f).coerceIn(-40f, 40f)

    /** Pre-filled name of a new recording, e.g. "Ghi âm 2/12, 14:39". */
    fun defaultName(now: java.util.Calendar): String = "Ghi âm %d/%d, %02d:%02d".format(
        now.get(java.util.Calendar.DAY_OF_MONTH), now.get(java.util.Calendar.MONTH) + 1,
        now.get(java.util.Calendar.HOUR_OF_DAY), now.get(java.util.Calendar.MINUTE),
    )
}
