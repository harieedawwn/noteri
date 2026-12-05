package vn.noteri.widget

import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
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
import androidx.glance.layout.height
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import kotlinx.coroutines.flow.first
import vn.noteri.R
import vn.noteri.core.design.FolderColors

/** "Thư mục": a folder pocket with pages peeking out of it, filling the box at any size; tap opens the folder. */
class FolderWidget : GlanceAppWidget() {
    override val sizeMode = responsive(1 to 1, 2 to 1, 2 to 2, 4 to 2, 3 to 3)

    private data class Info(val id: String, val name: String, val color: Int, val count: Int)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val f = style.contentId?.let { fid -> c.library.folders.first().firstOrNull { it.id == fid } }
        val info = f?.let { Info(it.id, it.name, it.colorIndex, c.library.docs.first().count { d -> d.folderId == it.id }) }
        val pal = context.widgetPalette(style.copy(bg = if (style.bg == WidgetBg.SYSTEM) WidgetBg.TRANSPARENT else style.bg))
        provideContent { Content(context, wid, style, pal, info) }
    }

    @Composable
    private fun Content(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, info: Info?) {
        val size = LocalSize.current
        val g = size.grow(BASE, BASE, MAX_GROW) * style.textScale
        val colors = FolderColors.of(info?.color ?: 6)
        val white = fixed(androidx.compose.ui.graphics.Color.White)
        WidgetFrame(style, pal) {
            val tap = if (info == null) WidgetIntents.config(context, wid) else WidgetIntents.link(context, "noteri://folder/${info.id}")
            Box(GlanceModifier.fillMaxSize().padding(Space.s).clickable(actionStartActivity(tap))) {
                Box(GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d18).background(fixed(colors.back))) {}
                val peek = if (size.rows >= 2) size.height * PEEK_SHARE else Sizes.none
                // Two pages stick out above the front panel: the folder is not empty.
                if (size.rows >= 2) Column(GlanceModifier.fillMaxSize().padding(start = Space.m, end = Space.m, top = Space.s)) {
                    Box(GlanceModifier.fillMaxWidth().height(WidgetDims.d10).cornerRadius(WidgetDims.d3).background(fixed(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.55f)))) {}
                    Box(GlanceModifier.fillMaxWidth().padding(horizontal = WidgetDims.d6).padding(top = WidgetDims.d2).height(WidgetDims.d10 + WidgetDims.d2).cornerRadius(WidgetDims.d3).background(fixed(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)))) {}
                }
                Column(GlanceModifier.fillMaxSize().padding(top = peek.coerceAtLeast(Sizes.none) + if (size.rows >= 2) Space.xl else WidgetDims.d6)) {
                    Box(GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d18).background(fixed(colors.front)).padding(if (size.cols <= 1) Space.s else Space.m), Alignment.BottomStart) {
                        Column {
                            Text(info?.name ?: context.getString(R.string.widget_pick_folder), style = textStyle(white, if (size.cols <= 1) 12f else 14f, g, FontWeight.Bold), maxLines = if (size.rows >= 2) 2 else 1)
                            if (info != null && size.cols >= 2) Text(context.getString(R.string.widget_folder_count, info.count), style = textStyle(fixed(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f)), 11f, g))
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val BASE = 110f
        const val MAX_GROW = 1.4f
        const val PEEK_SHARE = 0.06f
    }
}
