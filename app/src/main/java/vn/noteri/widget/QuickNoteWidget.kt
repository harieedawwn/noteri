package vn.noteri.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import vn.noteri.R
import vn.noteri.core.design.Space

/** "Ghi nhanh": a sticky-note look; a tap opens the quick-capture card (P25) without launching the app. */
class QuickNoteWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val style = context.container.widgetStyles.get(GlanceAppWidgetManager(context).getAppWidgetId(id))
        provideContent { Content(context, style) }
    }

    @Composable
    private fun Content(context: Context, style: WidgetStyle) {
        val pal = WidgetPalette.of(style)
        WidgetFrame(style, pal) {
            Column(GlanceModifier.fillMaxSize().padding(Space.m).clickable(actionStartActivity(vn.noteri.feature.capture.QuickCapture.intent(context))), Alignment.CenterVertically, Alignment.CenterHorizontally) {
                Text("+", style = textStyle(pal.accentP(), 30f, style.textScale, FontWeight.Medium))
                Text(context.getString(R.string.widget_quick_hint), style = textStyle(pal.text2P(), 12f, style.textScale).copy(textAlign = TextAlign.Center))
            }
        }
    }

    companion object { const val QUICK_LINK = "noteri://capture" }
}
