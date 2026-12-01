package vn.noteri.feature.editor.objects

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint

/** How one object type draws itself, in page points. */
interface ObjectType<T : PageObject> {
    /** Stable id; equals the `@SerialName` of the type. */
    val id: String
    fun draw(canvas: Canvas, o: T, ctx: ObjectContext)
    /** Drawn before every object of the page (mind-map edges). */
    fun drawUnder(canvas: Canvas, all: List<PageObject>) {}
}

/** New object type = one file + one `register(...)` line below. */
object ObjectRegistry {
    private val types = LinkedHashMap<String, ObjectType<*>>()

    init {
        register(MindNodeType)
        register(ShapeType)
        register(ArrowType)
        register(ImageType)
        register(TextType)
        register(AudioMarkType)
    }

    fun register(t: ObjectType<*>) { types[t.id] = t }
    fun get(id: String): ObjectType<*>? = types[id]

    @Suppress("UNCHECKED_CAST")
    fun draw(canvas: Canvas, o: PageObject, ctx: ObjectContext) {
        val type = types[typeId(o)] as? ObjectType<PageObject> ?: return
        if (o.alpha >= OPAQUE) { type.draw(canvas, o, ctx); return }
        // Reduced opacity applies to the object as a whole (overlapping parts do not double up).
        val save = canvas.saveLayer(null, Paint().apply { alpha = (o.alpha.coerceIn(MIN_ALPHA, 1f) * 255f).toInt() })
        type.draw(canvas, o, ctx)
        canvas.restoreToCount(save)
    }

    /** Draws [objects] in list order (= z order), under-layers first, group outlines under everything. */
    fun drawAll(canvas: Canvas, objects: List<PageObject>, ctx: ObjectContext) {
        if (objects.isEmpty()) return
        drawGroupOutlines(canvas, objects)
        for (t in types.values) t.drawUnder(canvas, objects)
        for (i in objects.indices) draw(canvas, objects[i], ctx)
    }

    /** A dashed rounded frame around every group that has a colour ("Màu nhóm"). */
    private fun drawGroupOutlines(canvas: Canvas, objects: List<PageObject>) {
        if (objects.none { it.meta.groupArgb != 0 }) return
        val box = FloatArray(4); val b = FloatArray(4)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = OUTLINE_W; pathEffect = DashPathEffect(floatArrayOf(OUTLINE_DASH, OUTLINE_DASH), 0f)
        }
        for ((_, members) in objects.filter { it.group != 0L && it.meta.groupArgb != 0 }.groupBy { it.group }) {
            box[0] = Float.MAX_VALUE; box[1] = Float.MAX_VALUE; box[2] = -Float.MAX_VALUE; box[3] = -Float.MAX_VALUE
            for (m in members) {
                m.bounds(b)
                box[0] = minOf(box[0], b[0]); box[1] = minOf(box[1], b[1]); box[2] = maxOf(box[2], b[2]); box[3] = maxOf(box[3], b[3])
            }
            paint.color = members[0].meta.groupArgb
            canvas.drawRoundRect(box[0] - OUTLINE_PAD, box[1] - OUTLINE_PAD, box[2] + OUTLINE_PAD, box[3] + OUTLINE_PAD, OUTLINE_R, OUTLINE_R, paint)
        }
    }

    private const val OPAQUE = 0.995f
    private const val MIN_ALPHA = 0.05f
    private const val OUTLINE_W = 2f
    private const val OUTLINE_DASH = 8f
    private const val OUTLINE_PAD = 8f
    private const val OUTLINE_R = 10f

    fun typeId(o: PageObject): String = when (o) {
        is TextBox -> TextType.id
        is ImageObj -> ImageType.id
        is ShapeObj -> ShapeType.id
        is ArrowObj -> ArrowType.id
        is MindNode -> MindNodeType.id
        is AudioMark -> AudioMarkType.id
    }
}
