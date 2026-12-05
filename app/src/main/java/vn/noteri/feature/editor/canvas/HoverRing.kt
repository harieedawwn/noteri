package vn.noteri.feature.editor.canvas

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/**
 * The stylus hover ring as its own child view: moving it re-records only this tiny display list, so a hovering pen
 * (120–240 Hz) never redraws the page canvas (QA §I.6.5).
 */
internal class HoverRing(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private var x = 0f; private var y = 0f; private var r = 0f
    var shown = false; private set

    init { isClickable = false; isFocusable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun show(x: Float, y: Float, radius: Float, stroke: Float, argb: Int) {
        if (shown && x == this.x && y == this.y) return
        this.x = x; this.y = y; r = radius
        paint.strokeWidth = stroke; paint.color = argb
        shown = true
        invalidate()
    }

    fun hide() { if (shown) { shown = false; invalidate() } }

    override fun onDraw(canvas: Canvas) { if (shown) canvas.drawCircle(x, y, r, paint) }
}
