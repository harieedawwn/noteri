package vn.noteri.feature.editor.objects

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.noteri.core.data.files.DocFiles
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Images of one notebook: imports a picked/captured picture as `images/<fileId>.webp` (long side ≤ [MAX_SIDE]) and
 * serves decoded bitmaps from a small LRU. [main] never blocks (returns null and loads in the background, then calls
 * [onLoaded]); [worker] is for render threads and decodes inline.
 */
class ImageStore(private val files: DocFiles, private val docId: String, private val scope: CoroutineScope, private val onLoaded: () -> Unit) {
    private val cache = object : LruCache<String, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val loading = ConcurrentHashMap.newKeySet<String>()

    private fun file(fileId: String) = File(files.dir(docId), "images/$fileId.webp")

    val main = object : ObjectContext {
        override fun image(fileId: String): Bitmap? {
            cache.get(fileId)?.let { return it }
            if (loading.add(fileId)) scope.launch(Dispatchers.IO) {
                load(fileId)?.let { cache.put(fileId, it) }
                loading.remove(fileId)
                withContext(Dispatchers.Main) { onLoaded() }
            }
            return null
        }
    }

    val worker = object : ObjectContext {
        override fun image(fileId: String): Bitmap? = cache.get(fileId) ?: load(fileId)?.also { cache.put(fileId, it) }
    }

    private fun load(fileId: String): Bitmap? = runCatching { BitmapFactory.decodeFile(file(fileId).path) }.getOrNull()

    /** Imports [uri]; returns the new file id and the picture's size in pixels, or null when it cannot be read. */
    suspend fun import(resolver: ContentResolver, uri: Uri, maxSide: Int = MAX_SIDE): Pair<String, IntArray>? = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = decode(resolver, uri, maxSide) ?: return@runCatching null
            val id = UUID.randomUUID().toString().replace("-", "").take(16)
            val bytes = java.io.ByteArrayOutputStream().also {
                val fmt = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
                bmp.compress(fmt, QUALITY, it)
            }.toByteArray()
            files.writeAtomic(file(id), bytes)
            cache.put(id, bmp)
            id to intArrayOf(bmp.width, bmp.height)
        }.getOrNull()
    }

    private fun decode(resolver: ContentResolver, uri: Uri, maxSide: Int): Bitmap? {
        // ImageDecoder applies EXIF rotation and downsamples while decoding.
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longSide = maxOf(info.size.width, info.size.height)
            if (longSide > maxSide) {
                val s = maxSide.toFloat() / longSide
                decoder.setTargetSize((info.size.width * s).toInt().coerceAtLeast(1), (info.size.height * s).toInt().coerceAtLeast(1))
            }
        }
    }

    companion object {
        const val MAX_SIDE = 2048
        const val QUALITY = 90
        private const val CACHE_BYTES = 48 * 1024 * 1024

        /** Frame for a freshly inserted [pxW]×[pxH] picture centred on ([cx],[cy]), at most 70% of the page width. */
        fun placedFrame(cx: Float, cy: Float, pxW: Int, pxH: Int, pageW: Float): Frame {
            val maxW = pageW * 0.7f
            val s = minOf(1f, maxW / pxW)
            val w = (pxW * s).coerceAtLeast(40f); val h = (pxH * s).coerceAtLeast(40f)
            val x = (cx - w / 2).coerceIn(0f, (pageW - w).coerceAtLeast(0f))
            return Frame(x, cy - h / 2, w, h)
        }
    }
}
