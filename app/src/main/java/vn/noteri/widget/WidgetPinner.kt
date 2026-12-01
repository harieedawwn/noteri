package vn.noteri.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind

/** "Ghim ra màn hình chính": asks the launcher to place a widget for [doc]; the config screen then opens pre-filled. */
object WidgetPinner {
    fun kindFor(doc: Doc): WidgetKind = if (doc.kind == DocKind.NOTE) WidgetKind.STICKY else WidgetKind.PAGE

    fun supported(context: Context): Boolean = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    /** True when the launcher accepted the request (it shows its own confirmation). */
    suspend fun pin(context: Context, doc: Doc, page: Int = doc.lastPage): Boolean {
        if (!supported(context)) return false
        val kind = kindFor(doc)
        context.container.widgetStyles.setPending(kind.name, doc.id, page)
        return AppWidgetManager.getInstance(context).requestPinAppWidget(kind.component(context), null, null)
    }
}
