package vn.noteri.feature.intro

import android.graphics.Color as AColor
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

/** Logo C (assets-src/logo/logo-C.svg) as draw ops in a 512-unit space. Same geometry as res/drawable/ic_logo.xml. */
object LogoPaths {
    const val SIZE = 512f
    private fun c(hex: String) = Color(AColor.parseColor(hex))

    val tile = c("#2F4FD0")
    val paper = c("#FFFFFF")
    private val rule = c("#E4E8F4")
    private val cream = c("#FBF3DC")
    private val shade = c("#E6D8B8")
    private val gold = c("#FFD640")
    private val seam = c("#C8B994")

    private val flap by lazy {
        PathParser().parsePathString("M147 268V231A58 58 0 0 1 205 173H306A58 58 0 0 1 364 231V268Q256 346 147 268Z").toPath()
    }

    private fun DrawScope.rr(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color) =
        drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))

    /** The sheet, in its own tilted frame. [sink] = units it still sits down inside the bag (0 = final place). */
    fun DrawScope.drawPaper(sink: Float) {
        translate(0f, sink) {
            translate(165f, 101f) {
                rotate(-7.9f, Offset.Zero) {
                    rr(0f, 0f, 161f, 150f, 7f, paper)
                    for (y in 26..106 step 20) drawLine(rule, Offset(20f, y.toFloat()), Offset(141f, y.toFloat()), 3f, StrokeCap.Round)
                }
            }
        }
    }

    fun DrawScope.drawBag() {
        rr(147f, 173f, 217f, 236f, 58f, cream)
        drawPath(flap, shade)
        rr(126f, 302f, 35f, 82f, 17f, shade)
        rr(350f, 302f, 35f, 82f, 17f, shade)
        rr(243f, 288f, 29f, 32f, 9f, gold)
        drawCircle(cream, 4.5f, Offset(257f, 303f))
        rr(177f, 321f, 157f, 77f, 38f, shade)
        drawLine(seam, Offset(194f, 344f), Offset(298f, 344f), 5f, StrokeCap.Round)
        rr(302f, 337f, 24f, 23f, 6f, gold)
    }
}
