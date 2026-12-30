package vn.noteri.widget

import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.width
import androidx.glance.layout.Spacer
import androidx.glance.layout.Row
import androidx.compose.ui.graphics.Color
import vn.noteri.core.design.FolderIcons
import vn.noteri.core.design.NoteriIcons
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

/** "Thư mục": the pocket of the library with its colour and subject icon, filling the box at any size; tap opens the folder. */
class FolderWidget : GlanceAppWidget() {
    override val sizeMode = responsive(1 to 1, 2 to 1, 2 to 2, 4 to 2, 3 to 3)

    data class Info(val id: String, val name: String, val color: Int, val icon: Int)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val f = style.contentId?.let { fid -> c.library.folders.first().firstOrNull { it.id == fid } }
        val info = f?.let { Info(it.id, it.name, it.colorIndex, it.icon) }
        val pal = context.widgetPalette(style.copy(bg = if (style.bg == WidgetBg.SYSTEM) WidgetBg.TRANSPARENT else style.bg))
        provideContent { Content(context, wid, style, pal, info) }
    }

    @Composable
    internal fun Content(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, info: Info?) {
        val size = LocalSize.current
        val g = size.grow(BASE, BASE, MAX_GROW) * style.textScale
        val colors = FolderColors.of(info?.color ?: 6)
        val white = fixed(Color.White)
        WidgetFrame(style, pal) {
            val tap = if (info == null) WidgetIntents.config(context, wid) else WidgetIntents.link(context, "noteri://folder/${info.id}")
            Box(GlanceModifier.fillMaxSize().padding(Space.s).clickable(actionStartActivity(tap))) {
                val tall = size.rows >= 2
                val icon = FolderIcons.of(info?.icon ?: 0) ?: NoteriIcons.Folder
                // Back panel with its tab, two pages, front panel: the pocket of the library.
                Column(GlanceModifier.fillMaxSize()) {
                    Row(GlanceModifier.fillMaxWidth().height(if (tall) TAB_H else TAB_H_SMALL)) {
                        Box(GlanceModifier.width(size.width * TAB_SHARE).fillMaxHeight().cornerRadius(if (tall) WidgetDims.d14 else WidgetDims.d7).background(fixed(colors.back))) {}
                    }
                }
                Column(GlanceModifier.fillMaxSize().padding(top = if (tall) WidgetDims.d10 else Space.xs)) {
                    Box(GlanceModifier.fillMaxSize().cornerRadius(if (tall) WidgetDims.d18 else WidgetDims.d10).background(fixed(colors.back))) {}
                }
                if (tall) Column(GlanceModifier.fillMaxSize().padding(start = Space.m, end = Space.m, top = WidgetDims.d18)) {
                    Box(GlanceModifier.fillMaxWidth().padding(horizontal = WidgetDims.d6)) { Box(GlanceModifier.fillMaxWidth().height(WidgetDims.d22).cornerRadius(WidgetDims.d6).background(fixed(PAGE_BACK))) {} }
                }
                if (tall) Column(GlanceModifier.fillMaxSize().padding(start = Space.m, end = Space.m, top = WidgetDims.d22)) {
                    Box(GlanceModifier.fillMaxWidth().height(WidgetDims.d22).cornerRadius(WidgetDims.d6).background(fixed(Color.White))) {}
                }
                Column(GlanceModifier.fillMaxSize().padding(top = if (tall) FRONT_TOP else FRONT_TOP_SMALL)) {
                    Box(GlanceModifier.fillMaxSize().cornerRadius(if (tall) WidgetDims.d18 else WidgetDims.d10).background(fixed(colors.front)).padding(if (size.cols <= 1) WidgetDims.d6 else Space.m),
                        if (tall) Alignment.BottomStart else if (size.cols >= 2) Alignment.CenterStart else Alignment.Center) {
                        val name = info?.name ?: context.getString(R.string.widget_pick_folder)
                        when {
                            size.cols <= 1 -> WidgetGlyph(icon, white, WidgetDims.d22, name)
                            !tall -> Row(verticalAlignment = Alignment.CenterVertically) {
                                WidgetGlyph(icon, white, WidgetDims.d22); Spacer(GlanceModifier.width(Space.s)); Text(name, style = textStyle(white, 13f, g, FontWeight.Bold), maxLines = 1)
                            }
                            else -> Column {
                                WidgetGlyph(icon, white, if (size.rows >= 3) WidgetDims.d40 else WidgetDims.d26); Spacer(GlanceModifier.height(Space.xs))
                                Text(name, style = textStyle(white, 14f, g, FontWeight.Bold), maxLines = if (size.rows >= 3) 2 else 1)
                            }
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val BASE = 110f
        const val MAX_GROW = 1.4f
        const val TAB_SHARE = 0.42f
        val TAB_H = WidgetDims.d28
        val TAB_H_SMALL = WidgetDims.d14
        val FRONT_TOP = WidgetDims.d40 - WidgetDims.d6
        val FRONT_TOP_SMALL = WidgetDims.d10
        /** The page behind: a shade darker than the one in front. */
        val PAGE_BACK = Color.White.copy(alpha = 0.7f)
    }
}
