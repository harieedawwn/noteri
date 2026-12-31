package vn.noteri.feature.editor.objects

import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/** Wrapped text layout shared by text boxes and mind-map nodes. Layouts are cached per thread (draw runs off the main thread too). */
object TextMetrics {
    /** Line height as a multiple of the font's own. */
    const val LINE = 1.1f

    fun face(bold: Boolean): Typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT

    private class Key(val text: String, val size: Float, val bold: Boolean, val width: Int) {
        override fun equals(other: Any?) = other is Key && other.text == text && other.size == size && other.bold == bold && other.width == width
        override fun hashCode() = ((text.hashCode() * 31 + size.hashCode()) * 31 + bold.hashCode()) * 31 + width
    }

    private val cache = object : ThreadLocal<LinkedHashMap<Key, StaticLayout>>() {
        override fun initialValue() = object : LinkedHashMap<Key, StaticLayout>(64, 0.75f, true) {
            override fun removeEldestEntry(e: MutableMap.MutableEntry<Key, StaticLayout>?) = size > 96
        }
    }

    fun layout(text: String, size: Float, bold: Boolean, width: Float, center: Boolean = false): StaticLayout {
        val w = width.toInt().coerceAtLeast(1)
        val map = cache.get()!!
        val key = Key(text + if (center) "\u0000c" else "", size, bold, w)
        return map.getOrPut(key) {
            val p = TextPaint(TextPaint.ANTI_ALIAS_FLAG)
            p.textSize = size
            p.typeface = face(bold)
            StaticLayout.Builder.obtain(text, 0, text.length, p, w)
                .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, LINE).build()
        }
    }

    fun height(text: String, size: Float, bold: Boolean, width: Float): Float =
        layout(text.ifEmpty { " " }, size, bold, width).height.toFloat()

    /** Widest line when wrapped at [maxWidth]. */
    fun contentWidth(text: String, size: Float, bold: Boolean, maxWidth: Float): Float {
        val l = layout(text.ifEmpty { " " }, size, bold, maxWidth)
        var w = 0f
        for (i in 0 until l.lineCount) w = maxOf(w, l.getLineWidth(i))
        return w
    }
}
