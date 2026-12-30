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
    private val cache = LruCache<String, Bitmap>(24)

    fun bitmap(v: ImageVector): Bitmap = cache.get(v.name) ?: draw(v).also { cache.put(v.name, it) }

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
