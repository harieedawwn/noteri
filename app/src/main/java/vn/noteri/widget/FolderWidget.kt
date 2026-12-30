package vn.noteri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import kotlinx.coroutines.flow.first
import vn.noteri.R
import vn.noteri.core.design.FolderColors
import vn.noteri.core.design.FolderIcons
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims

data class FolderData(val id: String, val name: String, val color: Int, val icon: Int)

/** "Thư mục": the pocket of the library with its colour and subject icon, filling the box at any size; tap opens the folder. */
class FolderWidget : NoteriWidget<FolderData?>() {
    override fun paletteStyle(style: WidgetStyle) = style.copy(bg = if (style.bg == WidgetBg.SYSTEM) WidgetBg.TRANSPARENT else style.bg)

    override suspend fun load(context: Context, wid: Int, style: WidgetStyle, box: DpSize): FolderData? =
        style.contentId?.let { id -> context.container.library.folders.first().firstOrNull { it.id == id } }?.let { FolderData(it.id, it.name, it.colorIndex, it.icon) }

    @Composable
    override fun Draw(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, d: FolderData?) {
        val size = LocalSize.current; val s = style.textScale
        val colors = FolderColors.of(d?.color ?: 6)
        val white = fixed(Color.White)
        val icon = FolderIcons.of(d?.icon ?: 0) ?: NoteriIcons.Folder
        val name = d?.name ?: context.getString(R.string.widget_pick_folder)
        val tall = size.h >= TALL
        val round = if (tall) WidgetDims.d18 else WidgetDims.d10
        WidgetFrame(style, pal) {
            Box(GlanceModifier.fillMaxSize().padding(if (tall) Space.xs else WidgetDims.d2).clickable(actionStartActivity(if (d == null) WidgetIntents.config(context, wid) else WidgetIntents.link(context, "noteri://folder/${d.id}")))) {
                // Back panel with its tab (one drawn outline), two pages, front panel.
                val edge = if (tall) Space.xs else WidgetDims.d2
                val back = if (tall) BACK_H else BACK_H_SMALL
                Image(ImageProvider(WidgetIcon.pocket((size.width - edge * 2).value, back.value, tall, context.resources.displayMetrics.density)), null,
                    GlanceModifier.fillMaxWidth().height(back), ContentScale.FillBounds, ColorFilter.tint(fixed(colors.back)))
                if (tall) {
                    Box(GlanceModifier.fillMaxWidth().padding(start = Space.l, end = Space.l, top = WidgetDims.d18)) { Box(GlanceModifier.fillMaxWidth().height(WidgetDims.d22).cornerRadius(WidgetDims.d6).background(fixed(PAGE_BACK))) {} }
                    Box(GlanceModifier.fillMaxWidth().padding(start = WidgetDims.d10, end = WidgetDims.d10, top = WidgetDims.d22)) { Box(GlanceModifier.fillMaxWidth().height(WidgetDims.d22).cornerRadius(WidgetDims.d6).background(white)) {} }
                }
                Box(GlanceModifier.fillMaxSize().padding(top = if (tall) FRONT_TOP else Space.s)) {
                    Box(GlanceModifier.fillMaxSize().cornerRadius(round).background(fixed(colors.front)).padding(horizontal = if (size.w < NARROW) Space.xs else WidgetDims.d10, vertical = if (tall) Space.s else WidgetDims.d2),
                        if (size.w < NARROW) Alignment.Center else if (tall) Alignment.BottomStart else Alignment.CenterStart) {
                        when {
                            size.w < NARROW -> WidgetGlyph(icon, white, WidgetDims.d18, name)
                            !tall -> Row(verticalAlignment = Alignment.CenterVertically) { WidgetGlyph(icon, white, WidgetDims.d18); Spacer(GlanceModifier.width(WidgetDims.d6)); Text(name, style = bold(white, WidgetType.BODY, s), maxLines = 1) }
                            else -> Column {
                                WidgetGlyph(icon, white, if (size.h >= BIG) WidgetDims.d40 else WidgetDims.d22)
                                Text(name, GlanceModifier.padding(top = WidgetDims.d2), bold(white, WidgetType.TITLE, s), maxLines = if (size.h >= BIG) 2 else 1)
                            }
                        }
                    }
                }
            }
        }
    }

    private companion object {
        const val TALL = 90f
        const val BIG = 150f
        const val NARROW = 84f
        val BACK_H = WidgetDims.d28 + WidgetDims.d26
        val BACK_H_SMALL = WidgetDims.d22
        val FRONT_TOP = WidgetDims.d28 + WidgetDims.d6
        /** The page behind: a shade darker than the one in front. */
        val PAGE_BACK = Color.White.copy(alpha = 0.7f)
    }
}
