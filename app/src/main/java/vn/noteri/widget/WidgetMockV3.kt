package vn.noteri.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import vn.noteri.core.design.onDayColor
import java.time.LocalDate

/* Compose copies of the v3 widgets (P34): the config preview and the screenshot tests draw these, sized like the Glance layouts. */

private fun title(d: LocalDate) = "${CalendarText.weekdayLong(d.dayOfWeek).replaceFirstChar { it.uppercase() }}, ${d.dayOfMonth}/${d.monthValue}"

@Composable
internal fun MockCountdown(pal: WidgetPalette, dark: Boolean, s: Float, content: MockContent, size: DpSize) {
    val days = content.days ?: 12
    val u = Urgency.of(days)
    val tone = u.color ?: if (u == Urgency.PAST) pal.text2(dark) else pal.accent(dark)
    val name = content.title ?: "Thi cuối kỳ"
    if (size.rows <= 1 && size.cols >= 2) {
        Row(Modifier.fillMaxSize().padding(Space.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Text("$days", color = tone, fontSize = sp(26f, s), fontWeight = FontWeight.Bold)
            Column { Text(name, color = pal.text(dark), fontSize = sp(12f, s), maxLines = 1, overflow = TextOverflow.Ellipsis); Text("ngày nữa", color = pal.text2(dark), fontSize = sp(10f, s)) }
        }
        return
    }
    val tiny = size.cols <= 1
    val num = (minOf(size.width.value, size.height.value) * 0.42f).coerceIn(if (tiny) 16f else 28f, 96f)
    Column(Modifier.fillMaxSize().padding(if (tiny) WidgetDims.d6 else Space.m), Arrangement.Center, Alignment.CenterHorizontally) {
        Text("$days", color = tone, fontSize = sp(num, s), fontWeight = FontWeight.Bold)
        if (!tiny) {
            Text("ngày nữa", color = pal.text2(dark), fontSize = sp(11f, s))
            Text(name, color = pal.text(dark), fontSize = sp(12f, s), fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (size.cols >= 4) Text(LocalDate.now().plusDays(days.toLong()).let { "${CalendarText.weekdayLong(it.dayOfWeek)}, ${it.dayOfMonth}/${it.monthValue}/${it.year}" }, color = pal.text2(dark), fontSize = sp(11f, s))
            val w = size.width - Space.m * 2
            Box(Modifier.padding(top = Space.s).width(w).height(WidgetDims.d6).clip(RoundedCornerShape(WidgetDims.d3)).background(pal.line(dark))) {
                Box(Modifier.width(w * Urgency.fill(days)).fillMaxHeight().background(u.color ?: pal.accent(dark)))
            }
        }
    }
}

@Composable
internal fun MockQuick(pal: WidgetPalette, dark: Boolean, s: Float, size: DpSize) {
    if (size.cols <= 1) { Box(Modifier.fillMaxSize(), Alignment.Center) { Text("+", color = pal.accent(dark), fontSize = sp(28f, s), fontWeight = FontWeight.Medium) }; return }
    if (size.rows <= 1) {
        Row(Modifier.fillMaxSize().padding(horizontal = Space.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Text("+", color = pal.accent(dark), fontSize = sp(26f, s)); Text("Chạm để ghi nhanh", color = pal.text(dark), fontSize = sp(13f, s), fontWeight = FontWeight.Medium, maxLines = 1)
        }
        return
    }
    Row(Modifier.fillMaxSize().padding(Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(WidgetDims.d18)).background(pal.accent(dark)), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("+", color = Color.White, fontSize = sp(26f, s)); Text("Chạm để ghi nhanh", color = Color.White, fontSize = sp(11f, s), textAlign = TextAlign.Center)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                for (t in listOf("Ghi âm", "Việc")) Box(Modifier.weight(1f).clip(RoundedCornerShape(WidgetDims.d18)).background(pal.line(dark)).padding(vertical = Space.s), Alignment.Center) {
                    Text(t, color = pal.text(dark), fontSize = sp(12f, s), fontWeight = FontWeight.Medium)
                }
            }
        }
        if (size.cols >= 4) Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(WidgetDims.d18)).background(pal.line(dark)).padding(Space.s), Alignment.Center) {
            Column(verticalArrangement = Arrangement.spacedBy(WidgetDims.d6)) {
                repeat(4) { Box(Modifier.fillMaxWidth(if (it == 3) 0.5f else 1f).height(WidgetDims.d3).background(pal.text2(dark).copy(alpha = 0.5f), RoundedCornerShape(WidgetDims.d2))) }
            }
        }
    }
}

@Composable
internal fun MockAgenda(pal: WidgetPalette, dark: Boolean, s: Float, size: DpSize) {
    val d = LocalDate.now()
    val warn = Urgency.NEAR.color!!
    Column(Modifier.fillMaxSize().padding(horizontal = Space.m).padding(top = Space.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title(d), Modifier.weight(1f), color = pal.text(dark), fontSize = sp(15f, s), fontWeight = FontWeight.Bold, maxLines = 1)
            Box(Modifier.size(WidgetDims.d44), Alignment.Center) { Box(Modifier.size(WidgetDims.d28).background(pal.accent(dark), RoundedCornerShape(WidgetDims.d14)), Alignment.Center) { Text("+", color = Color.White, fontSize = sp(18f, 1f)) } }
        }
        val titles = size.rows >= 3
        fun head(t: String, c: Color = pal.text2(dark)) = @Composable { Text(t, Modifier.padding(top = Space.xs), color = c, fontSize = sp(11f, s), fontWeight = FontWeight.Medium) }
        if (titles) head("Sắp tới")()
        Line(pal, dark, s, "Giải tích 1 — Đạo hàm riêng", "7:30", null, false, pal.accent(dark))
        Line(pal, dark, s, "Nộp bài tập lớn môn Cơ sở dữ liệu", null, null, false, null)
        if (size.rows >= 3) {
            Line(pal, dark, s, "Mua giấy A4", null, null, true, null)
            if (titles) head("Quá hạn", warn)()
            Line(pal, dark, s, "Đóng học phí", null, "28/11", false, null)
        }
    }
}

@Composable
private fun Line(pal: WidgetPalette, dark: Boolean, s: Float, text: String, time: String?, late: String?, done: Boolean, bar: Color?) {
    Row(Modifier.fillMaxWidth().height(WidgetDims.d44), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(WidgetDims.d44), Alignment.Center) {
            if (bar != null) Box(Modifier.size(width = Space.xs, height = Space.xl).background(bar, RoundedCornerShape(WidgetDims.d2)))
            else Box(Modifier.size(Space.l + WidgetDims.d2).background(if (done) pal.accent(dark) else pal.text2(dark), RoundedCornerShape(Space.s)).padding(WidgetDims.ring).background(if (done) pal.accent(dark) else pal.bg(dark).copy(alpha = 1f), RoundedCornerShape(Space.s)))
        }
        Text(text, Modifier.weight(1f), color = if (done) pal.text2(dark) else pal.text(dark), fontSize = sp(13f, s), maxLines = 2, overflow = TextOverflow.Ellipsis, textDecoration = if (done) TextDecoration.LineThrough else null)
        (time ?: late)?.let { Text(it, Modifier.padding(start = Space.xs), color = if (late != null) Urgency.NEAR.color!! else pal.text2(dark), fontSize = sp(11f, s)) }
    }
}

@Composable
internal fun MockTimetable(pal: WidgetPalette, dark: Boolean, s: Float, size: DpSize) {
    val rows = listOf(Triple("Giải tích 1", "A2-301", "7:30–9:10"), Triple("Cơ sở dữ liệu", "B4-105", "9:30–11:10"), Triple("Vật lý đại cương 2", "", "13:00–14:40"))
    Column(Modifier.fillMaxSize().padding(Space.m), verticalArrangement = Arrangement.spacedBy(WidgetDims.d6)) {
        Text(title(LocalDate.now()), color = pal.text(dark), fontSize = sp(14f, s), fontWeight = FontWeight.Bold, maxLines = 1)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(WidgetDims.d14)).background(pal.line(dark)).padding(Space.s), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Box(Modifier.size(width = Space.xs, height = Space.xxl).background(DayColors.all[1], RoundedCornerShape(WidgetDims.d2)))
            Column(Modifier.weight(1f)) {
                Text("Đang học", color = pal.accent(dark), fontSize = sp(10f, s), fontWeight = FontWeight.Bold)
                Text(rows[0].first, color = pal.text(dark), fontSize = sp(14f, s), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("còn 25 phút", color = pal.text(dark), fontSize = sp(12f, s), fontWeight = FontWeight.Medium, maxLines = 1)
        }
        if (size.rows >= 3) rows.forEachIndexed { i, (n, room, t) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                Box(Modifier.size(width = Space.xs, height = Space.xl).background(DayColors.all[i + 1], RoundedCornerShape(WidgetDims.d2)))
                Column(Modifier.weight(1f)) {
                    Text(n, color = if (i == 0) pal.text2(dark) else pal.text(dark), fontSize = sp(13f, s), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (room.isNotEmpty() && size.cols >= 4) Text(room, color = pal.text2(dark), fontSize = sp(10f, s))
                }
                Text(t, color = if (i == 1) pal.accent(dark) else pal.text2(dark), fontSize = sp(11f, s), fontWeight = if (i == 1) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
internal fun MockWeek(pal: WidgetPalette, dark: Boolean, s: Float, size: DpSize) {
    val today = LocalDate.now()
    val marks = mapOf(
        today.plusDays(2).toString() to vn.noteri.core.data.today.DayMark(today.plusDays(2).toString(), 1, null),
        today.plusDays(1).toString() to vn.noteri.core.data.today.DayMark(today.plusDays(1).toString(), null, null, true),
    )
    val labels = mapOf(
        today to listOf("Giải tích 1", "Nộp bài tập lớn", "Họp nhóm", "Mua giấy A4"), today.plusDays(1) to listOf("Họp nhóm đồ án"),
        today.plusDays(2) to listOf("Thi giữa kỳ", "Ôn tập"), today.minusDays(1) to listOf("Đi Đà Lạt"),
    )
    val week = WidgetGrid.week(today, today, marks, labels, maxLabels = 3)
    val header = size.rows >= 2
    val lines = if (size.height.value >= 180f) 2 else 1
    val room = ((size.height.value - (if (header) 24f else 0f) - 50f) / (15f * lines)).toInt().coerceIn(0, 6)
    Column(Modifier.fillMaxSize().padding(WidgetDims.d6)) {
        if (header) Row(Modifier.fillMaxWidth().padding(start = WidgetDims.d6), verticalAlignment = Alignment.CenterVertically) {
            Text(CalendarText.monthTitle(java.time.YearMonth.from(today)), Modifier.weight(1f), color = pal.text(dark), fontSize = sp(14f, s), fontWeight = FontWeight.Bold, maxLines = 1)
            Text("Tuần ${vn.noteri.feature.calendar.weekNumber(week.first().date, true)}", color = pal.text2(dark), fontSize = sp(10f, s))
        }
        Row(Modifier.fillMaxWidth().weight(1f)) {
            week.forEachIndexed { i, cell ->
                if (i > 0) Box(Modifier.width(Sizes.hairline).fillMaxHeight().padding(vertical = WidgetDims.d6).background(pal.line(dark)))
                WeekDay(cell, pal, dark, s, room, lines)
            }
        }
    }
}

@Composable
private fun RowScope.WeekDay(cell: DayCell, pal: WidgetPalette, dark: Boolean, s: Float, room: Int, lines: Int) {
    val base = cell.color?.let { DayColors.all.getOrNull(it) }
    val fill = heatFill(cell, base, pal.accent(dark))
    val strong = fill != null && (cell.heat == Heat.FULL || cell.heat == Heat.NONE)
    val numColor = if (strong) onDayColor(base ?: pal.accent(dark)) else if (cell.isToday) pal.accent(dark) else pal.text(dark)
    Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal = WidgetDims.d2), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(CalendarText.weekday(cell.date.dayOfWeek), color = if (cell.isToday) pal.accent(dark) else pal.text2(dark), fontSize = sp(10f, s), fontWeight = if (cell.isToday) FontWeight.Bold else FontWeight.Normal)
        val ring = if (cell.isToday) Modifier.clip(RoundedCornerShape(WidgetDims.d10)).background(pal.accent(dark)).padding(WidgetDims.ring) else Modifier
        Box(Modifier.padding(vertical = WidgetDims.d2).then(ring)) {
            Text("${cell.date.dayOfMonth}", Modifier.clip(RoundedCornerShape(WidgetDims.d10)).background(fill ?: if (cell.isToday) pal.bg(dark).copy(alpha = 1f) else Color.Transparent).padding(horizontal = WidgetDims.d6, vertical = Sizes.hairline), color = numColor, fontSize = sp(13f, s), fontWeight = FontWeight.Bold)
        }
        val shown = if (cell.labels.size > room && room >= 2) room - 1 else room
        for (l in cell.labels.take(shown)) Row(Modifier.fillMaxWidth().padding(top = WidgetDims.d2), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = WidgetDims.d3, height = WidgetDims.d10 * lines).background(base ?: pal.accent(dark), RoundedCornerShape(WidgetDims.d2)))
            Text(l, Modifier.padding(start = WidgetDims.d2), color = pal.text(dark), fontSize = sp(9f, s), maxLines = lines, overflow = TextOverflow.Clip)
        }
        if (cell.labels.size > shown && room >= 1) Text("+${cell.labels.size - shown}", color = pal.text2(dark), fontSize = sp(9f, s), fontWeight = FontWeight.Medium)
    }
}
