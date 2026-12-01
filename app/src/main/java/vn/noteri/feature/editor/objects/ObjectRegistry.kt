package vn.noteri.feature.editor.objects

import android.graphics.Canvas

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
        (types[typeId(o)] as? ObjectType<PageObject>)?.draw(canvas, o, ctx)
    }

    /** Draws [objects] in list order (= z order), under-layers first. */
    fun drawAll(canvas: Canvas, objects: List<PageObject>, ctx: ObjectContext) {
        if (objects.isEmpty()) return
        for (t in types.values) t.drawUnder(canvas, objects)
        for (i in objects.indices) draw(canvas, objects[i], ctx)
    }

    fun typeId(o: PageObject): String = when (o) {
        is TextBox -> TextType.id
        is ImageObj -> ImageType.id
        is ShapeObj -> ShapeType.id
        is ArrowObj -> ArrowType.id
        is MindNode -> MindNodeType.id
        is AudioMark -> AudioMarkType.id
    }
}
