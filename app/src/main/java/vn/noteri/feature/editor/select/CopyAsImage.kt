package vn.noteri.feature.editor.select

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import vn.noteri.core.design.PaperColors
import vn.noteri.core.model.InkStroke
import vn.noteri.core.model.Paper
import vn.noteri.feature.editor.canvas.PageRenderer
import vn.noteri.feature.editor.objects.ObjectContext
import vn.noteri.feature.editor.objects.ObjectRegistry
import vn.noteri.feature.editor.objects.PageObject
import java.io.File

/** "Sao chép thành ảnh": renders the selection on the paper colour and puts the PNG on the clipboard. */
object CopyAsImage {
    private const val PAD = 10f
    private const val MAX_SIDE = 4096
    private const val PX_PER_PT = 3f

    fun render(paper: Paper, strokes: List<InkStroke>, objects: List<PageObject>, ctx: ObjectContext): Bitmap? {
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        val q = FloatArray(4)
        for (s in strokes) { val bb = s.bounds; l = minOf(l, bb[0]); t = minOf(t, bb[1]); r = maxOf(r, bb[2]); b = maxOf(b, bb[3]) }
        for (o in objects) { o.bounds(q); l = minOf(l, q[0]); t = minOf(t, q[1]); r = maxOf(r, q[2]); b = maxOf(b, q[3]) }
        if (l > r) return null
        l -= PAD; t -= PAD; r += PAD; b += PAD
        val s = minOf(PX_PER_PT, MAX_SIDE / (r - l), MAX_SIDE / (b - t))
        val bmp = Bitmap.createBitmap(((r - l) * s).toInt().coerceAtLeast(1), ((b - t) * s).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(PaperColors.all[paper.colorIndex.coerceIn(0, PaperColors.all.lastIndex)].toArgb())
        val m = Matrix().apply { setTranslate(-l, -t); postScale(s, s) }
        c.concat(m)
        val renderer = PageRenderer()
        renderer.drawInk(c, r, b, strokes, m)
        ObjectRegistry.drawAll(c, objects, ctx)
        return bmp
    }

    fun copy(context: Context, bmp: Bitmap): Boolean = runCatching {
        val dir = File(context.cacheDir, "editor").apply { mkdirs() }
        dir.listFiles()?.filter { it.name.startsWith("clip-") }?.forEach { it.delete() }
        val f = File(dir, "clip-${System.currentTimeMillis()}.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newUri(context.contentResolver, "image", uri))
        true
    }.getOrDefault(false)
}
