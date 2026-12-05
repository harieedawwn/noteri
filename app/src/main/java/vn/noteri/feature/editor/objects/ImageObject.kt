package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.cos
import kotlin.math.sin

/** Visible part of an image as fractions of the source bitmap. */
@Serializable
data class Crop(val l: Float = 0f, val t: Float = 0f, val r: Float = 1f, val b: Float = 1f) {
    val w get() = r - l
    val h get() = b - t
}

/** A picture stored as `images/<fileId>.webp`. [frame] is the size of the VISIBLE (cropped) part. */
@Serializable
@SerialName("image")
data class ImageObj(
    override val id: Long,
    val frame: Frame,
    val fileId: String,
    val flipX: Boolean = false,
    val flipY: Boolean = false,
    val crop: Crop = Crop(),
    override val locked: Boolean = false,
    override val meta: ObjMeta = ObjMeta(),
) : PageObject() {
    override fun bounds(out: FloatArray) = frame.bounds(out)
    override fun hit(x: Float, y: Float, pad: Float) = frame.contains(x, y, pad)
    override fun transformed(t: SelTransform) = copy(frame = frame.transformed(t))
    override fun withId(id: Long) = copy(id = id)
    override fun withLocked(locked: Boolean) = copy(locked = locked)
    override fun withMeta(meta: ObjMeta) = copy(meta = meta)

    fun flippedH() = copy(flipX = !flipX)
    fun flippedV() = copy(flipY = !flipY)

    /**
     * Crops to [n] (fractions of the SOURCE). The visible pixels keep their size and position on the page: the frame
     * shrinks/grows and its centre moves along the (rotated, flipped) local axes.
     */
    fun cropped(n: Crop): ImageObj {
        if (n.w <= 0.02f || n.h <= 0.02f) return this
        val fullW = frame.w / crop.w; val fullH = frame.h / crop.h
        var lx = ((n.l + n.r) / 2 - (crop.l + crop.r) / 2) * fullW
        var ly = ((n.t + n.b) / 2 - (crop.t + crop.b) / 2) * fullH
        if (flipX) lx = -lx
        if (flipY) ly = -ly
        val c = cos(frame.rot); val s = sin(frame.rot)
        val ncx = frame.cx + lx * c - ly * s
        val ncy = frame.cy + lx * s + ly * c
        val nw = n.w * fullW; val nh = n.h * fullH
        return copy(frame = Frame(ncx - nw / 2, ncy - nh / 2, nw, nh, frame.rot), crop = n)
    }
}

object ImageType : ObjectType<ImageObj> {
    override val id = "image"
    private val paintLocal = PerThread { Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG) }
    private val paint: Paint get() = paintLocal.get()
    private val holeLocal = PerThread { Paint().apply { style = Paint.Style.STROKE; strokeWidth = 1f; color = 0xFFB8BCC6.toInt() } }
    private val hole: Paint get() = holeLocal.get()
    private val fillLocal = PerThread { Paint().apply { color = 0x22808890 } }
    private val fill: Paint get() = fillLocal.get()
    private val srcLocal = PerThread { Rect() }
    private val src: Rect get() = srcLocal.get()
    private val dstLocal = PerThread { RectF() }
    private val dst: RectF get() = dstLocal.get()

    override fun draw(canvas: Canvas, o: ImageObj, ctx: ObjectContext) {
        val f = o.frame
        canvas.save()
        canvas.translate(f.cx, f.cy)
        canvas.rotate(Math.toDegrees(f.rot.toDouble()).toFloat())
        canvas.scale(if (o.flipX) -1f else 1f, if (o.flipY) -1f else 1f)
        dst.set(-f.w / 2, -f.h / 2, f.w / 2, f.h / 2)
        val bmp = ctx.image(o.fileId)
        if (bmp == null) {
            canvas.drawRect(dst, fill); canvas.drawRect(dst, hole)
        } else {
            src.set((o.crop.l * bmp.width).toInt(), (o.crop.t * bmp.height).toInt(),
                (o.crop.r * bmp.width).toInt().coerceAtLeast(1), (o.crop.b * bmp.height).toInt().coerceAtLeast(1))
            canvas.drawBitmap(bmp, src, dst, paint)
        }
        canvas.restore()
    }
}
