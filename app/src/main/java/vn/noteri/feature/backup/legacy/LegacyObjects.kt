package vn.noteri.feature.backup.legacy

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import vn.noteri.feature.editor.objects.Frame
import vn.noteri.feature.editor.objects.ImageObj
import vn.noteri.feature.editor.objects.MindNode
import vn.noteri.feature.editor.objects.PageObject
import vn.noteri.feature.editor.objects.TextBox
import java.io.File
import java.util.Base64

/**
 * Maps the old app's `objs`/`edges` to [PageObject]s: `text` and `note` -> [TextBox], `img` -> [ImageObj]
 * (the data URI is decoded into `images/<id>.webp`), `node` -> [MindNode] whose parent comes from the first edge into it.
 * `group` and anything unknown stay only in `0.legacy.json`.
 */
object LegacyObjects {
    fun convert(objs: JsonArray, edges: JsonArray, dir: File): List<PageObject> {
        val ids = HashMap<String, Long>()
        objs.forEachIndexed { i, e -> (e as? JsonObject)?.let { o -> str(o, "id")?.let { ids[it] = i + 1L } } }
        val parent = HashMap<Long, Long>()
        for (e in edges) {
            val o = e as? JsonObject ?: continue
            val a = ids[str(o, "a")] ?: continue; val b = ids[str(o, "b")] ?: continue
            parent.putIfAbsent(b, a)
        }
        val out = ArrayList<PageObject>()
        for (e in objs) {
            val o = e as? JsonObject ?: continue
            val id = ids[str(o, "id")] ?: continue
            val frame = Frame(num(o, "x"), num(o, "y"), num(o, "w").coerceAtLeast(1f), num(o, "h").coerceAtLeast(1f), num(o, "r"))
            val locked = (o["lock"] as? JsonPrimitive)?.booleanOrNull == true || str(o, "lock") == "1" || num(o, "lock") == 1f
            val text = str(o, "txt").orEmpty()
            val fs = num(o, "fs").takeIf { it > 0 } ?: 18f
            when (str(o, "k")) {
                "text", "note" -> out += TextBox(id, frame, text, LegacyColor.parse(str(o, "c2") ?: str(o, "c")), fs, locked = locked)
                "node" -> out += MindNode(id, frame, text, LegacyColor.parse(str(o, "c")), parent[id] ?: 0L, locked)
                "img" -> image(o, dir, id)?.let { (fileId, _) -> out += ImageObj(id, frame, fileId, o.flag("fx"), o.flag("fy"), locked = locked) }
            }
        }
        return out
    }

    private fun image(o: JsonObject, dir: File, id: Long): Pair<String, Unit>? {
        val src = str(o, "src") ?: return null
        val comma = src.indexOf(',')
        if (!src.startsWith("data:") || comma < 0) return null
        val bytes = runCatching { Base64.getMimeDecoder().decode(src.substring(comma + 1)) }.getOrNull() ?: return null
        if (bytes.isEmpty()) return null
        val fileId = "legacy$id"
        File(dir, "images").mkdirs()
        File(dir, "images/$fileId.webp").writeBytes(bytes)
        return fileId to Unit
    }

    private fun JsonObject.flag(k: String) = (this[k] as? JsonPrimitive)?.let { it.booleanOrNull == true || it.doubleOrNull == 1.0 } == true
    private fun str(o: JsonObject, k: String) = (o[k] as? JsonPrimitive)?.contentOrNull
    private fun num(o: JsonObject, k: String) = (o[k] as? JsonPrimitive)?.doubleOrNull?.toFloat() ?: 0f
}
