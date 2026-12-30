package vn.noteri.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.Dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.size
import androidx.glance.unit.ColorProvider

/** The app's own icons in widgets: drawn once as a small white bitmap, tinted by the launcher. */
internal object WidgetIcon {
    private const val PX = 96
    private const val POCKET_SCALE = 2.5f
    private val cache = LruCache<String, Bitmap>(24)

    fun bitmap(v: ImageVector): Bitmap = cache.get(v.name) ?: draw(v).also { cache.put(v.name, it) }

    /** Top of the folder pocket (tab falling into the body in one S-curve, like the library's), [w]×[h] dp, white. */
    fun pocket(w: Float, h: Float, tall: Boolean, density: Float): Bitmap {
        val k = minOf(density, POCKET_SCALE)
        val out = Bitmap.createBitmap((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val r = if (tall) 12f else 8f; val top = if (tall) 11f else 6f; val tab = w * 0.34f; val fall = minOf(w * 0.14f, 26f)
        val p = android.graphics.Path().apply {
            moveTo(0f, h); lineTo(0f, r); quadTo(0f, 0f, r, 0f); lineTo(tab, 0f)
            cubicTo(tab + fall * 0.55f, 0f, tab + fall * 0.45f, top, tab + fall, top)
            lineTo(w - r, top); quadTo(w, top, w, top + r); lineTo(w, h); close()
        }
        Canvas(out).apply { scale(k, k) }.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
        return out
    }

    private fun draw(v: ImageVector): Bitmap {
        val out = Bitmap.createBitmap(PX, PX, Bitmap.Config.ARGB_8888)
        val c = Canvas(out).apply { scale(PX / v.viewportWidth, PX / v.viewportHeight) }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        for (n in v.root) if (n is VectorPath) {
            val path = PathParser().addPathNodes(n.pathData).toPath().asAndroidPath()
            if (n.fill != null) { p.style = Paint.Style.FILL; c.drawPath(path, p) }
            if (n.stroke != null) { p.style = Paint.Style.STROKE; p.strokeWidth = n.strokeLineWidth; c.drawPath(path, p) }
        }
        return out
    }
}

@Composable
internal fun WidgetGlyph(v: ImageVector, tint: ColorProvider, size: Dp, description: String? = null, modifier: GlanceModifier = GlanceModifier) =
    Image(ImageProvider(WidgetIcon.bitmap(v)), description, modifier.size(size), colorFilter = ColorFilter.tint(tint))
