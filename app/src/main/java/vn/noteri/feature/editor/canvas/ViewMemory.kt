package vn.noteri.feature.editor.canvas

import android.content.Context

/** Where the camera was: [zoom] relative to fit-width, and the page-column point at the top-left of the screen. */
data class ViewState(val zoom: Float, val worldX: Float, val worldY: Float) {
    fun encode() = "$zoom|$worldX|$worldY"

    companion object {
        fun decode(s: String?): ViewState? {
            val p = s?.split('|') ?: return null
            if (p.size != 3) return null
            val z = p[0].toFloatOrNull() ?: return null
            val x = p[1].toFloatOrNull() ?: return null
            val y = p[2].toFloatOrNull() ?: return null
            return if (z.isFinite() && x.isFinite() && y.isFinite() && z > 0f) ViewState(z.coerceIn(ViewTransform.MIN_ZOOM, ViewTransform.MAX_ZOOM), x, y) else null
        }
    }
}

/** "Resume exactly": the last zoom and scroll of each document, one small preference per doc id. */
class ViewMemory(context: Context) {
    private val prefs = context.getSharedPreferences("view_memory", Context.MODE_PRIVATE)
    fun get(docId: String): ViewState? = ViewState.decode(prefs.getString(docId, null))
    fun put(docId: String, s: ViewState) { prefs.edit().putString(docId, s.encode()).apply() }
    fun forget(docId: String) { prefs.edit().remove(docId).apply() }
}
