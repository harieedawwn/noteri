package vn.noteri.widget

import vn.noteri.core.design.NoteriIcons
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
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
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import kotlinx.coroutines.flow.first
import vn.noteri.R
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import vn.noteri.feature.capture.QuickCapture
import java.time.LocalDate

/** "Ghi nhanh": write / record / add a to-do in one tap, plus the latest quick note when there is room. */
class QuickNoteWidget : GlanceAppWidget() {
    override val sizeMode = responsive(1 to 1, 2 to 1, 2 to 2, 4 to 2, 4 to 3)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val style = c.widgetStyles.get(wid)
        val (w, h) = WidgetSizes.of(context, wid)
        val dm = context.resources.displayMetrics
        // The newest document of the "Ghi nhanh" folder, drawn like the page widget so it is sharp at any size.
        val latest = if (w >= LATEST_MIN_DP) runCatching {
            val folder = c.library.folders.first().firstOrNull { it.parentId == null && it.name == context.getString(R.string.capture_folder) }
            val doc = folder?.let { f -> c.library.docs.first().filter { it.folderId == f.id && it.deletedAt == null }.maxByOrNull { it.updatedAt } }
            doc?.let { PageBitmaps.load(c, wid, it.id, 0, (w / 2 * dm.density).toInt(), (h * dm.density).toInt(), WidgetBitmapSize.budget(dm.widthPixels, dm.heightPixels, 3))?.bitmap to it.id }
        }.getOrNull() else null
        val pal = context.widgetPalette(style)
        provideContent { Content(context, style, pal, latest?.first, latest?.second) }
    }

    @Composable
    internal fun Content(context: Context, style: WidgetStyle, pal: WidgetPalette, latest: Bitmap?, latestId: String?) {
        val size = LocalSize.current
        val g = size.grow(BASE, BASE) * style.textScale
        val write = QuickCapture.intent(context)
        WidgetFrame(style, pal) {
            when {
                size.cols <= 1 -> Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity(write)), Alignment.Center) {
                    WidgetGlyph(NoteriIcons.Edit, pal.accentP(), WidgetDims.d28, context.getString(R.string.widget_quick))
                }
                size.rows <= 1 -> Row(GlanceModifier.fillMaxSize().padding(horizontal = Space.m).clickable(actionStartActivity(write)), verticalAlignment = Alignment.CenterVertically) {
                    WidgetGlyph(NoteriIcons.Edit, pal.accentP(), WidgetDims.d22)
                    Spacer(GlanceModifier.width(Space.s))
                    Text(context.getString(R.string.widget_quick_hint), GlanceModifier.defaultWeight(), textStyle(pal.textP(), 13f, g, FontWeight.Medium), maxLines = 1)
                }
                else -> Body(context, pal, size, g, latest, latestId)
            }
        }
    }

    @Composable
    private fun Body(context: Context, pal: WidgetPalette, size: DpSize, g: Float, latest: Bitmap?, latestId: String?) {
        val wide = size.cols >= 4
        Row(GlanceModifier.fillMaxSize().padding(Space.s)) {
            Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
                Box(GlanceModifier.fillMaxWidth().defaultWeight().cornerRadius(WidgetDims.d18).background(pal.accentP())
                    .clickable(actionStartActivity(QuickCapture.intent(context))), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        WidgetGlyph(NoteriIcons.Edit, pal.onAccentP(), if (size.rows >= 3) WidgetDims.d40 else WidgetDims.d26)
                        Text(context.getString(R.string.widget_quick), GlanceModifier.padding(top = WidgetDims.d2), textStyle(pal.onAccentP(), 13f, g, FontWeight.Bold), maxLines = 1)
                    }
                }
                Spacer(GlanceModifier.size(Space.xs))
                Row(GlanceModifier.fillMaxWidth()) {
                    Action(NoteriIcons.Mic, context.getString(R.string.widget_quick_record), WidgetIntents.link(context, "noteri://record"), pal, g, GlanceModifier.defaultWeight())
                    Spacer(GlanceModifier.width(Space.xs))
                    Action(NoteriIcons.CheckBox, context.getString(R.string.widget_quick_todo), WidgetIntents.day(context, LocalDate.now()), pal, g, GlanceModifier.defaultWeight())
                }
            }
            if (wide) {
                Spacer(GlanceModifier.width(Space.s))
                Box(GlanceModifier.defaultWeight().fillMaxHeight().cornerRadius(WidgetDims.d18).background(pal.lineP()), Alignment.Center) {
                    if (latest != null && latestId != null) {
                        Image(ImageProvider(latest), context.getString(R.string.widget_quick_latest), GlanceModifier.fillMaxSize().clickable(actionStartActivity(WidgetIntents.doc(context, latestId, 0))), ContentScale.Fit)
                    } else {
                        Text(context.getString(R.string.widget_quick_latest), GlanceModifier.padding(Space.s), textStyle(pal.text2P(), 11f, g).copy(textAlign = TextAlign.Center))
                    }
                }
            }
        }
    }

    @Composable
    private fun Action(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, intent: Intent, pal: WidgetPalette, g: Float, modifier: GlanceModifier) {
        Box(modifier.cornerRadius(WidgetDims.d18).background(pal.lineP()).padding(vertical = WidgetDims.d6).clickable(actionStartActivity(intent)), Alignment.Center) {
            // An icon and a word do not fit half of a small widget side by side: the word goes under the icon.
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WidgetGlyph(icon, pal.accentP(), WidgetDims.d22)
                Text(label, style = textStyle(pal.textP(), 10f, g, FontWeight.Medium), maxLines = 1)
            }
        }
    }

    companion object {
        const val QUICK_LINK = "noteri://capture"
        private const val BASE = 110f
        /** Below this width there is no room for the latest-note preview. */
        private const val LATEST_MIN_DP = 220
    }
}
