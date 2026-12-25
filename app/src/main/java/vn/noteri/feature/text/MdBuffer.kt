package vn.noteri.feature.text

import android.text.Editable
import android.text.SpanWatcher
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.TextWatcher

/**
 * The editor's text buffer. An insert shifts every span behind it, and the platform reports each shift to the layout,
 * which then lays that span's paragraph out again: over half a second per key in a styled 50,000-character text.
 * A shift changes no look, so reports about our own spans stop here. Same technique as AndroidX EmojiCompat's
 * builder: the framework's watchers are wrapped when they are attached and unwrapped when they are asked for.
 */
class MdBuffer(text: CharSequence) : SpannableStringBuilder(text) {
    private class Wrap(val target: SpanWatcher) : SpanWatcher, TextWatcher {
        private val text = target as? TextWatcher
        override fun onSpanAdded(t: Spannable, what: Any, start: Int, end: Int) = target.onSpanAdded(t, what, start, end)
        override fun onSpanRemoved(t: Spannable, what: Any, start: Int, end: Int) = target.onSpanRemoved(t, what, start, end)
        override fun onSpanChanged(t: Spannable, what: Any, os: Int, oe: Int, ns: Int, ne: Int) {
            if (what !is MdStyle) target.onSpanChanged(t, what, os, oe, ns, ne)
        }
        override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) { text?.beforeTextChanged(s, start, count, after) }
        override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) { text?.onTextChanged(s, start, before, count) }
        override fun afterTextChanged(s: Editable) { text?.afterTextChanged(s) }
    }

    /** Null only while the super constructor runs. */
    private var wraps: Array<SpanWatcher>? = emptyArray()

    private fun wrapOf(what: Any?): Any? = wraps?.firstOrNull { (it as Wrap).target === what } ?: what

    override fun setSpan(what: Any, start: Int, end: Int, flags: Int) {
        val known = wrapOf(what)
        if (known === what && what is SpanWatcher && what !is Wrap && wraps != null) {
            val w = Wrap(what)
            wraps = wraps!! + w
            super.setSpan(w, start, end, flags)
        } else super.setSpan(known, start, end, flags)
    }

    override fun removeSpan(what: Any?) {
        val w = wrapOf(what)
        super.removeSpan(w)
        if (w is Wrap) wraps = wraps!!.filter { it !== w }.toTypedArray()
    }

    override fun getSpanStart(what: Any?) = super.getSpanStart(wrapOf(what))
    override fun getSpanEnd(what: Any?) = super.getSpanEnd(wrapOf(what))
    override fun getSpanFlags(what: Any?) = super.getSpanFlags(wrapOf(what))

    @Suppress("UNCHECKED_CAST")
    override fun <T : Any?> getSpans(start: Int, end: Int, kind: Class<T>?): Array<T> {
        val w = wraps
        if (w == null || kind == null || kind == Any::class.java) return super.getSpans(start, end, kind)
        // Asked for every shifted span; the framework's watchers always cover the whole text.
        if (kind == SpanWatcher::class.java) return w as Array<T>
        val hits = if (kind.isInterface) emptyList() else w.filter { kind.isInstance((it as Wrap).target) && super.getSpanEnd(it) >= start && super.getSpanStart(it) <= end }
        if (hits.isEmpty()) return super.getSpans(start, end, kind)
        val out = java.lang.reflect.Array.newInstance(kind, hits.size) as Array<T>
        hits.forEachIndexed { i, h -> out[i] = (h as Wrap).target as T }
        return out
    }

    companion object {
        val Factory = object : Editable.Factory() { override fun newEditable(source: CharSequence): Editable = MdBuffer(source) }
    }
}
