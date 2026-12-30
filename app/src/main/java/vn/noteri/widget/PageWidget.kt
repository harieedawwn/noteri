package vn.noteri.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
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
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.PaperColors
import vn.noteri.core.design.Space
import vn.noteri.core.design.WidgetDims
import vn.noteri.feature.capture.QuickCapture
import vn.noteri.feature.notes.NoteBrief

/** A page as a bitmap, or the words of a typed quick note; both null = nothing picked. */
data class PageData(val page: Bitmap? = null, val note: NoteBrief? = null)

/** "Trang ghi chú" and "Giấy note": one page drawn for the exact box, or a quick note as real text whose boxes can be ticked. */
open class PageWidget(private val sticky: Boolean = false) : NoteriWidget<PageData>() {
    override suspend fun load(context: Context, wid: Int, style: WidgetStyle, box: DpSize): PageData {
        val c = context.container; val id = style.contentId ?: return PageData()
        val doc = c.library.getDoc(id)?.takeIf { it.deletedAt == null } ?: return PageData()
        c.notes.brief(doc)?.let { return PageData(note = it) }
        val dm = context.resources.displayMetrics
        return PageData(PageBitmaps.load(c, wid, id, style.page, (box.w * dm.density).toInt(), (box.h * dm.density).toInt(), WidgetBitmapSize.budget(dm.widthPixels, dm.heightPixels, 3))?.bitmap)
    }

    @Composable
    override fun Draw(context: Context, wid: Int, style: WidgetStyle, pal: WidgetPalette, d: PageData) {
        val note = d.note
        if (note != null) { Note(context, style, note); return }
        WidgetFrame(style, pal) {
            if (d.page == null) Box(GlanceModifier.fillMaxSize().padding(Space.s).clickable(actionStartActivity(WidgetIntents.config(context, wid))), Alignment.Center) {
                Text(context.getString(if (sticky) R.string.widget_pick_note else R.string.widget_pick_page), style = textStyle(pal.text2P(), WidgetType.BODY).copy(textAlign = TextAlign.Center))
            } else {
                val tap = if (style.tapToZoom) WidgetIntents.peek(context, style.contentId.orEmpty(), style.page, wid) else WidgetIntents.doc(context, style.contentId.orEmpty(), style.page)
                Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity(tap)), Alignment.Center) { Image(ImageProvider(d.page), null, GlanceModifier.fillMaxSize(), ContentScale.Fit) }
            }
        }
    }

    @Composable
    private fun Note(context: Context, style: WidgetStyle, n: NoteBrief) {
        val size = LocalSize.current; val s = style.textScale
        val ink = if (PaperColors.isDark(n.color)) Color.White else InkColors.all[0]
        val line = rowDp(WidgetType.BODY, s) + LINE_GAP
        val shown = n.lines.withIndex().filter { it.value.text.isNotBlank() }
        val rows = shown.take(fitRows(size.h - PAD * 2, line, MAX_LINES).coerceAtLeast(1))
        // Room left over goes to long lines, so a short note is read in full.
        val wrap = (fitRows(size.h - PAD * 2, line) / rows.size.coerceAtLeast(1)).coerceIn(1, 6)
        Column(GlanceModifier.fillMaxSize().cornerRadius(style.corner.dp).background(fixed(PaperColors.all.getOrElse(n.color) { PaperColors.yellow })).padding(PAD.dp).clickable(actionStartActivity(QuickCapture.open(context, n.id)))) {
            rows.chunked(CHUNK).forEach { part ->
                Column(GlanceModifier.fillMaxWidth()) {
                    for ((i, l) in part) Row(GlanceModifier.fillMaxWidth().padding(bottom = WidgetDims.d3).let { m ->
                        if (l.done == null) m else m.clickable(actionRunCallback<ToggleNoteCallback>(actionParametersOf(WidgetKeys.noteId to n.id, WidgetKeys.line to i)))
                    }) {
                        if (l.done != null) { WidgetGlyph(if (l.done) NoteriIcons.CheckBox else NoteriIcons.BoxEmpty, fixed(ink.copy(alpha = if (l.done) DONE else 1f)), WidgetDims.d14); Spacer(GlanceModifier.width(WidgetDims.d6)) }
                        Text(l.text, GlanceModifier.defaultWeight(), textStyle(fixed(ink.copy(alpha = if (l.done == true) DONE else 1f)), WidgetType.BODY, s, if (i == shown.first().index) FontWeight.Bold else FontWeight.Normal), maxLines = wrap)
                    }
                }
            }
        }
    }

    private companion object { const val PAD = 10f; const val LINE_GAP = 3f; const val MAX_LINES = 40; const val CHUNK = 8; const val DONE = 0.5f }
}

class StickyWidget : PageWidget(sticky = true)
