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
    Box(frame) {
        when (kind) {
            WidgetKind.PAGE, WidgetKind.STICKY ->
                content.page?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    ?: Hint("Chọn trang", pal, dark)
            WidgetKind.MONTH -> MockMonth(pal, dark, style)
            WidgetKind.WEEK -> MockWeek(pal, dark, style.textScale)
            WidgetKind.AGENDA -> MockAgenda(pal, dark, style.textScale)
            WidgetKind.COUNTDOWN -> Column(Modifier.fillMaxSize().padding(Space.s), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("${content.days ?: 12}", color = pal.accent(dark), fontSize = sp(34f, style.textScale), fontWeight = FontWeight.Bold)
                Text("ngày nữa", color = pal.text2(dark), fontSize = sp(11f, style.textScale))
                Text(content.title ?: "Thi cuối kỳ", color = pal.text(dark), fontSize = sp(12f, style.textScale), textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            WidgetKind.FOLDER -> MockFolder(content.title ?: "Giải tích 1", style)
            WidgetKind.MINI -> MockMini(pal, dark, style.textScale)
            WidgetKind.TIMETABLE -> MockTimetable(pal, dark, style.textScale)
            WidgetKind.QUICK -> Column(Modifier.fillMaxSize().padding(Space.m), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("+", color = pal.accent(dark), fontSize = sp(30f, style.textScale), fontWeight = FontWeight.Medium)
                Text("Chạm để ghi nhanh", color = pal.text2(dark), fontSize = sp(12f, style.textScale), textAlign = TextAlign.Center)
            }
        }
    }
}

private fun sp(v: Float, s: Float): TextUnit = (v * s * systemScaleCap()).sp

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
private fun MockMini(pal: WidgetPalette, dark: Boolean, s: Float) {
    val today = LocalDate.now()
    val weeks = WidgetGrid.month(java.time.YearMonth.from(today), today, sampleMarks, emptyMap(), 0)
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
                    val fill = cell.color?.let { DayColors.all.getOrNull(it) }
                    Text("${cell.date.dayOfMonth}", Modifier.clip(RoundedCornerShape(WidgetDims.d9)).let { m -> if (cell.isToday) m.background(pal.accent(dark)) else if (fill != null) m.background(fill) else m }.padding(horizontal = WidgetDims.d3),
                        color = if (cell.isToday) Color.White else fill?.let { onDayColor(it) } ?: if (cell.inMonth) pal.text(dark) else pal.text2(dark), fontSize = sp(10f, s))
                }
            }
        }
    }
}

@Composable
private fun MockTimetable(pal: WidgetPalette, dark: Boolean, s: Float) {
    val d = LocalDate.now()
    val rows = listOf(Triple("Giải tích 1", "A2-301", "7:30–9:10"), Triple("Cơ sở dữ liệu", "B4-105", "9:30–11:10"), Triple("Vật lý đại cương 2", "", "13:00–14:40"))
    Column(Modifier.fillMaxSize().padding(Space.m), verticalArrangement = Arrangement.spacedBy(WidgetDims.d6)) {
        Text("${CalendarText.weekdayLong(d.dayOfWeek).replaceFirstChar { it.uppercase() }}, ${d.dayOfMonth}/${d.monthValue}", color = pal.text(dark), fontSize = sp(14f, s), fontWeight = FontWeight.Bold)
        rows.forEachIndexed { i, (n, room, t) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                Box(Modifier.size(width = Space.xs, height = Space.xl).background(DayColors.all[i + 1], RoundedCornerShape(WidgetDims.d2)))
                Column(Modifier.weight(1f)) {
                    Text(n, color = pal.text(dark), fontSize = sp(13f, s), fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (room.isNotEmpty()) Text(room, color = pal.text2(dark), fontSize = sp(10f, s))
                }
                Text(t, color = if (i == 0) pal.accent(dark) else pal.text2(dark), fontSize = sp(11f, s), fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun MockWeek(pal: WidgetPalette, dark: Boolean, s: Float) {
    val today = LocalDate.now()
    val week = WidgetGrid.week(today, today, sampleMarks, sampleLabels())
    Row(Modifier.fillMaxSize().padding(horizontal = WidgetDims.d6, vertical = WidgetDims.d3)) {
        for (cell in week) {
            val fill = cell.color?.let { DayColors.all.getOrNull(it) }
            Column(Modifier.weight(1f).padding(horizontal = WidgetDims.d2), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(CalendarText.weekday(cell.date.dayOfWeek), color = pal.text2(dark), fontSize = sp(10f, s))
                Box(
                    Modifier.padding(top = WidgetDims.d2, bottom = WidgetDims.d2 / 2).clip(RoundedCornerShape(WidgetDims.d10)).background(fill ?: if (cell.isToday) pal.line(dark) else Color.Transparent).padding(horizontal = WidgetDims.d6, vertical = WidgetDims.d2 / 2),
                ) { Text("${cell.date.dayOfMonth}", color = fill?.let { onDayColor(it) } ?: if (cell.isToday) pal.accent(dark) else pal.text(dark), fontSize = sp(13f, s), fontWeight = FontWeight.Bold) }
                if (cell.labels.isNotEmpty()) Box(Modifier.fillMaxWidth().size(WidgetDims.d3).background(fill ?: pal.accent(dark), RoundedCornerShape(WidgetDims.d2)))
                for (l in cell.labels.take(WEEK_LABELS)) {
                    Text(l, Modifier.padding(top = WidgetDims.d2), color = pal.text(dark), fontSize = sp(9f, s), lineHeight = sp(10f, s), textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun MockAgenda(pal: WidgetPalette, dark: Boolean, s: Float) {
    val d = LocalDate.now()
    val lines = listOf(Triple("Giải tích 1 — Đạo hàm riêng", "7:30", false), Triple("Nộp bài tập lớn môn Cơ sở dữ liệu", null, false), Triple("Mua giấy A4", null, true))
    Column(Modifier.fillMaxSize().padding(Space.m), verticalArrangement = Arrangement.spacedBy(WidgetDims.d6)) {
        Text("${CalendarText.weekdayLong(d.dayOfWeek).replaceFirstChar { it.uppercase() }}, ${d.dayOfMonth}/${d.monthValue}", color = pal.text(dark), fontSize = sp(15f, s), fontWeight = FontWeight.Bold)
        lines.forEachIndexed { i, (t, time, done) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                if (i == 0) Box(Modifier.size(width = Space.xs, height = Space.l).background(pal.accent(dark), RoundedCornerShape(WidgetDims.d2)))
                else Box(Modifier.size(Space.l).background(if (done) pal.accent(dark) else pal.text2(dark), RoundedCornerShape(Space.s)).padding(WidgetDims.ring).background(if (done) pal.accent(dark) else pal.bg(dark).copy(alpha = 1f), RoundedCornerShape(Space.s)))
                Text(t, Modifier.weight(1f), color = if (done) pal.text2(dark) else pal.text(dark), fontSize = sp(13f, s), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
                time?.let { Text(it, color = pal.text2(dark), fontSize = sp(11f, s)) }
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
