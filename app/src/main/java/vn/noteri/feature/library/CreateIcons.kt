package vn.noteri.feature.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.roundToInt
import vn.noteri.core.design.CreateDims

/** One 3D object with its soft shadow. The shadow is larger than the icon; [left]/[top]/[width]/[height] place it in icon sizes. */
class CreateIcon(val art: ImageBitmap, val shadow: ImageBitmap, val left: Float, val top: Float, val width: Float, val height: Float)

/**
 * The renders of "Tạo mới", decoded once at the size they are shown at, shadows blurred then and never per frame.
 * [App][vn.noteri.App] calls [load] off the main thread at start, so the sheet never opens empty.
 */
object CreateIcons {
    var all: Map<CreateKind, CreateIcon>? by mutableStateOf(null)
        private set
    private var density = 0f

    @Synchronized
    fun load(context: Context) {
        val res = context.resources
        val d = res.displayMetrics.density
        if (all != null && density == d) return
        val blur = Paint().apply { maskFilter = BlurMaskFilter(CreateDims.shadowBlur.value * d, BlurMaskFilter.Blur.NORMAL) }
        all = CreateKind.entries.associateWith { kind ->
            val px = (kind.iconSize.value * d).roundToInt()
            val full = BitmapFactory.decodeResource(res, kind.icon, BitmapFactory.Options().apply { inScaled = false })
            val art = Bitmap.createScaledBitmap(full, px, px, true)
            val at = IntArray(2)
            val shadow = art.extractAlpha(blur, at)
            CreateIcon(art.asImageBitmap(), shadow.asImageBitmap(), at[0] / px.toFloat(), at[1] / px.toFloat(), shadow.width / px.toFloat(), shadow.height / px.toFloat())
        }
        density = d
    }
}
