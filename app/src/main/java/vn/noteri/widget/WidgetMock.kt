package vn.noteri.widget

import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.onDayColor
import vn.noteri.core.data.today.DayMark
import java.time.LocalDate

/** What the preview shows for a [kind]; [page] is the rendered page bitmap for Page/Sticky, [title] a folder/countdown name. */
data class MockContent(val page: Bitmap? = null, val title: String? = null, val days: Int? = null)

/**
 * Compose copy of the Glance widgets' look: the config screen's live preview and the screenshot tests draw this, because
 * Glance output is RemoteViews and cannot be rendered off-device.
 */
@Composable
fun WidgetMock(kind: WidgetKind, style: WidgetStyle, dark: Boolean, content: MockContent, modifier: Modifier = Modifier) {
    val pal = WidgetPalette.of(style)
    val r = style.corner.dp
    val b = style.border.dp.dp
    val shape = RoundedCornerShape(r)
    val frame = modifier.clip(shape).let { if (b > Sizes.none) it.border(b, Color(style.borderColor), shape) else it }.background(pal.bg(dark))
    androidx.compose.foundation.layout.BoxWithConstraints(frame) {
        val size = androidx.compose.ui.unit.DpSize(maxWidth, maxHeight)
        when (kind) {
            WidgetKind.PAGE, WidgetKind.STICKY ->
                content.page?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    ?: Hint("Chọn trang", pal, dark)
            WidgetKind.MONTH -> MockMonth(pal, dark, style)
            WidgetKind.WEEK -> MockWeek(pal, dark, style.textScale, size)
            WidgetKind.AGENDA -> MockAgenda(pal, dark, style.textScale, size)
            WidgetKind.COUNTDOWN -> MockCountdown(pal, dark, style.textScale, content, size)
            WidgetKind.FOLDER -> MockFolder(content.title ?: "Giải tích 1", style)
            WidgetKind.MINI -> MockMini(pal, dark, style.textScale, style.attention)
            WidgetKind.TIMETABLE -> MockTimetable(pal, dark, style.textScale, size)
            WidgetKind.QUICK -> MockQuick(pal, dark, style.textScale, size)
        }
    }
}

internal fun sp(v: Float, s: Float): TextUnit = (v * s * systemScaleCap()).sp

@Composable
private fun Hint(t: String, pal: WidgetPalette, dark: Boolean) = Box(Modifier.fillMaxSize(), Alignment.Center) { Text(t, Modifier.padding(Space.s), color = pal.text2(dark), fontSize = sp(13f, 1f), textAlign = TextAlign.Center) }

private val sampleMarks = mapOf(
    LocalDate.now().plusDays(2).toString() to DayMark(LocalDate.now().plusDays(2).toString(), 1, null),
    LocalDate.now().minusDays(3).toString() to DayMark(LocalDate.now().minusDays(3).toString(), 4, null),
)

private fun sampleLabels(): DayLabels {
    val t = LocalDate.now()
    return mapOf(t to listOf("Giải tích 1", "Nộp bài tập"), t.plusDays(1) to listOf("Họp nhóm đồ án"), t.plusDays(2) to listOf("Thi giữa kỳ"), t.minusDays(3) to listOf("Đi Đà Lạt"))
}

@Composable
private fun MockMonth(pal: WidgetPalette, dark: Boolean, style: WidgetStyle) {
    val s = style.textScale
    val today = LocalDate.now()
    val important = today.plusDays(5)
    val marks = sampleMarks + (important.toString() to DayMark(important.toString(), null, "Kiểm tra Lý", true))
    val weeks = WidgetGrid.month(java.time.YearMonth.from(today), today, marks, sampleLabels(), monday = style.mondayFirst, attention = style.attention)
    Column(Modifier.fillMaxSize().padding(Space.s)) {
        Text(CalendarText.monthTitle(java.time.YearMonth.from(today)), Modifier.fillMaxWidth(), color = pal.text(dark), fontSize = sp(14f, s), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (style.attention) Text("Còn 5 ngày: Kiểm tra Lý", Modifier.fillMaxWidth(), color = pal.text(dark), fontSize = sp(11f, s), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth().padding(vertical = WidgetDims.d2)) { for (l in CalendarText.weekdayShort(style.mondayFirst)) Text(l, Modifier.weight(1f), color = pal.text2(dark), fontSize = sp(10f, s), textAlign = TextAlign.Center) }
        for (w in weeks) Row(Modifier.fillMaxWidth().weight(1f)) {
            for (cell in w) {
                val base = cell.color?.let { DayColors.all.getOrNull(it) }
                val fill = if (cell.heat != Heat.NONE) (base ?: pal.accent(dark)).copy(alpha = cell.heat.alpha) else base
                val strong = fill != null && (cell.heat == Heat.FULL || cell.heat == Heat.NONE)
                val num = if (strong) onDayColor(base ?: pal.accent(dark)) else if (cell.inMonth) pal.text(dark) else pal.text2(dark)
                Column(
                    Modifier.weight(1f).fillMaxSize().padding(Sizes.hairline).clip(RoundedCornerShape(Space.s))
                        .let { m -> if (fill != null) m.background(fill) else m }
                        .let { m -> if (cell.isToday) m.border(WidgetDims.ring, pal.accent(dark), RoundedCornerShape(Space.s)) else m },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${cell.date.dayOfMonth}", color = num, fontSize = sp(11f, s), fontWeight = if (cell.isToday) FontWeight.Bold else FontWeight.Medium)
                    for (l in cell.labels) Text(l, color = if (strong) onDayColor(base ?: pal.accent(dark)) else pal.text2(dark), fontSize = sp(8f, s), maxLines = if (cell.labels.size == 1) 2 else 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun MockMini(pal: WidgetPalette, dark: Boolean, s: Float, attention: Boolean) {
    val today = LocalDate.now()
    val weeks = WidgetGrid.month(java.time.YearMonth.from(today), today, sampleMarks + (today.plusDays(4).toString() to DayMark(today.plusDays(4).toString(), null, null, true)), emptyMap(), 0, attention = attention)
    Row(Modifier.fillMaxSize().padding(Space.m)) {
        Column(Modifier.width(WidgetDims.d96), Arrangement.Center, Alignment.CenterHorizontally) {
            Text(CalendarText.weekdayLong(today.dayOfWeek).replaceFirstChar { it.uppercase() }, color = pal.accent(dark), fontSize = sp(12f, s), fontWeight = FontWeight.Bold, maxLines = 1)
            Text("${today.dayOfMonth}", color = pal.text(dark), fontSize = sp(40f, s), fontWeight = FontWeight.Bold)
            Text(CalendarText.monthTitle(java.time.YearMonth.from(today)), color = pal.text2(dark), fontSize = sp(11f, s), maxLines = 1)
        }
        Column(Modifier.weight(1f).fillMaxSize().padding(start = Space.s)) {
            Row(Modifier.fillMaxWidth()) { for (l in CalendarText.weekdayShort()) Text(l, Modifier.weight(1f), color = pal.text2(dark), fontSize = sp(8f, s), textAlign = TextAlign.Center) }
            for (w in weeks) Row(Modifier.fillMaxWidth().weight(1f)) {
                for (cell in w) Box(Modifier.weight(1f).fillMaxSize(), Alignment.Center) {
                    val fill = heatFill(cell, cell.color?.let { DayColors.all.getOrNull(it) }, pal.accent(dark))
                    Text("${cell.date.dayOfMonth}", Modifier.clip(RoundedCornerShape(WidgetDims.d9)).let { m -> if (cell.isToday) m.background(pal.accent(dark)) else if (fill != null) m.background(fill) else m }.padding(horizontal = WidgetDims.d3),
                        color = if (cell.isToday) Color.White else fill?.let { onDayColor(it) } ?: if (cell.inMonth) pal.text(dark) else pal.text2(dark), fontSize = sp(10f, s))
                }
            }
        }
    }
}

@Composable
private fun MockFolder(name: String, style: WidgetStyle) {
    val col = vn.noteri.core.design.FolderColors.all[1]
    Box(Modifier.fillMaxSize().padding(Space.s), Alignment.BottomCenter) {
        Box(Modifier.fillMaxSize().background(col.back, RoundedCornerShape(WidgetDims.d18)))
        Box(Modifier.fillMaxWidth().padding(top = WidgetDims.d18).background(col.front, RoundedCornerShape(WidgetDims.d18)).padding(Space.m)) {
            Column {
                Text(name, color = Color.White, fontSize = sp(14f, style.textScale), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("8 mục", color = Color.White.copy(alpha = 0.8f), fontSize = sp(11f, style.textScale))
            }
        }
    }
}
