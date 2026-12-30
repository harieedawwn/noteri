package vn.noteri.feature.text

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.Spannable
import android.text.TextWatcher
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText

/**
 * The Markdown source editor. A platform EditText because its layout re-flows only the edited paragraph; a Compose
 * text field lays out the whole text on every key, which stutters at 50,000 characters.
 */
@SuppressLint("ViewConstructor", "AppCompatCustomView")
class MdEditText(context: Context, private val history: TextHistory) : EditText(context) {
    var styler: MdStyler? = null
        set(v) {
            val old = field
            field = v
            // A new theme restyles what is shown; the first styler comes with text that is styled already.
            if (old != null && v != null && old.look != v.look) v.all(editableText)
        }
    var onEdited: () -> Unit = {}
    /** A tap on `[[name]]`. */
    var onLink: (String) -> Unit = {}
    private var tapX = 0f; private var tapY = 0f
    /** The last range that was restyled (tests: one key touches one paragraph). */
    var styled: IntRange = 0..0; private set

    private var before = ""
    private var fence = false
    /** Programmatic change: 1 = undo/redo (not recorded), 2 = belongs to the step before it. */
    private var mode = 0

    init {
        background = null
        gravity = Gravity.TOP or Gravity.START
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        // The text is on disk; a long one in the saved state would overflow the binder transaction.
        isSaveEnabled = false
    }

    /** Shows [text] (already styled) and starts listening. Call once. */
    fun open(text: Spannable) {
        setEditableFactory(MdBuffer.Factory)
        setText(text, BufferType.EDITABLE)
        addTextChangedListener(object : TextWatcher {
            private var start = 0; private var count = 0
            override fun beforeTextChanged(s: CharSequence, st: Int, n: Int, after: Int) {
                before = s.subSequence(st, st + n).toString()
                fence = MdStyler.hasFence(s, st, st + n)
            }
            override fun onTextChanged(s: CharSequence, st: Int, n: Int, added: Int) { start = st; count = added }
            override fun afterTextChanged(e: Editable) { changed(e, start, count) }
        })
    }

    private fun changed(e: Editable, start: Int, count: Int) {
        val old = before
        if (mode != 1) history.record(start, old, e.subSequence(start, start + count).toString(), SystemClock.uptimeMillis(), join = mode == 2)
        styler?.let { styled = it.lines(e, start, start + count, toEnd = fence || MdStyler.hasFence(e, start, start + count)) }
        // Enter, also when the keyboard finishes a word and the line break in one go. A paste ends in no list.
        val enter = mode == 0 && count == old.length + 1 && e[start + count - 1] == '\n' && '\n' !in e.subSequence(start, start + count - 1)
        if (enter) TextPatches.afterEnter(e, start + count, MdStyler.fencedAt(e, TextPatches.lineStart(e, start)))?.let { put(it, 2) }
        if (mode == 0) onEdited()
    }

    /** A short tap on the name of a link opens it; long press, drag and taps beside it edit as usual. */
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: android.view.MotionEvent): Boolean {
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> { tapX = ev.x; tapY = ev.y }
            android.view.MotionEvent.ACTION_UP -> {
                val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop
                val quick = ev.eventTime - ev.downTime < android.view.ViewConfiguration.getLongPressTimeout()
                val name = if (quick && kotlin.math.abs(ev.x - tapX) < slop && kotlin.math.abs(ev.y - tapY) < slop) linkAt(ev.x, ev.y) else null
                if (name != null) {
                    val cancel = android.view.MotionEvent.obtain(ev).apply { action = android.view.MotionEvent.ACTION_CANCEL }
                    super.onTouchEvent(cancel); cancel.recycle()
                    onLink(name)
                    return true
                }
            }
        }
        return super.onTouchEvent(ev)
    }

    private fun linkAt(x: Float, y: Float): String? {
        val l = layout ?: return null
        val row = l.getLineForVertical((y - totalPaddingTop + scrollY).toInt())
        val tx = x - totalPaddingLeft + scrollX
        if (tx < l.getLineLeft(row) || tx > l.getLineRight(row)) return null
        val at = l.getOffsetForHorizontal(row, tx)
        val a = TextPatches.lineStart(editableText, at)
        if (MdStyler.fencedAt(editableText, a)) return null
        val s = editableText.subSequence(a, TextPatches.lineEnd(editableText, at)).toString()
        return Markdown.line(s).spans.firstOrNull { it.mark == MdMark.LINK && at - a in it.innerStart..it.innerEnd }?.let { s.substring(it.innerStart, it.innerEnd) }
    }

    /** A button of the format row: one undo step. */
    fun apply(p: Patch) { history.seal(); put(p, 0); history.seal() }

    private fun put(p: Patch, how: Int) {
        val outer = mode
        mode = how
        editableText.replace(p.start, p.end, p.text)
        mode = outer
        setSelection(p.selStart.coerceIn(0, length()), p.selEnd.coerceIn(0, length()))
    }

    fun undo() { history.undo()?.let { step(it.start, it.after.length, it.before) } }
    fun redo() { history.redo()?.let { step(it.start, it.before.length, it.after) } }

    private fun step(start: Int, length: Int, text: String) {
        put(Patch(start, start + length, text, start + text.length), 1)
        // The keyboard may still hold the word it was composing.
        context.getSystemService(InputMethodManager::class.java)?.restartInput(this)
        onEdited()
    }

    /** Ctrl+Z and the system menu use the same steps as the buttons. */
    override fun onTextContextMenuItem(id: Int): Boolean = when (id) {
        android.R.id.undo -> { undo(); true }
        android.R.id.redo -> { redo(); true }
        // Text copied from a web page must not bring its fonts along.
        android.R.id.paste -> { history.seal(); super.onTextContextMenuItem(android.R.id.pasteAsPlainText).also { history.seal() } }
        else -> super.onTextContextMenuItem(id)
    }

}
