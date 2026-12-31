package vn.noteri.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import java.time.LocalDate
import vn.noteri.R
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import vn.noteri.feature.capture.QuickCapture
import vn.noteri.feature.notes.NoteBrief
import vn.noteri.feature.notes.NoteLine

/** "Note nhanh": one tap to write, record or add a to-do, and the words of the latest quick notes next to it. */
class QuickNoteWidget : NoteriWidget<List<NoteBrief>>() {
    override suspend fun load(context: Context, wid: Int, style: WidgetStyle, box: DpSize): List<NoteBrief> =
        if (box.w < LIST_MIN_W && box.h < LIST_MIN_H) emptyList() else runCatching { context.container.notes.latest(MAX_NOTES) }.getOrDefault(emptyList())

    @Composable
    override fun Draw(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, d: List<NoteBrief>) {
        val size = LocalSize.current; val s = style.textScale
        WidgetFrame(style, pal) {
            when {
                size.w < SMALL && size.h < SMALL -> Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity(QuickCapture.intent(context))), Alignment.Center) {
                    WidgetGlyph(NoteriIcons.Edit, pal.accentP(), WidgetDims.d26, context.getString(R.string.widget_quick))
                }
                size.h < SMALL -> Row(GlanceModifier.fillMaxSize().padding(WidgetDims.d6), verticalAlignment = Alignment.CenterVertically) {
                    Write(context, pal, s, GlanceModifier.defaultWeight().fillMaxHeight(), true)
                    if (size.w >= LIST_MIN_W) { Small(context, pal, NoteriIcons.Mic, R.string.widget_quick_record, record(context)); Small(context, pal, NoteriIcons.CheckBox, R.string.widget_quick_todo, todo(context)) }
                }
                size.w >= LIST_MIN_W -> Row(GlanceModifier.fillMaxSize().padding(Space.s)) {
                    Column(GlanceModifier.width(SIDE).fillMaxHeight()) { Tools(context, pal, s) }
                    Spacer(GlanceModifier.width(Space.s))
                    Notes(context, pal, s, d, size.h - 16f, GlanceModifier.defaultWeight().fillMaxHeight())
                }
                size.h >= LIST_MIN_H && d.isNotEmpty() -> Column(GlanceModifier.fillMaxSize().padding(Space.s)) {
                    Row(GlanceModifier.fillMaxWidth().height(WidgetDims.d40)) {
                        Write(context, pal, s, GlanceModifier.defaultWeight().fillMaxHeight(), false)
                        Small(context, pal, NoteriIcons.Mic, R.string.widget_quick_record, record(context))
                        Small(context, pal, NoteriIcons.CheckBox, R.string.widget_quick_todo, todo(context))
                    }
                    Notes(context, pal, s, d, size.h - 16f - 44f, GlanceModifier.fillMaxWidth().defaultWeight().padding(top = Space.xs))
                }
                else -> Column(GlanceModifier.fillMaxSize().padding(Space.s)) { Tools(context, pal, s) }
            }
        }
    }

    private fun record(c: Context) = WidgetIntents.link(c, "noteri://record")
    private fun todo(c: Context) = WidgetIntents.day(c, LocalDate.now())

    /** The big button over the two small ones. */
    @Composable
    private fun androidx.glance.layout.ColumnScope.Tools(context: Context, pal: WidgetPalette, s: Float) {
        Write(context, pal, s, GlanceModifier.fillMaxWidth().defaultWeight(), false)
        Row(GlanceModifier.fillMaxWidth().height(WidgetDims.d40).padding(top = Space.xs)) {
            Box(GlanceModifier.defaultWeight().fillMaxHeight().cornerRadius(WidgetDims.d14).background(pal.lineP()).clickable(actionStartActivity(record(context))), Alignment.Center) { WidgetGlyph(NoteriIcons.Mic, pal.textP(), WidgetDims.d18, context.getString(R.string.widget_quick_record)) }
            Spacer(GlanceModifier.width(Space.xs))
            Box(GlanceModifier.defaultWeight().fillMaxHeight().cornerRadius(WidgetDims.d14).background(pal.lineP()).clickable(actionStartActivity(todo(context))), Alignment.Center) { WidgetGlyph(NoteriIcons.CheckBox, pal.textP(), WidgetDims.d18, context.getString(R.string.widget_quick_todo)) }
        }
    }

    @Composable
    private fun Write(context: Context, pal: WidgetPalette, s: Float, m: GlanceModifier, row: Boolean) {
        Box(m.cornerRadius(WidgetDims.d14).background(pal.accentP()).clickable(actionStartActivity(QuickCapture.intent(context))), Alignment.Center) {
            if (row) Row(verticalAlignment = Alignment.CenterVertically) {
                WidgetGlyph(NoteriIcons.Edit, pal.onAccentP(), WidgetDims.d18); Spacer(GlanceModifier.width(WidgetDims.d6))
                Text(context.getString(R.string.widget_quick), style = bold(pal.onAccentP(), WidgetType.BODY, s), maxLines = 1)
            } else WidgetGlyph(NoteriIcons.Edit, pal.onAccentP(), WidgetDims.d22, context.getString(R.string.widget_quick))
        }
    }

    @Composable
    private fun Small(context: Context, pal: WidgetPalette, icon: ImageVector, label: Int, intent: Intent) {
        Box(GlanceModifier.width(WidgetDims.d44).fillMaxHeight().padding(start = Space.xs)) {
            Box(GlanceModifier.fillMaxSize().cornerRadius(WidgetDims.d14).background(pal.lineP()).clickable(actionStartActivity(intent)), Alignment.Center) { WidgetGlyph(icon, pal.textP(), WidgetDims.d18, context.getString(label)) }
        }
    }

    /** As many notes as fit, each on its own paper colour. */
    @Composable
    private fun Notes(context: Context, pal: WidgetPalette, s: Float, notes: List<NoteBrief>, free: Float, m: GlanceModifier) {
        if (notes.isEmpty()) {
            Box(m.cornerRadius(WidgetDims.d14).background(pal.lineP()).padding(Space.s).clickable(actionStartActivity(QuickCapture.intent(context))), Alignment.Center) {
                Text(context.getString(R.string.widget_quick_none), style = textStyle(pal.text2P(), WidgetType.SMALL, s).copy(textAlign = TextAlign.Center), maxLines = 3)
            }
            return
        }
        val line = rowDp(WidgetType.BODY, s)
        val rows = fitRows(free, line + PAD * 2 + GAP, notes.size).coerceAtLeast(1)
        // Few notes get more lines each instead of leaving the box empty.
        val spare = fitRows(free - rows * (line + PAD * 2 + GAP), line)
        Column(m) {
            notes.take(rows).forEachIndexed { i, n ->
                val lines = (1 + spare / rows + if (i < spare % rows) 1 else 0).coerceAtMost(5)
                val paper = PaperColors.all.getOrElse(n.color) { PaperColors.yellow }
                val ink = fixed(if (PaperColors.isDark(n.color)) Color.White else InkColors.all[0])
                Box(GlanceModifier.fillMaxWidth().padding(top = if (i == 0) Sizes.none else GAP.dp)) {
                    Box(GlanceModifier.fillMaxWidth().cornerRadius(WidgetDims.d9).background(fixed(paper)).padding(horizontal = Space.s, vertical = PAD.dp).clickable(actionStartActivity(QuickCapture.open(context, n.id)))) {
                        Text(NoteWords.short(n.lines, lines), style = textStyle(ink, WidgetType.BODY, s), maxLines = lines)
                    }
                }
            }
        }
    }

    private companion object {
        const val SMALL = 90f
        const val LIST_MIN_W = 200f
        const val LIST_MIN_H = 190f
        const val MAX_NOTES = 8
        const val PAD = 4f
        const val GAP = 4f
        val SIDE = WidgetDims.d72
    }
}

/** A note's words for a small box. */
internal object NoteWords {
    fun mark(l: NoteLine) = when (l.done) { null -> l.text; true -> "☑ ${l.text}"; false -> "☐ ${l.text}" }
    /** One line per line when there is room, else joined so nothing is hidden behind an empty half row. */
    fun short(lines: List<NoteLine>, room: Int): String {
        val full = lines.filter { it.text.isNotBlank() }
        return if (full.size <= room) full.joinToString("\n", transform = ::mark) else full.joinToString(" · ", transform = ::mark)
    }
}
