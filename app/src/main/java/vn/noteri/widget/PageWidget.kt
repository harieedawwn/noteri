package vn.noteri.widget

import vn.noteri.core.design.Space
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import vn.noteri.R

/** "Trang ghi chú": one page of a notebook as a bitmap. [sticky] is the "Giấy note" variant (a NOTE doc, smaller sizes). */
open class PageWidget(private val sticky: Boolean = false) : GlanceAppWidget() {
    /** Exact: the bitmap is drawn for the box the launcher really gave, so a full-size widget stays sharp. */
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val dm = context.resources.displayMetrics
        val (wDp, hDp) = WidgetSizes.of(context, wid)
        val boxW = (wDp * dm.density).toInt()
        val boxH = (hDp * dm.density).toInt()
        val loaded = style.contentId?.let { PageBitmaps.load(c, wid, it, style.page, boxW, boxH, WidgetBitmapSize.budget(dm.widthPixels, dm.heightPixels, 3)) }
        val pal = context.widgetPalette(style)
        provideContent { Content(context, wid, style, pal, loaded?.bitmap) }
    }

    @Composable
    internal fun Content(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, bmp: Bitmap?) {
        WidgetFrame(style, pal) {
            if (bmp == null) {
                Box(GlanceModifier.fillMaxSize().padding(Space.s).clickable(androidx.glance.appwidget.action.actionStartActivity(WidgetIntents.config(context, wid))), Alignment.Center) {
                    Text(context.getString(if (sticky) R.string.widget_pick_note else R.string.widget_pick_page), style = textStyle(pal.text2P(), 13f).copy(textAlign = TextAlign.Center))
                }
            } else {
                val tap = if (style.tapToZoom) WidgetIntents.peek(context, style.contentId.orEmpty(), style.page, wid) else WidgetIntents.doc(context, style.contentId.orEmpty(), style.page)
                Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity(tap)), Alignment.Center) {
                    Image(ImageProvider(bmp), null, GlanceModifier.fillMaxSize(), ContentScale.Fit)
                }
            }
        }
    }
}

class StickyWidget : PageWidget(sticky = true)
