package vn.noteri.feature.editor.canvas

import android.graphics.BlendMode
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.Build

/**
 * How the highlighter layer meets what is under it (paper, PDF, photo, objects), so black text stays black:
 * light backgrounds multiply (white becomes the colour, black stays black); dark backgrounds screen with the colour
 * darkened to ~45% so dark becomes tinted and white text stays white. API 28 has no separable multiply that keeps
 * the destination under transparent pixels, so it uses DARKEN, which looks the same for a marker.
 */
object HighlightBlend {
    /** Background luminance (0..1) above which a page counts as light. */
    const val LIGHT_MIN = 0.5f
    /** Highlight colour scale on dark backgrounds. */
    const val DARK_SCALE = 0.45f

    fun isLight(luminance: Float) = luminance > LIGHT_MIN

    fun luminance(argb: Int): Float =
        (0.2126f * Color.red(argb) + 0.7152f * Color.green(argb) + 0.0722f * Color.blue(argb)) / 255f

    /** A fresh layer paint for [light] or dark backgrounds (create once, reuse). */
    fun paint(light: Boolean): Paint = Paint().apply {
        if (light) {
            if (Build.VERSION.SDK_INT >= 29) blendMode = BlendMode.MULTIPLY
            else xfermode = PorterDuffXfermode(PorterDuff.Mode.DARKEN)
        } else {
            if (Build.VERSION.SDK_INT >= 29) blendMode = BlendMode.SCREEN
            else xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(DARK_SCALE, DARK_SCALE, DARK_SCALE, 1f) })
        }
    }
}
