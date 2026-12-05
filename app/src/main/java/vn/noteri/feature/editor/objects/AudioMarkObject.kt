package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A small play chip on a page tied to a moment of a recording: tapping it plays library audio doc [audioId] from [posMs].
 * [label] is the time text ("1:23"), kept so drawing allocates nothing.
 */
@Serializable
@SerialName("audio")
data class AudioMark(
    override val id: Long,
    val frame: Frame,
    val audioId: String,
    val posMs: Long,
    val label: String,
    val argb: Int = 0xFF3B6FD4.toInt(),
    override val locked: Boolean = false,
    override val meta: ObjMeta = ObjMeta(),
) : PageObject() {
    override fun bounds(out: FloatArray) = frame.bounds(out)
    override fun hit(x: Float, y: Float, pad: Float) = frame.contains(x, y, pad)
    override fun transformed(t: SelTransform) = copy(frame = frame.transformed(t))
    override fun withId(id: Long) = copy(id = id)
    override fun withLocked(locked: Boolean) = copy(locked = locked)
    override fun withMeta(meta: ObjMeta) = copy(meta = meta)
    override val colorArgb get() = argb
    override fun withColor(argb: Int) = copy(argb = argb)

    companion object {
        const val W = 64f
        const val H = 26f

        fun create(id: Long, cx: Float, cy: Float, audioId: String, posMs: Long): AudioMark {
            val s = posMs / 1000
            return AudioMark(id, Frame(cx - W / 2, cy - H / 2, W, H), audioId, posMs, "%d:%02d".format(s / 60, s % 60))
        }
    }
}

object AudioMarkType : ObjectType<AudioMark> {
    override val id = "audio"
    private val fillLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val fill: Paint get() = fillLocal.get()
    private val textLocal = PerThread { Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f; isFakeBoldText = true } }
    private val text: Paint get() = textLocal.get()
    private val triLocal = PerThread { Path() }
    private val tri: Path get() = triLocal.get()
    private val rectLocal = PerThread { RectF() }
    private val rect: RectF get() = rectLocal.get()

    override fun draw(canvas: Canvas, o: AudioMark, ctx: ObjectContext) {
        val f = o.frame
        rect.set(f.x, f.y, f.x + f.w, f.y + f.h)
        fill.color = o.argb
        canvas.save()
        if (f.rot != 0f) canvas.rotate(Math.toDegrees(f.rot.toDouble()).toFloat(), f.cx, f.cy)
        canvas.drawRoundRect(rect, f.h / 2, f.h / 2, fill)
        val fg = MindNodeType.onColor(o.argb)
        fill.color = fg
        val tx = f.x + 10f; val cy = f.cy
        tri.rewind(); tri.moveTo(tx, cy - 5f); tri.lineTo(tx + 8f, cy); tri.lineTo(tx, cy + 5f); tri.close()
        canvas.drawPath(tri, fill)
        text.color = fg
        canvas.drawText(o.label, tx + 14f, cy + 4.2f, text)
        canvas.restore()
    }
}
