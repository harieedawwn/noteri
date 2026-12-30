package vn.noteri.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as FixedColor
import androidx.glance.color.ColorProvider as DayNight
import androidx.glance.unit.ColorProvider
import java.time.LocalDate

/** The widget's colours: its style over the app's current Look and tone. */
internal suspend fun Context.widgetPalette(style: WidgetStyle) = WidgetPalette.of(style, container.settings.current())

internal fun fixed(c: Color): ColorProvider = FixedColor(c)
internal fun WidgetPalette.bgP() = DayNight(bgDay, bgNight)
internal fun WidgetPalette.textP() = DayNight(textDay, textNight)
internal fun WidgetPalette.text2P() = DayNight(text2Day, text2Night)
internal fun WidgetPalette.accentP() = DayNight(accentDay, accentNight)
/** Text and icons on an accent fill: white or ink, whichever reads better on that accent. */
internal fun WidgetPalette.onAccentP() = DayNight(vn.noteri.core.design.onDayColor(accentDay), vn.noteri.core.design.onDayColor(accentNight))
internal fun WidgetPalette.lineP() = DayNight(lineDay, lineNight)

/**
 * Widget text follows the widget's own size slider; the system font scale is capped at [MAX_SYSTEM_SCALE] so a large
 * phone font setting does not turn every label into "…" in the small cells (user report after P13).
 */
internal fun textStyle(color: ColorProvider, size: Float, scale: Float = 1f, weight: FontWeight = FontWeight.Normal) =
    TextStyle(color = color, fontSize = (size * scale * systemScaleCap()).sp, fontWeight = weight)

internal const val MAX_SYSTEM_SCALE = 1.15f

/** Factor that undoes the part of the system font scale above [MAX_SYSTEM_SCALE] (sp already includes the full scale). */
internal fun systemScaleCap(fontScale: Float = android.content.res.Resources.getSystem().configuration.fontScale): Float =
    if (fontScale <= MAX_SYSTEM_SCALE) 1f else MAX_SYSTEM_SCALE / fontScale

/** Rounded background with the optional border (Glance has no border modifier: a coloured box with an inset child). */
@Composable
internal fun WidgetFrame(style: WidgetStyle, pal: WidgetPalette, modifier: GlanceModifier = GlanceModifier, content: @Composable () -> Unit) {
    val b = style.border.dp
    val r = style.corner
    if (b == 0) {
        Box(modifier.fillMaxSize().background(pal.bgP()).cornerRadius(r.dp)) { content() }
    } else {
        Box(modifier.fillMaxSize().background(fixed(Color(style.borderColor))).cornerRadius(r.dp).padding(b.dp)) {
            Box(GlanceModifier.fillMaxSize().background(pal.bgP()).cornerRadius((r - b).coerceAtLeast(0).dp)) { content() }
        }
    }
}

/** Intents the widgets fire. Deep links are read by MainActivity (`noteri://doc/<id>?page=n`, `noteri://folder/<id>`, `noteri://today`). */
object WidgetIntents {
    fun peek(c: Context, docId: String, page: Int, widgetId: Int) = Intent(c, PagePeekActivity::class.java)
        .setData(Uri.parse("noteri://peek/$widgetId")).putExtra(EXTRA_DOC, docId).putExtra(EXTRA_PAGE, page).putExtra(EXTRA_WIDGET, widgetId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)

    fun day(c: Context, date: LocalDate) = Intent(c, DayPeekActivity::class.java)
        .setData(Uri.parse("noteri://day/$date")).putExtra(EXTRA_DATE, date.toString())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)

    fun config(c: Context, widgetId: Int) = Intent(c, WidgetConfigActivity::class.java)
        .setData(Uri.parse("noteri://widget-config/$widgetId")).putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun link(c: Context, uri: String) = Intent(Intent.ACTION_VIEW, Uri.parse(uri), c, vn.noteri.MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun doc(c: Context, docId: String, page: Int) = link(c, "noteri://doc/$docId?page=$page")

    const val EXTRA_DOC = "docId"
    const val EXTRA_PAGE = "page"
    const val EXTRA_WIDGET = "widgetId"
    const val EXTRA_DATE = "date"
}

internal fun isNight(c: Context): Boolean = c.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
/** The accent of the theme that is on right now, for blends that need one plain colour. */
internal fun WidgetPalette.accentNow(c: Context) = if (isNight(c)) accentNight else accentDay
