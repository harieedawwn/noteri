package vn.noteri.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.unit.ColorProvider
import vn.noteri.core.design.WidgetDims
import java.time.LocalDate

/** Widget text sizes (sp). Small on purpose: a widget is read at arm's length for its content, so words win over headings. */
internal object WidgetType {
    const val TITLE = 12.5f
    const val BODY = 11.5f
    const val SMALL = 10f
    const val MICRO = 8.5f
    /** Height of one text row over its size, font padding included. */
    const val ROW = 1.34f
}

/** Height in dp of [lines] rows of [sp] text at the widget's own scale. */
internal fun rowDp(sp: Float, scale: Float, lines: Int = 1): Float = sp * scale * WidgetType.ROW * lines

/** How many rows of [each] dp fit [free] dp. */
internal fun fitRows(free: Float, each: Float, max: Int = 99): Int = if (each <= 0f) 0 else (free / each).toInt().coerceIn(0, max)

internal val DpSize.w: Float get() = width.value
internal val DpSize.h: Float get() = height.value

/** "Thứ Tư, 30/12"; "T4 30/12" when [short]. */
internal fun dayTitle(d: LocalDate, short: Boolean): String =
    if (short) "${CalendarText.weekday(d.dayOfWeek)} ${d.dayOfMonth}/${d.monthValue}" else "${CalendarText.weekdayLong(d.dayOfWeek).replaceFirstChar { it.uppercase() }}, ${d.dayOfMonth}/${d.monthValue}"

internal fun bold(c: ColorProvider, sp: Float, scale: Float) = textStyle(c, sp, scale, FontWeight.Bold)

/** The coloured bar in front of an event or a lesson. */
@Composable
internal fun Bar(color: ColorProvider, height: Dp) = Box(GlanceModifier.size(WidgetDims.d3, height).cornerRadius(WidgetDims.d2).background(color)) {}

/**
 * Fill of a day. A colour the user gave the day is shown as it is, whatever else the day means (orange stays orange); an
 * important day without one takes the accent, stronger as it comes closer.
 */
internal fun dayFill(cell: DayCell, accent: Color): Color? {
    val own = cell.color?.let { vn.noteri.core.design.DayColors.all.getOrNull(it) }
    return own ?: if (cell.heat != Heat.NONE) accent.copy(alpha = cell.heat.alpha) else null
}

/** Whether text on [dayFill] must use the colour that reads on it instead of the widget's own ink. */
internal fun strongFill(cell: DayCell): Boolean = cell.color != null || cell.heat == Heat.FULL
