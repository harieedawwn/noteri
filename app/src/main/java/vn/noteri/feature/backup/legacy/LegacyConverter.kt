package vn.noteri.feature.backup.legacy

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import vn.noteri.core.data.db.DocEntity
import vn.noteri.core.data.db.FolderEntity
import vn.noteri.core.data.db.PageEntity
import vn.noteri.core.data.files.StrokeCodec
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PageInk
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle
import vn.noteri.feature.audio.AudioFiles
import vn.noteri.feature.audio.AudioInfo
import vn.noteri.feature.backup.BackupCancelled
import vn.noteri.feature.backup.BackupProgress
import vn.noteri.feature.backup.RestorePlan
import vn.noteri.feature.editor.objects.ObjectCodec
import java.io.File
import java.util.UUID

/**
 * Turns a [LegacyArchive] into a [RestorePlan] with new ids (docs/spec/data.md). Strokes become [InkStroke]s in `pages/0.ink`.
 * Text, images and mind map nodes become page objects (`pages/0.json`, see [LegacyObjects]); the raw `objs`, `edges`, `extra`
 * are also kept verbatim in `pages/0.legacy.json` so nothing is lost (groups, unknown kinds).
 */
class LegacyConverter(
    private val stage: File,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    /** Width and height in points of every page of a PDF; the default is one A4 page. */
    private val pdfPageSizes: (File) -> List<Pair<Float, Float>> = { listOf(595f to 842f) },
) {
    fun convert(a: LegacyArchive, progress: BackupProgress = BackupProgress.None): RestorePlan {
        stage.deleteRecursively(); stage.mkdirs()
        val folderMap = HashMap<String, String>()
        val legacyFolders = a.manifest["folders"]!!.jsonArray.mapNotNull { it as? JsonObject }
        legacyFolders.forEach { f -> str(f, "id")?.let { folderMap[it] = newId() } }
        var unreadable = 0
        val now = System.currentTimeMillis()
        val folders = legacyFolders.mapIndexedNotNull { i, f ->
            val id = folderMap[str(f, "id")] ?: return@mapIndexedNotNull null
            FolderEntity(id, str(f, "parent")?.let { folderMap[it] }, str(f, "name").orEmpty().ifBlank { "Thư mục" }, 0,
                i.toLong(), now, now, null)
        }
        val docs = ArrayList<DocEntity>(); val pages = ArrayList<PageEntity>(); val staged = HashMap<String, File>()
        val counts = linkedMapOf("notebooks" to 0, "pdfs" to 0, "images" to 0, "audios" to 0)
        val legacyDocs = a.manifest["docs"]!!.jsonArray
        legacyDocs.forEachIndexed { idx, el ->
            progress.check()
            progress.update(idx / legacyDocs.size.coerceAtLeast(1).toFloat(), "")
            val m = el as? JsonObject
            val oldId = m?.let { str(it, "id") }
            if (m == null || oldId == null) { unreadable++; return@forEachIndexed }
            val id = newId()
            val dir = File(stage, id)
            try {
                val kind = kindOf(str(m, "type"))
                val built = build(a, m, oldId, id, kind, dir, folderMap, idx.toLong(), now)
                docs += built.first; pages += built.second; staged[id] = dir
                counts.merge(when (kind) { DocKind.PDF -> "pdfs"; DocKind.IMAGE -> "images"; DocKind.AUDIO -> "audios"; else -> "notebooks" }, 1, Int::plus)
            } catch (e: BackupCancelled) { throw e }
            catch (e: Exception) { dir.deleteRecursively(); unreadable++ }
        }
        return RestorePlan(folders, docs, pages, staged, unreadable = unreadable, counts = counts)
    }

    private fun build(
        a: LegacyArchive, m: JsonObject, oldId: String, id: String, kind: DocKind, dir: File,
        folderMap: Map<String, String>, order: Long, now: Long,
    ): Pair<DocEntity, List<PageEntity>> {
        dir.mkdirs()
        val updated = m["updated"]?.jsonPrimitive?.longOrNull ?: now
        val docObj = a.docJson[oldId]?.let { Json.parseToJsonElement(it).jsonObject }
        var pageRows: List<PageEntity>
        var paperStyle = patternOf(str(m, "pattern") ?: docObj?.let { str(it, "pattern") })
        val aspect = ratioOf(m["ratio"] ?: docObj?.get("ratio"))
        val w = 595f
        when (kind) {
            DocKind.PDF -> {
                val blob = a.blobs["p:$oldId"] ?: error("pdf missing")
                val dst = File(dir, "source.pdf"); blob.file.copyTo(dst, overwrite = true)
                val sizes = pdfPageSizes(dst).ifEmpty { listOf(595f to 842f) }
                pageRows = sizes.mapIndexed { i, (pw, ph) -> PageEntity(id, i, pw, ph, "pdf:$i") }
                paperStyle = PaperStyle.BLANK
            }
            DocKind.IMAGE -> {
                val blob = a.blobs["i:$oldId"] ?: error("image missing")
                File(dir, "images").mkdirs(); blob.file.copyTo(File(dir, "images/main"), overwrite = true)
                pageRows = listOf(PageEntity(id, 0, w, w / aspect, "image:main")); paperStyle = PaperStyle.BLANK
            }
            DocKind.AUDIO -> {
                val blob = a.blobs["a:$oldId"] ?: error("audio missing")
                val ext = AudioFiles.extFor(blob.mime)
                File(dir, "audio").mkdirs(); blob.file.copyTo(AudioFiles.clip(dir, ext), overwrite = true)
                val wave = (m["wf"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.doubleOrNull?.toInt()?.coerceIn(10, 100) }.orEmpty()
                AudioFiles.writeInfo(dir, AudioInfo(((m["dur"]?.jsonPrimitive?.doubleOrNull ?: 0.0) * 1000).toLong(),
                    wave.ifEmpty { List(AudioFiles.BARS) { 14 } }, ext))
                pageRows = listOf(PageEntity(id, 0, w, w / aspect, "paper"))
            }
            else -> {
                val cw = docObj?.get("cw")?.jsonPrimitive?.doubleOrNull?.toFloat()?.takeIf { it > 0 } ?: w
                val ch = docObj?.get("ch")?.jsonPrimitive?.doubleOrNull?.toFloat()?.takeIf { it > 0 } ?: (cw / aspect)
                pageRows = listOf(PageEntity(id, 0, cw, ch, "paper"))
                if (docObj != null) writePage(docObj, dir)
            }
        }
        val size = if (kotlin.math.abs(aspect - 1f) < 0.02f) PaperSize.SQUARE else PaperSize.A4
        val doc = DocEntity(id, str(m, "folder")?.let { folderMap[it] }, kind.name, str(m, "name").orEmpty(),
            paperStyle.name, size.name, 0, pageRows.size, 0, order, updated, updated, updated, null)
        return doc to pageRows
    }

    private fun writePage(doc: JsonObject, dir: File) {
        val strokes = (doc["strokes"] as? JsonArray).orEmpty().mapIndexedNotNull { i, s -> stroke(i.toLong() + 1, s) }
        if (strokes.isNotEmpty()) {
            File(dir, "pages").mkdirs()
            File(dir, "pages/0.ink").writeBytes(StrokeCodec.encode(PageInk(strokes)))
        }
        val objs = doc["objs"] as? JsonArray ?: JsonArray(emptyList())
        val edges = doc["edges"] as? JsonArray ?: JsonArray(emptyList())
        val extra = JsonObject(doc.filterKeys { it !in HANDLED })
        val mapped = LegacyObjects.convert(objs, edges, dir)
        if (mapped.isNotEmpty()) {
            File(dir, "pages").mkdirs()
            File(dir, "pages/0.json").writeBytes(ObjectCodec.encode(mapped))
        }
        if (objs.isNotEmpty() || edges.isNotEmpty() || extra.isNotEmpty()) {
            File(dir, "pages").mkdirs()
            File(dir, "pages/0.legacy.json").writeText(buildJsonObject {
                put("objs", objs); put("edges", edges); put("extra", extra)
            }.toString())
        }
    }

    private fun stroke(id: Long, el: JsonElement): InkStroke? {
        val s = el as? JsonObject ?: return null
        val p = (s["p"] as? JsonArray)?.map { it.jsonPrimitive.doubleOrNull?.toFloat() ?: return null } ?: return null
        val n = p.size / 2
        if (n == 0) return null
        val pts = FloatArray(n * InkStroke.STRIDE)
        for (k in 0 until n) {
            val o = k * InkStroke.STRIDE
            pts[o] = p[k * 2]; pts[o + 1] = p[k * 2 + 1]; pts[o + 2] = 0f
            pts[o + 3] = InkStroke.NONE; pts[o + 4] = InkStroke.NONE; pts[o + 5] = InkStroke.NONE
        }
        val tool = if (str(s, "t") == "h") InkTool.HIGHLIGHTER else InkTool.PEN
        return InkStroke(id, tool, LegacyColor.parse(str(s, "c")), (s["w"]?.jsonPrimitive?.doubleOrNull ?: 2.0).toFloat(), pts, stylus = false)
    }

    private fun kindOf(t: String?) = when (t) {
        "note" -> DocKind.NOTE; "pdf" -> DocKind.PDF; "image" -> DocKind.IMAGE; "audio" -> DocKind.AUDIO; else -> DocKind.NOTEBOOK
    }

    private fun patternOf(p: String?): PaperStyle {
        val s = p?.lowercase().orEmpty()
        return when { "dot" in s -> PaperStyle.DOTS; "grid" in s || "ca" in s && "ro" in s -> PaperStyle.GRID; "line" in s || "rule" in s -> PaperStyle.LINED; else -> PaperStyle.BLANK }
    }

    /** `ratio` is width/height as a number, or "w:h"/"w/h" text; default A4. */
    private fun ratioOf(e: JsonElement?): Float {
        val p = e as? JsonPrimitive ?: return A4
        p.doubleOrNull?.let { if (it > 0.2 && it < 5) return it.toFloat() }
        val parts = p.contentOrNull?.split(':', '/', 'x')?.mapNotNull { it.trim().toFloatOrNull() }
        return if (parts != null && parts.size == 2 && parts[1] > 0 && parts[0] > 0) parts[0] / parts[1] else A4
    }

    private fun str(o: JsonObject, k: String): String? = (o[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

    private companion object {
        const val A4 = 210f / 297f
        val HANDLED = setOf("strokes", "objs", "edges")
    }
}

object LegacyColor {
    /** Parses `#rgb`, `#rrggbb`, `rgb(r,g,b)`, `rgba(r,g,b,a)`; anything else is black. */
    fun parse(c: String?): Int {
        val s = c?.trim().orEmpty()
        if (s.startsWith("#")) {
            val h = s.drop(1)
            return when (h.length) {
                3 -> h.map { "$it$it" }.joinToString("").toIntOrNull(16)?.let { 0xFF000000.toInt() or it }
                6 -> h.toIntOrNull(16)?.let { 0xFF000000.toInt() or it }
                else -> null
            } ?: BLACK
        }
        if (s.startsWith("rgb")) {
            val n = s.substringAfter('(').substringBefore(')').split(',').mapNotNull { it.trim().toFloatOrNull() }
            if (n.size >= 3) {
                val a = if (n.size > 3) Math.round(n[3] * 255).coerceIn(0, 255) else 255
                return (a shl 24) or (n[0].toInt().coerceIn(0, 255) shl 16) or (n[1].toInt().coerceIn(0, 255) shl 8) or n[2].toInt().coerceIn(0, 255)
            }
        }
        return BLACK
    }

    private const val BLACK = 0xFF000000.toInt()
}
