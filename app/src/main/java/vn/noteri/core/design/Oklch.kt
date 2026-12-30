package vn.noteri.core.design

import androidx.compose.ui.graphics.Color
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/** Perceptual lightness (0..1), chroma and hue (degrees). Used where hues must weigh the same to the eye; HSL does not do that. */
data class Oklch(val l: Float, val c: Float, val h: Float) {
    /** Nearest sRGB colour: chroma is lowered until the colour exists, lightness and hue stay. */
    fun toColor(): Color {
        var chroma = c
        while (true) {
            val rgb = linear(l, chroma, h)
            if (chroma <= 0f || rgb.all { it in -SLACK..1f + SLACK }) return Color(encode(rgb[0]), encode(rgb[1]), encode(rgb[2]))
            chroma = (chroma - CHROMA_STEP).coerceAtLeast(0f)
        }
    }

    companion object {
        private const val SLACK = 0.002f
        private const val CHROMA_STEP = 0.005f

        fun of(color: Color): Oklch {
            val r = decode(color.red); val g = decode(color.green); val b = decode(color.blue)
            val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
            val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
            val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
            val a = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
            val bb = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
            return Oklch(0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s, hypot(a, bb), (Math.toDegrees(atan2(bb, a).toDouble()).toFloat() + 360f) % 360f)
        }

        private fun linear(l: Float, c: Float, h: Float): FloatArray {
            val rad = Math.toRadians(h.toDouble()).toFloat()
            val a = c * cos(rad); val b = c * sin(rad)
            val x = (l + 0.3963377774f * a + 0.2158037573f * b).pow3()
            val y = (l - 0.1055613458f * a - 0.0638541728f * b).pow3()
            val z = (l - 0.0894841775f * a - 1.2914855480f * b).pow3()
            return floatArrayOf(
                4.0767416621f * x - 3.3077115913f * y + 0.2309699292f * z,
                -1.2684380046f * x + 2.6097574011f * y - 0.3413193965f * z,
                -0.0041960863f * x - 0.7034186147f * y + 1.7076147010f * z,
            )
        }

        private fun Float.pow3() = this * this * this
        private fun decode(v: Float) = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
        private fun encode(v: Float): Float {
            val x = v.coerceIn(0f, 1f)
            return (if (x <= 0.0031308f) x * 12.92f else 1.055f * x.pow(1f / 2.4f) - 0.055f).coerceIn(0f, 1f)
        }
    }
}
