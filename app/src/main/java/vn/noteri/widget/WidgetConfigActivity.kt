package vn.noteri.widget

import android.app.Activity
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.noteri.core.data.today.CardType
import vn.noteri.core.data.today.cardType
import vn.noteri.core.model.DocKind
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Opens when a widget is added and from the launcher's "Chỉnh widget". Result stays CANCELED until "Xong", so backing out
 * of the first configuration removes the widget; the style is saved per appWidgetId.
 */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        val kind = WidgetRegistry.kindOf(this, id)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID || kind == null) return finish()
        val c = container
        setContent {
            WidgetTheme(this) {
                val dark = isSystemInDarkTheme()
                var style by remember { mutableStateOf<WidgetStyle?>(null) }
                var reload by remember { androidx.compose.runtime.mutableIntStateOf(0) }
                val items by produceState(emptyList<PickItem>(), kind, reload) { value = pickItems(kind) }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    val first = !c.widgetStyles.has(id)
                    var s = if (first) defaultStyle(kind) else c.widgetStyles.get(id)
                    if (first) c.widgetStyles.takePending(kind.name)?.let { (doc, page) -> s = s.copy(contentId = doc, page = page) }
                    style = s
                }
                val s = style
                val wallpaper by produceState<ImageBitmap?>(null) { value = withContext(Dispatchers.IO) { wallpaperBlur() } }
                val preview by produceState(MockContent(), kind, s?.contentId, s?.page, items) {
                    value = previewContent(kind, s, items)
                }
                if (s != null) {
                    val scope = rememberCoroutineScope()
                    WidgetConfigScreen(ConfigState(kind, s, items, preview, wallpaper, dark), { style = it }, onDone = {
                        scope.launch {
                            c.widgetStyles.set(id, s)
                            WidgetRegistry.updateAll(this@WidgetConfigActivity)
                            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                            finish()
                        }
                    }, onCancel = { finish() }, onCreateCountdown = { title, date ->
                        scope.launch {
                            val cards = c.today.cards.first()
                            val newId = c.today.addCard(CardType.COUNTDOWN, title, date, cards)
                            style = style?.copy(contentId = newId)
                            reload++
                        }
                    })
                }
            }
        }
    }

    private suspend fun pickItems(kind: WidgetKind): List<PickItem> {
        val c = container
        return when (kind.pick) {
            // Any doc can show on a page or note widget (PageBitmaps renders them all): newest first, the widget's own
            // kind ahead of the rest, so an empty list never blocks the pick.
            Pick.PAGE, Pick.NOTE -> {
                val notesFirst = kind.pick == Pick.NOTE
                c.library.docs.first().filter { it.kind != DocKind.AUDIO && it.kind != DocKind.TEXT }
                    .sortedWith(compareBy<vn.noteri.core.model.Doc> { (it.kind == DocKind.NOTE) != notesFirst }.thenByDescending { it.updatedAt })
                    .map { PickItem(it.id, it.title, if (it.kind == DocKind.NOTE) getString(vn.noteri.R.string.widget_kind_note) else getString(vn.noteri.R.string.widget_pages, it.pageCount), it.pageCount) }
            }
            Pick.FOLDER -> c.library.folders.first().map { PickItem(it.id, it.name) }
            Pick.COUNTDOWN -> c.today.cards.first().filter { it.cardType() == CardType.COUNTDOWN }.map { PickItem(it.id, it.text.ifBlank { getString(vn.noteri.R.string.today_countdown_default) }, it.date) }
            Pick.NONE -> emptyList()
        }
    }

    private suspend fun previewContent(kind: WidgetKind, s: WidgetStyle?, items: List<PickItem>): MockContent {
        s ?: return MockContent()
        val title = items.firstOrNull { it.id == s.contentId }?.title
        return when (kind.pick) {
            Pick.PAGE, Pick.NOTE -> {
                val doc = s.contentId ?: return MockContent()
                val dm = resources.displayMetrics
                MockContent(page = PageBitmaps.load(container, -1000, doc, s.page, (300 * dm.density).toInt(), (380 * dm.density).toInt(), WidgetBitmapSize.budget(dm.widthPixels, dm.heightPixels, 4))?.bitmap, title = title)
            }
            Pick.COUNTDOWN -> {
                val date = items.firstOrNull { it.id == s.contentId }?.subtitle?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                MockContent(title = title, days = date?.let { ChronoUnit.DAYS.between(LocalDate.now(), it).toInt() })
            }
            else -> MockContent(title = title)
        }
    }

    /** Cheap blur: the wallpaper shrunk to a few pixels and stretched back. Null when the system does not let us read it. */
    @Suppress("MissingPermission")
    private fun wallpaperBlur(): ImageBitmap? = runCatching {
        val d = WallpaperManager.getInstance(this).drawable as? BitmapDrawable ?: return null
        val small = Bitmap.createScaledBitmap(d.bitmap, 24, 24, true)
        Bitmap.createScaledBitmap(small, 96, 96, true).asImageBitmap()
    }.getOrNull()

    companion object {
        fun defaultStyle(kind: WidgetKind) = when (kind) {
            WidgetKind.STICKY -> WidgetStyle(bg = WidgetBg.PAPER, corner = 16)
            WidgetKind.PAGE -> WidgetStyle(bg = WidgetBg.PAPER)
            WidgetKind.FOLDER -> WidgetStyle(bg = WidgetBg.TRANSPARENT)
            WidgetKind.QUICK -> WidgetStyle(bg = WidgetBg.PAPER, corner = 16)
            else -> WidgetStyle()
        }
    }
}
