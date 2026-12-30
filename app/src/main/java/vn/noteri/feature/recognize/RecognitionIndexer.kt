package vn.noteri.feature.recognize

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.core.data.db.AppDatabase
import vn.noteri.core.data.db.PageText
import vn.noteri.core.data.files.PageStore
import vn.noteri.core.data.library.LibraryRepository
import vn.noteri.core.model.DocKind

/** One page waiting for recognition. */
data class PendingPage(val docId: String, val pageIndex: Int, val stamp: Long)

/**
 * Keeps the `page_text` table in step with the ink on disk: finds pages whose ink changed since they were
 * recognised, reads each line with the [recognizer], stores the text, and names untitled notebooks after their
 * first line. Runs from [RecognizeWorker] (idle + charging) and once right after the user agrees.
 */
class RecognitionIndexer(
    private val db: AppDatabase,
    private val pages: PageStore,
    private val library: LibraryRepository,
    private val recognizer: Recognizer,
) {
    /** Pages with ink whose stored text is missing or older than the ink file. Also drops text of deleted docs/pages. */
    suspend fun pending(): List<PendingPage> = withContext(Dispatchers.IO) {
        val all = db.docs().live()
        // Text documents keep their typed text in the same table (TextStore); they have no ink to read.
        val typed = all.filter { it.kind == DocKind.TEXT.name || it.kind == DocKind.NOTE.name && pages.typed(it.id) }.mapTo(HashSet()) { it.id }
        val docs = all.filter { it.id !in typed }
        val known = db.pageText().stamps().filter { it.docId !in typed }.associate { (it.docId to it.pageIndex) to it.stamp }
        val live = docs.associateBy { it.id }
        db.withTransaction {
            known.keys.filter { (id, i) -> live[id]?.let { i >= it.pageCount } != false }.forEach { (id, i) -> db.pageText().delete(id, i) }
        }
        buildList {
            for (d in docs) for (i in 0 until d.pageCount) {
                val f = pages.inkFile(d.id, i)
                if (!f.exists()) { if ((d.id to i) in known) db.pageText().delete(d.id, i); continue }
                val stamp = f.lastModified()
                if (known[d.id to i] != stamp) add(PendingPage(d.id, i, stamp))
            }
        }
    }

    /** Recognises up to [limit] pages; [keepGoing] is polled between pages (the worker stops when the job is cancelled). */
    suspend fun run(limit: Int = Int.MAX_VALUE, keepGoing: () -> Boolean = { true }): Int {
        var done = 0
        for (p in pending()) {
            if (done >= limit || !keepGoing()) break
            index(p)
            done++
        }
        return done
    }

    suspend fun index(p: PendingPage) {
        val ink = pages.read(p.docId, p.pageIndex)
        val lines = ArrayList<String>()
        for (l in LineGrouper.group(ink.strokes)) lines += recognizer.recognizeLine(l.strokes, l.width.coerceAtLeast(1f), l.height.coerceAtLeast(1f)).trim()
        val text = lines.joinToString("\n").trim()
        db.pageText().put(PageText(doc = p.docId, pageIndex = p.pageIndex, stamp = p.stamp, text = text, body = PageTextQuery.body(text)))
        nameIfUntitled(p.docId, text)
    }

    private suspend fun nameIfUntitled(docId: String, text: String) {
        val doc = library.getDoc(docId) ?: return
        if (doc.title.isNotBlank()) return
        PageTextQuery.title(text)?.let { library.renameDoc(docId, it) }
    }
}
