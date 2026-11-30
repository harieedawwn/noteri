package vn.noteri.feature.editor.objects

import android.graphics.Canvas

/**
 * Page objects (text boxes, images, shapes, mind-map nodes…) arrive with P07: one file per type that registers a
 * [ObjectType] here. The page renderer draws registered objects above the ink.
 */
interface ObjectType {
    /** Stable id stored in `pages/<n>.json`. */
    val id: String
    fun draw(canvas: Canvas, json: String)
}

object ObjectRegistry {
    private val types = LinkedHashMap<String, ObjectType>()
    fun register(t: ObjectType) { types[t.id] = t }
    fun get(id: String): ObjectType? = types[id]
    val all: Collection<ObjectType> get() = types.values
}
