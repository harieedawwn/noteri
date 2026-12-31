package vn.noteri.feature.editor.canvas

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.Layout
import android.text.TextPaint
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import vn.noteri.feature.editor.objects.TextMetrics

/**
 * Caret, selection and keyboard for text typed on the page. It lies over the object, laid out in page points exactly like
 * [TextMetrics] and scaled and turned as a view; its own letters are invisible because the canvas draws them.
 */
@SuppressLint("ViewConstructor", "AppCompatCustomView")
class TypingField(context: Context) : EditText(context) {
    var onText: (String) -> Unit = {}
    var onCaret: () -> Unit = {}
    private var ready = false
    private var caretW = 0; private var caretArgb = 0

    init {
        background = null
        setPadding(0, 0, 0, 0); minWidth = 0; minHeight = 0; minimumWidth = 0; minimumHeight = 0
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
        isSaveEnabled = false
        setTextColor(Color.TRANSPARENT)
        // The defaults of StaticLayout, which TextView does not share.
        setLineSpacing(0f, TextMetrics.LINE)
        isFallbackLineSpacing = false
        breakStrategy = Layout.BREAK_STRATEGY_SIMPLE; hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
        letterSpacing = 0f
        isElegantTextHeight = TextPaint().isElegantTextHeight
        if (Build.VERSION.SDK_INT >= 35) { useBoundsForWidth = false; shiftDrawingOffsetForStartOverhang = false; isLocalePreferredLineHeightForMinimumUsed = false }
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, st: Int, n: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence, st: Int, n: Int, added: Int) = Unit
            override fun afterTextChanged(e: Editable) { if (ready) onText(e.toString()) }
        })
    }

    fun open(text: String, caret: Int) {
        setText(text, BufferType.EDITABLE)
        setSelection(caret.coerceIn(0, text.length))
        ready = true
    }

    /** Same look as the drawn text: [size] in page points, [center] for mind-map nodes. */
    fun look(size: Float, bold: Boolean, center: Boolean) {
        if (textSize != size) setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
        val face = TextMetrics.face(bold)
        if (typeface !== face) typeface = face
        val g = (if (center) Gravity.CENTER_HORIZONTAL else Gravity.START) or Gravity.TOP
        if (gravity != g) gravity = g
    }

    /** A caret [width] page points wide, whatever the zoom. */
    fun caret(argb: Int, width: Int) {
        if (Build.VERSION.SDK_INT < 29 || argb == caretArgb && width == caretW) return
        caretArgb = argb; caretW = width
        textCursorDrawable = GradientDrawable().apply { setColor(argb); setSize(width, 1) }
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        if (ready) onCaret()
    }

    // The field is always as tall as its text and the page is moved by [TypingLayer]: nothing here may scroll.
    override fun scrollTo(x: Int, y: Int) = super.scrollTo(0, 0)
    override fun requestRectangleOnScreen(rectangle: Rect?, immediate: Boolean) = false
}
