package vn.noteri.feature.editor.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.R
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.PaperPreview
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.canvas.PageLayout
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.doc.InkDocument
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.library.NoteriSheet

/** Page thumbnails to jump between pages, "Trang mới" at the end, the contents ([ops]) underneath. Thumbs render off the main thread. */
@Composable
fun PageStrip(
    doc: InkDocument, paper: Paper, current: Int, onPick: (Int) -> Unit, onNewPage: () -> Unit,
    ctx: ObjectContext = ObjectContext.None,
    /** PDF page / photo under the ink as a bitmap of the given width; null for plain paper. Called off the main thread. */
    background: (suspend (page: Int, widthPx: Int) -> Bitmap?)? = null,
    contents: List<vn.noteri.feature.editor.ContentsEntry> = emptyList(), ops: ContentsOps? = null,
    onDismiss: () -> Unit,
) {
    val c = NoteriTheme.colors
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (current - 1).coerceAtLeast(0))
    NoteriSheet(onDismiss, stringResource(R.string.editor_pages)) {
        LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(Space.m)) {
            items((0 until maxOf(doc.keptCount, current + 1).coerceAtMost(doc.pageCount)).toList(), key = { it }) { i ->
                val label = stringResource(R.string.editor_page_n, i + 1)
                Column(
                    Modifier.width(EditorTokens.stripThumb).pressScale({ onPick(i) }, role = Role.Button)
                        .semantics { contentDescription = label },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val ring = if (i == current) Modifier.border(Sizes.ring, c.accent, Shapes.pageThumb) else Modifier
                    Box(ring.clip(Shapes.pageThumb)) { PageThumbImage(doc, paper, i, ctx, background) }
                    Text("${i + 1}", style = NoteriTheme.type.caption, color = if (i == current) c.accent else c.ink2,
                        modifier = Modifier.padding(top = Space.xs))
                }
            }
            item(key = "new") {
                val label = stringResource(R.string.editor_new_page)
                Column(
                    Modifier.width(EditorTokens.stripThumb).pressScale(onNewPage, role = Role.Button),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.aspectRatio(paper.aspect).background(c.surface2, Shapes.pageThumb),
                        contentAlignment = Alignment.Center,
                    ) { Icon(NoteriIcons.Plus, null, tint = c.accent, modifier = Modifier.size(Sizes.icon)) }
                    Text(label, style = NoteriTheme.type.caption, color = c.ink2, textAlign = TextAlign.Center,
                        maxLines = 1, modifier = Modifier.padding(top = Space.xs))
                }
            }
        }
        if (ops != null) PageContents(contents, current, ops, onPick)
    }
}

@Composable
private fun PageThumbImage(doc: InkDocument, paper: Paper, page: Int, ctx: ObjectContext, background: (suspend (Int, Int) -> Bitmap?)?) {
    val version = doc.version(page)
    val strokes = doc.strokes(page).toList()
    val objects = doc.objects(page).toList()
    val geom = doc.geom?.getOrNull(page)
    val w = PageLayout.PAGE_W
    val own = vn.noteri.feature.editor.objects.PagePaper.own(objects) ?: paper
    val h = geom?.worldHeight(w) ?: (w / own.aspect)
    val bmp by produceState<ImageBitmap?>(null, page, version) {
        value = withContext(Dispatchers.Default) {
            val bg = background?.let { runCatching { it(page, THUMB_PX) }.getOrNull() }
            // With a PDF/photo underneath the page itself is transparent, like the editor's own ink layer.
            val ink = PageRenderer().renderBitmap(paper, w, h, strokes, THUMB_PX, withPaper = bg == null, objects = objects, ctx = ctx, page = page)
            if (bg == null) ink else {
                val out = Bitmap.createBitmap(ink.width, ink.height, Bitmap.Config.ARGB_8888)
                val c = Canvas(out)
                c.drawColor(android.graphics.Color.WHITE)
                c.drawBitmap(bg, null, Rect(0, 0, out.width, out.height), null)
                c.drawBitmap(ink, 0f, 0f, null)
                bg.recycle(); ink.recycle()
                out
            }.asImageBitmap()
        }
    }
    val b = bmp
    val ratio = w / h
    if (b == null) { if (geom == null) PaperPreview(own) else Box(Modifier.aspectRatio(ratio).background(NoteriTheme.colors.surface2)) }
    else Image(b, null, Modifier.aspectRatio(ratio).fillMaxSize())
}

private const val THUMB_PX = 240
