package vn.noteri.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import vn.noteri.core.data.settings.ThemeRepository
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.SettingsBento
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Small live drawings that sit on the bento tiles and, bigger, on top of each page (the tile "becomes" the header). */
@Composable
fun SettingsPreview(page: SettingsPage, m: SettingsModel, modifier: Modifier = Modifier, height: Dp = SettingsBento.tilePreviewHeight) {
    val c = NoteriTheme.colors
    when (page) {
        SettingsPage.Look -> MiniApp(ThemeRepository.look(m.prefs, androidx.compose.foundation.isSystemInDarkTheme()), modifier.fillMaxWidth().height(height))
        SettingsPage.Library -> MiniLibrary(m.list, m.columns, modifier.fillMaxWidth().height(height))
        SettingsPage.Write -> SmoothingCanvas(m.ink.smoothing, modifier, height)
        SettingsPage.Gestures -> Box(modifier.fillMaxWidth().height(height), Alignment.Center) { FingerDots(2, c.accent) }
        SettingsPage.Today -> WeekStrip(m, modifier.fillMaxWidth().height(height))
        SettingsPage.Sound -> Waveform(if (m.prefs.uiSounds) c.accent else c.ink2, modifier.fillMaxWidth().height(height))
        SettingsPage.Widget -> StackedWidgets(modifier.fillMaxWidth().height(height))
        SettingsPage.Backup -> Box(modifier.fillMaxWidth().height(height), Alignment.Center) { Ring(0.72f) }
        SettingsPage.App -> AppBadge(m.updateAvailable, modifier.fillMaxWidth().height(height))
        SettingsPage.Root -> Unit
    }
}

/** Two folders over notes, as a grid or a list, like the first screen looks now. */
@Composable
private fun MiniLibrary(list: Boolean, columns: Int, modifier: Modifier) {
    val c = NoteriTheme.colors
    Canvas(modifier) {
        val gap = SettingsBento.fingerGap.toPx(); val r = androidx.compose.ui.geometry.CornerRadius(gap * 0.6f)
        val w = minOf(size.width, size.height * 2.6f); val x0 = 0f
        val fw = (w - gap) / 2; val fh = size.height * 0.38f
        listOf(1, 0).forEachIndexed { i, f -> drawRoundRect(vn.noteri.core.design.FolderColors.of(f).front, Offset(x0 + i * (fw + gap), 0f), androidx.compose.ui.geometry.Size(fw, fh), r) }
        val top = fh + gap; val rest = size.height - top
        if (list) for (i in 0 until 3) {
            val y = top + i * (rest + gap * 0.5f) / 3; val h = (rest - gap) / 3
            drawRoundRect(c.surface2, Offset(x0, y), androidx.compose.ui.geometry.Size(h, h), r)
            drawLine(c.ink2, Offset(x0 + h + gap, y + h / 2), Offset(x0 + w * (0.9f - i * 0.12f), y + h / 2), gap * 0.4f, StrokeCap.Round)
        } else { val cw = (w - gap * (columns - 1)) / columns; for (i in 0 until columns) drawRoundRect(c.surface2, Offset(x0 + i * (cw + gap), top), androidx.compose.ui.geometry.Size(cw, rest), r) }
    }
}

@Composable
fun FingerDots(n: Int, color: Color, modifier: Modifier = Modifier, pulse: Float = 0f) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(SettingsBento.fingerGap), verticalAlignment = Alignment.CenterVertically) {
        repeat(n) { i ->
            val s = 1f + 0.35f * pulse * (if (i % 2 == 0) 1f else 0.7f)
            Box(Modifier.size(SettingsBento.fingerDot * s).background(color.copy(alpha = 0.55f + 0.45f * pulse), CircleShape))
        }
    }
}

@Composable
private fun WeekStrip(m: SettingsModel, modifier: Modifier) {
    val c = NoteriTheme.colors
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until 7) {
            val fill = m.weekColors.getOrNull(i)?.let { DayColors.all[it.coerceIn(0, DayColors.all.lastIndex)] }
            val today = i == m.todayIndex
            Box(
                Modifier.size(SettingsBento.weekDot).background(fill ?: if (today) c.accent else c.surface2, CircleShape),
                contentAlignment = Alignment.Center,
            ) { if (today && fill != null) Box(Modifier.size(Space.s).background(c.accent, CircleShape)) }
        }
    }
}

@Composable
private fun Waveform(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val bar = SettingsBento.waveBar.toPx(); val gap = SettingsBento.waveGap.toPx()
        val n = (size.width / (bar + gap)).toInt().coerceAtLeast(1)
        for (i in 0 until n) {
            val amp = 0.25f + 0.75f * abs(sin(i * 0.7f) * cos(i * 0.23f))
            val h = size.height * amp
            val x = i * (bar + gap) + bar / 2
            drawLine(color, Offset(x, (size.height - h) / 2), Offset(x, (size.height + h) / 2), bar, StrokeCap.Round)
        }
    }
}

@Composable
private fun StackedWidgets(modifier: Modifier) {
    val c = NoteriTheme.colors
    Box(modifier, Alignment.CenterStart) {
        Box(Modifier.offset(x = SettingsBento.widgetMiniOffset * 2).size(SettingsBento.widgetMini).background(c.surface2, Shapes.field))
        Box(Modifier.offset(x = SettingsBento.widgetMiniOffset).size(SettingsBento.widgetMini).background(c.line, Shapes.field))
        Box(Modifier.size(SettingsBento.widgetMini).background(c.accent, Shapes.field))
    }
}

@Composable
fun Ring(progress: Float, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    Canvas(modifier.size(SettingsBento.ringSize)) {
        val w = SettingsBento.ringStroke.toPx(); val inset = w / 2
        val s = Size(size.width - w, size.height - w)
        drawArc(c.surface2, 0f, 360f, false, Offset(inset, inset), s, style = Stroke(w))
        drawArc(c.accent, -90f, 360f * progress, false, Offset(inset, inset), s, style = Stroke(w, cap = StrokeCap.Round))
    }
}

@Composable
private fun AppBadge(update: Boolean, modifier: Modifier) {
    val c = NoteriTheme.colors
    Box(modifier, Alignment.CenterStart) {
        Box(Modifier.size(SettingsBento.appIcon).background(c.accent, Shapes.field), Alignment.Center) {
            Icon(NoteriIcons.Pen, null, tint = c.onAccent, modifier = Modifier.size(Sizes.iconSmall))
        }
        if (update) Box(Modifier.offset(x = SettingsBento.appIcon - Space.s).align(Alignment.TopStart).size(Space.m).background(c.danger, CircleShape))
    }
}
