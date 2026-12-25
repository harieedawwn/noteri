package vn.noteri.core.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * Colours of the "Tạo mới" sheet (P32), derived from the current theme instead of fixed hex: six kind tints spread
 * around the OKLCH hue wheel starting at the accent hue, so every palette gets its own set, yet the six stay apart.
 * Lightness and chroma follow the tone (Sáng darker tints, Dịu/Tối lighter ones). The art's slate and paper lines
 * are a near-neutral of the same hue.
 */
@Immutable
data class CreateTones(
    val page: Color, val audio: Color, val note: Color, val pdf: Color, val image: Color, val folder: Color, val text: Color,
    val noteSheet: Color, val slate: Color, val paperLine: Color,
)

object CreateToneMath {
    /** Hue offsets (degrees) from the accent hue: page, audio, note, pdf, image, folder, text. */
    private val OFFSETS = floatArrayOf(0f, 60f, 120f, 180f, 240f, 300f, 30f)

    fun tones(c: NoteriColors): CreateTones {
        val h = hueOf(c.accent)
        // Dim (grey desk) sits between: its surface is lighter than Tối's.
        val dim = c.isDark && c.surface.lum() > DIM_SURFACE
        val l = when { !c.isDark -> 0.62f; dim -> 0.80f; else -> 0.76f }
        val ch = if (c.isDark) 0.12f else 0.15f
        fun at(i: Int) = oklch(l, ch, h + OFFSETS[i])
        return CreateTones(
            page = at(0), audio = at(1), note = at(2), pdf = at(3), image = at(4), folder = at(5), text = at(6),
            noteSheet = oklch(0.93f, 0.06f, h + OFFSETS[2]),
            slate = oklch(if (c.isDark) 0.42f else 0.30f, 0.025f, h),
            paperLine = oklch(0.78f, 0.015f, h),
        )
    }

    fun hueOf(color: Color): Float {
        val lab = toOklab(color)
        val deg = Math.toDegrees(atan2(lab[2], lab[1]).toDouble()).toFloat()
        return if (hypot(lab[1], lab[2]) < 0.02f) 260f else (deg + 360f) % 360f
    }

    /** OKLCH → sRGB, reducing chroma until the colour fits the gamut. */
    fun oklch(l: Float, c: Float, hDeg: Float): Color {
        var ch = c
        val rad = Math.toRadians(hDeg.toDouble())
        repeat(20) {
            val rgb = oklabToLinear(l, ch * cos(rad).toFloat(), ch * sin(rad).toFloat())
            if (rgb.all { it in -0.0005f..1.0005f }) return Color(enc(rgb[0]), enc(rgb[1]), enc(rgb[2]))
            ch *= 0.85f
        }
        val g = oklabToLinear(l, 0f, 0f)
        return Color(enc(g[0]), enc(g[1]), enc(g[2]))
    }

    fun toOklab(color: Color): FloatArray {
        val r = dec(color.red); val g = dec(color.green); val b = dec(color.blue)
        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
        return floatArrayOf(
            0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s,
            1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s,
            0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s,
        )
    }

    private fun oklabToLinear(lL: Float, a: Float, b: Float): FloatArray {
        val l = (lL + 0.3963377774f * a + 0.2158037573f * b).let { it * it * it }
        val m = (lL - 0.1055613458f * a - 0.0638541728f * b).let { it * it * it }
        val s = (lL - 0.0894841775f * a - 1.2914855480f * b).let { it * it * it }
        return floatArrayOf(
            4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s,
            -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s,
            -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s,
        )
    }

    private fun dec(v: Float) = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    private fun enc(v: Float): Float {
        val x = v.coerceIn(0f, 1f)
        return if (x <= 0.0031308f) x * 12.92f else 1.055f * x.pow(1f / 2.4f) - 0.055f
    }
    private fun Color.lum() = 0.2126f * dec(red) + 0.7152f * dec(green) + 0.0722f * dec(blue)
    private const val DIM_SURFACE = 0.04f
}

/** The create-sheet tones for the current theme. */
@Composable
fun rememberCreateTones(): CreateTones {
    val c = NoteriTheme.colors
    return remember(c) { CreateToneMath.tones(c) }
}
