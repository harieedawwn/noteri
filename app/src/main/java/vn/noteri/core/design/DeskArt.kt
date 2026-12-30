package vn.noteri.core.design

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.R
import java.nio.ByteBuffer

/**
 * The ink wash. `desk_ink.webp` holds two grey masks one above the other (travelling pigment, dense pigment; made by
 * `assets-src/desk/ink.py`), so every look tints the same picture and nothing is computed while scrolling.
 *
 * [of] gives the mixed, dithered, opaque picture of one look once it is ready: one texture to draw. Until then (and in the small
 * previews) the two masks are tinted by the GPU, which looks the same, so a colour change never flashes.
 */
object DeskArt {
    const val WIDTH = 720
    const val HEIGHT = 1200
    private const val MINI = 4

    class Masks(val edgeBytes: ByteArray, val coreBytes: ByteArray) {
        val edge = alpha(edgeBytes, WIDTH, HEIGHT)
        val core = alpha(coreBytes, WIDTH, HEIGHT)
        val miniEdge = alpha(shrink(edgeBytes), WIDTH / MINI, HEIGHT / MINI)
        val miniCore = alpha(shrink(coreBytes), WIDTH / MINI, HEIGHT / MINI)
    }

    @Immutable private data class Key(val bg: Color, val ink: DeskInk)
    private class Ready(val key: Key, val image: ImageBitmap)

    @Volatile private var masks: Masks? = null
    @Volatile private var ready: Ready? = null

    /** Called while the splash is up, so the first frame already has its desk. */
    suspend fun warm(res: Resources, look: ThemeLook) {
        val ink = look.ink ?: return
        withContext(Dispatchers.Default) { load(res); mix(look.colors.bg, ink) }
    }

    /** The masks; decodes them (a few ms) when a screen outside the main activity comes first. */
    @Synchronized fun load(res: Resources): Masks = masks ?: run {
        val o = BitmapFactory.Options().apply { inScaled = false }
        val src = BitmapFactory.decodeResource(res, R.drawable.desk_ink, o)
        val row = IntArray(WIDTH)
        fun read(from: Int) = ByteArray(WIDTH * HEIGHT).also { out ->
            for (y in 0 until HEIGHT) {
                src.getPixels(row, 0, WIDTH, 0, from + y, WIDTH, 1)
                for (x in 0 until WIDTH) out[y * WIDTH + x] = (row[x] shr 8 and 0xFF).toByte()
            }
        }
        Masks(read(0), read(HEIGHT)).also { src.recycle(); masks = it }
    }

    fun of(bg: Color, ink: DeskInk): ImageBitmap? = ready?.takeIf { it.key == Key(bg, ink) }?.image

    /** Mixes the picture for one look (≈10 ms, off the main thread). Random rounding hides the steps a slow gradient would show. */
    fun mix(bg: Color, ink: DeskInk): ImageBitmap? {
        of(bg, ink)?.let { return it }
        val m = masks ?: return null
        val px = IntArray(WIDTH * HEIGHT)
        val ea = ink.edge.alpha / 255f; val ca = ink.core.alpha / 255f
        val b = rgb(bg); val e = rgb(ink.edge); val c = rgb(ink.core)
        var seed = 0x2545F491
        for (i in px.indices) {
            val ke = (m.edgeBytes[i].toInt() and 0xFF) * ea
            val kc = (m.coreBytes[i].toInt() and 0xFF) * ca
            seed = seed xor (seed shl 13); seed = seed xor (seed ushr 17); seed = seed xor (seed shl 5)
            // Two uniform samples added: a grain of about one step, the same on every channel, so it stays neutral.
            val grain = ((seed and 0xFFFF) + (seed ushr 16)) / 65536f - 0.5f
            var v = OPAQUE
            for (k in 0..2) {
                val wet = b[k] + (e[k] - b[k]) * ke
                val x = (wet + (c[k] - wet) * kc + if (ke > 0f || kc > 0f) grain else 0.5f).toInt().coerceIn(0, 255)
                v = v or (x shl (16 - 8 * k))
            }
            px[i] = v
        }
        val bmp = Bitmap.createBitmap(px, WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        bmp.setHasAlpha(false); bmp.prepareToDraw()
        return bmp.asImageBitmap().also { ready = Ready(Key(bg, ink), it) }
    }

    private const val OPAQUE = 0xFF shl 24
    private fun rgb(c: Color) = floatArrayOf(c.red * 255f, c.green * 255f, c.blue * 255f)

    private fun alpha(bytes: ByteArray, w: Int, h: Int): ImageBitmap =
        Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8).apply { copyPixelsFromBuffer(ByteBuffer.wrap(bytes)); prepareToDraw() }.asImageBitmap()

    private fun shrink(src: ByteArray): ByteArray {
        val w = WIDTH / MINI; val h = HEIGHT / MINI
        return ByteArray(w * h) { i ->
            var sum = 0
            for (dy in 0 until MINI) for (dx in 0 until MINI) sum += src[((i / w) * MINI + dy) * WIDTH + (i % w) * MINI + dx].toInt() and 0xFF
            (sum / (MINI * MINI)).toByte()
        }
    }
}
