package vn.noteri.core.data.files

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import vn.noteri.core.model.Doc
import java.io.File

/** Per-document folder under filesDir/docs/<id>/ (architecture.md "Storage layout"). All writes are atomic. */
class DocFiles(private val root: File) {
    fun dir(docId: String) = File(root, "docs/$docId")

    /** Writes [bytes] to a `.tmp` sibling, then renames over [target]: readers see old or new, never half. */
    fun writeAtomic(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.path + ".tmp")
        tmp.outputStream().use { it.write(bytes); it.flush(); it.fd.sync() }
        if (!tmp.renameTo(target)) {
            target.delete()
            check(tmp.renameTo(target)) { "rename failed: $target" }
        }
    }

    fun writeMeta(doc: Doc) {
        val meta = DocMeta(doc.id, doc.kind.name, doc.title, doc.paper.style.name, doc.paper.size.name,
            doc.paper.colorIndex, doc.pageCount, doc.createdAt, doc.updatedAt)
        writeAtomic(File(dir(doc.id), "meta.json"), Json.encodeToString(meta).toByteArray())
    }

    fun readMeta(docId: String): DocMeta? = runCatching {
        Json.decodeFromString<DocMeta>(File(dir(docId), "meta.json").readText())
    }.getOrNull()

    fun copyDoc(from: String, to: String) {
        val src = dir(from)
        if (src.exists()) src.copyRecursively(dir(to), overwrite = true)
    }

    fun deleteDoc(docId: String) { dir(docId).deleteRecursively() }
}

@kotlinx.serialization.Serializable
data class DocMeta(
    val id: String, val kind: String, val title: String, val paperStyle: String, val paperSize: String,
    val paperColor: Int, val pageCount: Int, val createdAt: Long, val updatedAt: Long,
)
