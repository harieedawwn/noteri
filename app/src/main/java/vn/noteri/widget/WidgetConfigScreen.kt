package vn.noteri.widget

import vn.noteri.core.design.WidgetDims
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.noteri.R
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.FolderColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.feature.settings.Segmented
import vn.noteri.feature.settings.SettingsSwitch
import vn.noteri.feature.today.TextAction

/** One selectable thing in the content picker (a notebook, note, folder or countdown). */
data class PickItem(val id: String, val title: String, val subtitle: String? = null, val pages: Int = 0)

/** Everything the config screen shows; the activity fills it from the repositories. */
data class ConfigState(val kind: WidgetKind, val style: WidgetStyle, val items: List<PickItem>, val wallpaper: ImageBitmap?, val dark: Boolean)

/** Config screen: live preview over the wallpaper, then the per-widget options (docs/spec/widgets.md). */
@Composable
fun WidgetConfigScreen(
    s: ConfigState, onStyle: (WidgetStyle) -> Unit, onDone: () -> Unit, onCancel: () -> Unit,
    onCreateCountdown: ((String, java.time.LocalDate) -> Unit)? = null,
) {
    val c = NoteriTheme.colors
    val st = s.style
    val maxPage = (s.items.firstOrNull { it.id == st.contentId }?.pages ?: 1).minus(1).coerceAtLeast(0)
    var query by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Space.s), verticalAlignment = Alignment.CenterVertically) {
            TextAction(stringResource(R.string.cancel), onCancel)
            Text(stringResource(s.kind.titleRes), Modifier.weight(1f), style = NoteriTheme.type.headline, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            TextAction(stringResource(R.string.widget_done), onDone)
        }
        Preview(s)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(Space.screen), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            if (s.kind.pick != Pick.NONE) {
                item { Label(stringResource(pickTitle(s.kind.pick))) }
                pickSection(s, query, { query = it }, { onStyle(st.copy(contentId = it, page = 0)) }, onCreateCountdown) { i, on, click -> PickRow(i, on, click) }
            }
            if (s.kind == WidgetKind.PAGE) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(stringResource(R.string.widget_page_number, st.page + 1), Modifier.weight(1f))
                    TextAction("−", { onStyle(st.copy(page = (st.page - 1).coerceAtLeast(0))) })
                    TextAction("+", { onStyle(st.copy(page = (st.page + 1).coerceAtMost(maxPage))) })
                }
            }
            item { SliderRow(R.string.widget_bg_opacity, st.bgOpacity.toFloat(), 0f..100f, "${st.bgOpacity}%") { onStyle(st.copy(bgOpacity = it.toInt())) } }
            item {
                Label(stringResource(R.string.widget_background))
                Segmented(listOf(WidgetBg.PAPER to stringResource(R.string.widget_bg_paper), WidgetBg.TRANSPARENT to stringResource(R.string.widget_bg_clear),
                    WidgetBg.DARK to stringResource(R.string.widget_bg_dark), WidgetBg.SYSTEM to stringResource(R.string.widget_bg_system)), st.bg, { onStyle(st.copy(bg = it)) })
            }
            item {
                Label(stringResource(R.string.widget_border))
                Segmented(listOf(WidgetBorder.NONE to stringResource(R.string.widget_border_none), WidgetBorder.THIN to stringResource(R.string.widget_border_thin),
                    WidgetBorder.THICK to stringResource(R.string.widget_border_thick)), st.border, { onStyle(st.copy(border = it)) })
            }
            if (st.border != WidgetBorder.NONE) item {
                ColorDots(borderColors(), st.borderColor, { onStyle(st.copy(borderColor = it)) })
            }
            item { SliderRow(R.string.widget_corner, st.corner.toFloat(), 0f..36f, "${st.corner}dp") { onStyle(st.copy(corner = it.toInt())) } }
            if (s.kind.calendar || s.kind == WidgetKind.QUICK || s.kind == WidgetKind.FOLDER) {
                item { SliderRow(R.string.widget_text_size, st.textScale, 0.85f..1.4f, "${(st.textScale * 100).toInt()}%") { onStyle(st.copy(textScale = it)) } }
                if (s.kind != WidgetKind.FOLDER) item {
                    Label(stringResource(R.string.widget_accent))
                    ColorDots(listOf<Pair<Int?, Color?>>(null to c.accent) + DayColors.all.map { (it.toArgbInt() as Int?) to (it as Color?) }, st.accent, { onStyle(st.copy(accent = it)) })
                }
            }
            // Only the kinds that draw a week grid ask where the week starts; to-do, countdown and timetable do not.
            if (s.kind == WidgetKind.MONTH || s.kind == WidgetKind.WEEK || s.kind == WidgetKind.MINI) {
                item { SwitchRow(R.string.widget_week_start, st.mondayFirst) { onStyle(st.copy(mondayFirst = it)) } }
                if (s.kind == WidgetKind.MONTH) item { SwitchRow(R.string.widget_week_numbers, st.weekNumbers) { onStyle(st.copy(weekNumbers = it)) } }
                item { SwitchRow(R.string.widget_attention, st.attention) { onStyle(st.copy(attention = it)) } }
            }
            if (s.kind.zoomable) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(stringResource(R.string.widget_tap_zoom), Modifier.weight(1f))
                    SettingsSwitch(st.tapToZoom) { onStyle(st.copy(tapToZoom = it)) }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: Int, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Label(stringResource(label), Modifier.weight(1f))
        SettingsSwitch(on, onChange)
    }
}

private fun Color.toArgbInt(): Int = this.toArgb()

private fun borderColors(): List<Pair<Int, Color?>> =
    listOf(WidgetStyle.BORDER_WHITE to Color.White.copy(alpha = 0.6f), WidgetStyle.BORDER_BLACK to Color(WidgetStyle.BORDER_BLACK)) +
        FolderColors.all.map { it.front.toArgbInt() to it.front }

private fun pickTitle(p: Pick) = when (p) {
    Pick.PAGE -> R.string.widget_pick_notebook
    Pick.NOTE -> R.string.widget_pick_note_title
    Pick.FOLDER -> R.string.widget_pick_folder_title
    Pick.COUNTDOWN -> R.string.widget_pick_countdown_title
    Pick.NONE -> R.string.widget_pick_notebook
}

@Composable
private fun Preview(s: ConfigState) {
    val c = NoteriTheme.colors
    val (w, h) = previewSize(s.kind)
    Box(Modifier.fillMaxWidth().heightIn(min = h + WidgetDims.d40).background(c.surface2), Alignment.Center) {
        if (s.wallpaper != null) Image(s.wallpaper, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        else Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(c.surface2, c.line.copy(alpha = 0.2f).compositeOver(c.surface2)))))
        LiveWidget(s.kind, s.style, androidx.compose.ui.unit.DpSize(w, h), Modifier.padding(vertical = Space.screen))
    }
}

/** About what the launcher gives by default on a phone. */
private fun previewSize(k: WidgetKind): Pair<Dp, Dp> = when (k) {
    WidgetKind.PAGE -> WidgetDims.d150 to WidgetDims.d190
    WidgetKind.STICKY -> WidgetDims.d160 to WidgetDims.d150
    WidgetKind.MONTH -> WidgetDims.d300 to WidgetDims.d270
    WidgetKind.WEEK -> WidgetDims.d320 to WidgetDims.d150
    WidgetKind.AGENDA -> WidgetDims.d320 to WidgetDims.d150
    WidgetKind.COUNTDOWN -> WidgetDims.d150 to WidgetDims.d150
    WidgetKind.FOLDER -> WidgetDims.d150 to WidgetDims.d150
    WidgetKind.MINI -> WidgetDims.d320 to WidgetDims.d150
    WidgetKind.TIMETABLE -> WidgetDims.d320 to WidgetDims.d150
    WidgetKind.QUICK -> WidgetDims.d320 to WidgetDims.d150
}

@Composable
private fun Label(t: String, modifier: Modifier = Modifier) = Text(t, modifier, style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2)

@Composable
private fun PickRow(i: PickItem, on: Boolean, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(Shapes.field).background(if (on) c.accent.copy(alpha = 0.14f) else c.surface).clickable(onClick = onClick).heightIn(min = Sizes.touch).padding(horizontal = Space.l, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(i.title, style = NoteriTheme.type.body, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            i.subtitle?.let { Text(it, style = NoteriTheme.type.caption, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (on) Box(Modifier.size(WidgetDims.d10).background(c.accent, Shapes.capsule))
    }
}

@Composable
private fun SliderRow(label: Int, value: Float, range: ClosedFloatingPointRange<Float>, shown: String, onChange: (Float) -> Unit) {
    val c = NoteriTheme.colors
    Column {
        Row { Label(stringResource(label), Modifier.weight(1f)); Text(shown, style = NoteriTheme.type.label, color = c.ink) }
        Slider(value, onChange, valueRange = range, colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.surface2))
    }
}
