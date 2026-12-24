package vn.noteri.feature.library.thumbs

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import vn.noteri.core.model.Doc
import java.io.File

/**
 * Covers already in memory, so scrolling back or returning from the editor shows them in the first frame instead of
 * blank paper followed by a disk decode. An entry is fresh under the same rule as the file on disk: its stamp is the
 * file's modification time and must not be older than the doc.
 */
object ThumbCache {
    class Entry(val image: ImageBitmap, val stamp: Long, val bytes: Int)

    private const val HEAP_SHARE = 8L
    private const val MAX_BYTES = 64L * 1024 * 1024

    private val lru = object : LruCache<String, Entry>((Runtime.getRuntime().maxMemory() / HEAP_SHARE).coerceAtMost(MAX_BYTES).toInt()) {
        override fun sizeOf(key: String, value: Entry) = value.bytes
    }

    /** Page renders are CPU heavy: at most two at once, or a library full of uncached covers starves the UI thread. */
    val renderers: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(2)
    val decoders: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(4)

    fun fresh(doc: Doc): Entry? = lru.get(doc.id)?.takeIf { it.stamp >= doc.updatedAt }
    fun any(docId: String): Entry? = lru.get(docId)
    fun remove(docId: String) { lru.remove(docId) }

    fun put(docId: String, bmp: Bitmap, file: File): ImageBitmap {
        bmp.prepareToDraw()
        val image = bmp.asImageBitmap()
        lru.put(docId, Entry(image, file.lastModified(), bmp.byteCount))
        return image
    }
}

/** The doc's cover: the cached one at once (even if slightly old), then the result of [load] when it is not fresh. */
@Composable
fun rememberCover(doc: Doc, load: suspend () -> ImageBitmap?): ImageBitmap? = key(doc.id) {
    val image by produceState(ThumbCache.any(doc.id)?.image, doc.updatedAt) {
        value = ThumbCache.fresh(doc)?.image ?: load()
    }
    image
}
