package vn.noteri.feature.editor.objects

import android.graphics.Bitmap
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/**
 * Something placed on a page: under the ink, except tape ([ObjectType.overInk]). List order is the stacking order (z). Each type lives in its own file
 * (`TextBox`, `ImageObj`, `ShapeObj`, `ArrowObj`, `MindNode`) and registers an [ObjectType] in [ObjectRegistry].
 * Objects are immutable; an edit builds a new one with the same [id].
 */
@Serializable
sealed class PageObject {
    abstract val id: Long
    abstract val locked: Boolean
    /** Opacity and group membership shared by every type (legacy "Độ mờ", "Gộp nhóm"). */
    abstract val meta: ObjMeta
    abstract fun withMeta(meta: ObjMeta): PageObject
    /** Belongs to the page itself (its ribbon, its paper, the filled bubbles): never selected, never a reason to widen an export. */
    open val ofPage: Boolean get() = false
    val alpha: Float get() = meta.alpha
    val group: Long get() = meta.group

    /** Axis-aligned bounds (left, top, right, bottom) in page points. */
    abstract fun bounds(out: FloatArray)
    /** Whether a tap at ([x],[y]) (within [pad] points) hits this object. */
    abstract fun hit(x: Float, y: Float, pad: Float): Boolean
    abstract fun transformed(t: SelTransform): PageObject
    abstract fun withId(id: Long): PageObject
    abstract fun withLocked(locked: Boolean): PageObject

    /** Main colour for recolouring, or null when the object has none (images). */
    open val colorArgb: Int? get() = null
    open fun withColor(argb: Int): PageObject = this

    /** Five sample points (centre + 4 bounds corners, 10 floats) for the lasso "mostly inside" test. */
    open fun samples(out: FloatArray) {
        val b = FloatArray(4); bounds(b)
        out[0] = (b[0] + b[2]) / 2; out[1] = (b[1] + b[3]) / 2
        out[2] = b[0]; out[3] = b[1]; out[4] = b[2]; out[5] = b[1]; out[6] = b[2]; out[7] = b[3]; out[8] = b[0]; out[9] = b[3]
    }
}

/**
 * Per-object extras. [alpha] 1 = opaque. [group] 0 = ungrouped; members share the id, [groupName] and [groupArgb]
 * (0 = no outline) so a group needs no separate table and survives undo like any other edit.
 */
@Serializable
data class ObjMeta(val alpha: Float = 1f, val group: Long = 0L, val groupName: String = "", val groupArgb: Int = 0)

/** Looks things up while objects draw (images decode lazily; nodes find their parent). */
interface ObjectContext {
    /** Bitmap of an inserted image, or null while it is still loading. */
    fun image(fileId: String): Bitmap?

    companion object {
        val None = object : ObjectContext { override fun image(fileId: String): Bitmap? = null }
    }
}

/** `pages/<n>.json`: `{"v":1,"objects":[…]}`. A broken element is dropped on read (the caller keeps a backup copy). */
object ObjectCodec {
    val json = Json { classDiscriminator = "t"; ignoreUnknownKeys = true; encodeDefaults = true }

    class Decoded(val objects: List<PageObject>, val dropped: Int)

    fun encode(list: List<PageObject>): ByteArray {
        val arr = JsonArray(list.map { json.encodeToJsonElement(PageObject.serializer(), it) })
        val root = buildJsonObject { put("v", 1); put("objects", arr) }
        return root.toString().toByteArray()
    }

    fun decode(bytes: ByteArray): Decoded {
        val root = runCatching { json.parseToJsonElement(String(bytes)).jsonObject }.getOrNull()
            ?: return Decoded(emptyList(), Int.MAX_VALUE)
        val arr = (root["objects"] as? JsonArray) ?: return Decoded(emptyList(), 0)
        var dropped = 0
        val out = ArrayList<PageObject>(arr.size)
        for (e in arr) {
            val o = runCatching { json.decodeFromJsonElement(PageObject.serializer(), e) }.getOrNull()
            if (o == null) dropped++ else out += o
        }
        return Decoded(out, dropped)
    }
}
