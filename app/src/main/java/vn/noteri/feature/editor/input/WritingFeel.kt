package vn.noteri.feature.editor.input

/**
 * Invisible writing-feel tuning (P18). No settings of their own: "Độ mượt nét" (0..1) moves the filter between
 * the crisp and smooth ends. Positions are screen px, time ms.
 */
object WritingFeel {
    /**
     * Live-input tuning from P18 (One Euro filter, "Bút mực" brush, micro-refine after lift). OFF since P19b: the user
     * wants the exact P17 pen feel. The code stays so nothing is lost; the pen path in [InputFeed] never reads it.
     */
    const val ENABLED = false

    // One Euro filter: strong smoothing when slow (tremor in small letters), almost none when fast (no lag).
    // Max lag when fast ≈ 1 / (2π·beta) px: 2.7 px at the default, 8 px at the smoothest.
    const val FC_MIN_CRISP = 3.5f
    const val FC_MIN_SMOOTH = 1.5f
    const val BETA_CRISP = 0.06f
    const val BETA_SMOOTH = 0.02f
    /** Cutoff of the speed estimate; high so a fast start is not held back by a slow speed estimate. */
    const val D_CUTOFF = 8f

    fun fcMin(smoothing: Float) = lerp(FC_MIN_CRISP, FC_MIN_SMOOTH, smoothing)
    fun beta(smoothing: Float) = lerp(BETA_CRISP, BETA_SMOOTH, smoothing)

    // "Bút mực" brush (page units: brush sizes and cm).
    const val PRESSURE_MIN = 0.6f
    const val PRESSURE_MAX = 1.25f
    const val PRESSURE_DAMP_MS = 40L
    /** Speeds (cm/s) between which a stroke thins from 1× to [SPEED_THIN]. */
    const val SPEED_SLOW_CM = 4f
    const val SPEED_FAST_CM = 40f
    const val SPEED_THIN = 0.85f
    const val SPEED_DAMP_MS = 30L
    /** Taper over the first ~2 mm and the last ~2 brush sizes, never below these so dots and accents stay visible. */
    const val TAPER_START_CM = 0.2f
    const val TAPER_START_MIN = 0.8f
    const val TAPER_END_SIZES = 2f
    const val TAPER_END_MIN = 0.85f

    // Micro-refine after lift.
    const val REFINE_DELAY_MS = 120L
    const val REFINE_STEP = 1.5f
    const val REFINE_CORNER_DEG = 35f
    const val REFINE_MAX_SHIFT = 0.6f
    /** "Làm gọn": the same refine with a stronger pull and a wider allowance. */
    const val NEATEN_MAX_SHIFT = 2f
    const val NEATEN_PASSES = 3

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t.coerceIn(0f, 1f)
}
