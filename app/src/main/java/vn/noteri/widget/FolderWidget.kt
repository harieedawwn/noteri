package vn.noteri.widget

import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import kotlinx.coroutines.flow.first
import vn.noteri.R
import vn.noteri.core.design.FolderColors

/** "Thư mục": a folder pocket; tap opens the folder. */
class FolderWidget : GlanceAppWidget() {
    private data class Info(val id: String, val name: String, val color: Int, val count: Int)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val f = style.contentId?.let { fid -> c.library.folders.first().firstOrNull { it.id == fid } }
        val info = f?.let { Info(it.id, it.name, it.colorIndex, c.library.docs.first().count { d -> d.folderId == it.id }) }
        provideContent { Content(context, wid, style, info) }
    }

    @Composable
    private fun Content(context: Context, wid: Int, style: WidgetStyle, info: Info?) {
        val pal = WidgetPalette.of(style.copy(bg = if (style.bg == WidgetBg.SYSTEM) WidgetBg.TRANSPARENT else style.bg))
        val s = style.textScale
        val colors = FolderColors.all[(info?.color ?: 6).coerceIn(0, FolderColors.all.lastIndex)]
        WidgetFrame(style, pal) {
            val tap = if (info == null) WidgetIntents.config(context, wid) else WidgetIntents.link(context, "noteri://folder/${info.id}")
            Box(GlanceModifier.fillMaxSize().padding(Space.s).clickable(actionStartActivity(tap)), Alignment.BottomCenter) {
                Box(GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d18).background(fixed(colors.back))) {}
                Column(GlanceModifier.fillMaxWidth().padding(top = WidgetDims.d26)) {
                    Box(GlanceModifier.fillMaxWidth().cornerRadius(WidgetDims.d18).background(fixed(colors.front)).padding(Space.m)) {
                        Column {
                            Text(info?.name ?: context.getString(R.string.widget_pick_folder), style = textStyle(fixed(androidx.compose.ui.graphics.Color.White), 14f, s, FontWeight.Bold), maxLines = 2)
                            if (info != null) Text(context.getString(R.string.widget_folder_count, info.count), style = textStyle(fixed(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f)), 11f, s))
                        }
                    }
                }
            }
        }
    }
}
