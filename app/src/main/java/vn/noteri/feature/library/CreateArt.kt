package vn.noteri.feature.library

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import vn.noteri.R
import vn.noteri.core.design.CreateDims
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import kotlin.math.PI
import kotlin.math.sin

/** What a create tile shows. Art is flat shapes in fractions of the canvas size (no raw dp). */
enum class CreateKind { PAGE, AUDIO, NOTE, PDF, IMAGE, FOLDER }

fun CreateKind.tint(): Color = when (this) {
    CreateKind.PAGE -> CreateDims.page
    CreateKind.AUDIO -> CreateDims.audio
    CreateKind.NOTE -> CreateDims.note
    CreateKind.PDF -> CreateDims.pdf
    CreateKind.IMAGE -> CreateDims.image
    CreateKind.FOLDER -> CreateDims.folder
}

/**
 * Small illustration per kind. [live] animates the audio waveform and the page's ink wave gently (off when
 * reduced motion is on); the phase is read only in the draw phase, so nothing recomposes per frame.
 */
@Composable
fun CreateArt(kind: CreateKind, modifier: Modifier, live: Boolean = true) {
    val reduced = NoteriTheme.reducedMotion
    val phase: State<Float> = if (live && !reduced && (kind == CreateKind.AUDIO || kind == CreateKind.PAGE)) {
        rememberInfiniteTransition(label = "art").animateFloat(0f, 1f, WAVE_SPEC, label = "phase")
    } else remember { mutableFloatStateOf(0f) }
    val path = remember { Path() }
    val slate = if (NoteriTheme.colors.isDark) CreateDims.slateDark else CreateDims.slate
    val measurer = rememberTextMeasurer()
    val tag = stringResource(R.string.tag_pdf)
    val tagStyle = NoteriTheme.type.caption.copy(color = Color.White, fontWeight = FontWeight.Bold)
    Canvas(modifier) {
        when (kind) {
            CreateKind.PAGE -> page(phase.value, path, slate)
            CreateKind.AUDIO -> audio(phase.value, slate)
            CreateKind.NOTE -> note()
            CreateKind.PDF -> pdf(slate, measurer, tag, tagStyle)
            CreateKind.IMAGE -> image(path, slate)
            CreateKind.FOLDER -> folder(slate)
        }
    }
}

private val WAVE_SPEC: InfiniteRepeatableSpec<Float> =
    infiniteRepeatable(tween(Motion.LONG_MS * 6, easing = LinearEasing), RepeatMode.Restart)

private fun DrawScope.r(f: Float) = CornerRadius(size.minDimension * f)

private fun DrawScope.page(phase: Float, path: Path, slate: Color) {
    val w = size.width; val h = size.height
    val left = w * 0.16f; val top = h * 0.06f; val pw = w * 0.68f; val ph = h * 0.88f
    drawRoundRect(slate, Offset(left, top), Size(pw, ph), r(0.12f))
    val sw = w * 0.045f
    for (i in 0 until 3) {
        val y = top + ph * (0.58f + i * 0.13f)
        drawLine(CreateDims.paperLine, Offset(left + pw * 0.16f, y), Offset(left + pw * (if (i == 2) 0.6f else 0.84f), y), sw, StrokeCap.Round)
    }
    path.reset()
    val y0 = top + ph * 0.3f; val amp = ph * 0.07f
    val x0 = left + pw * 0.14f; val x1 = left + pw * 0.86f
    val steps = 24
    for (s in 0..steps) {
        val t = s / steps.toFloat()
        val x = x0 + (x1 - x0) * t
        val y = y0 + amp * sin((t * 2f + phase) * 2f * PI.toFloat())
        if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, CreateDims.page, style = Stroke(w * 0.06f, cap = StrokeCap.Round))
}

private fun DrawScope.audio(phase: Float, slate: Color) {
    val w = size.width; val h = size.height
    drawRoundRect(slate, Offset(w * 0.04f, h * 0.14f), Size(w * 0.92f, h * 0.72f), r(0.2f))
    val bars = 7
    val gap = w * 0.105f
    val x0 = w * 0.5f - gap * (bars - 1) / 2f
    for (i in 0 until bars) {
        val base = BAR_HEIGHTS[i]
        val wobble = 0.18f * sin((phase + i / bars.toFloat()) * 2f * PI.toFloat())
        val bh = h * 0.5f * (base + wobble * base).coerceIn(0.15f, 1f)
        val x = x0 + i * gap
        drawLine(CreateDims.audio, Offset(x, h * 0.5f - bh / 2f), Offset(x, h * 0.5f + bh / 2f), w * 0.055f, StrokeCap.Round)
    }
}

private val BAR_HEIGHTS = floatArrayOf(0.35f, 0.6f, 0.9f, 0.55f, 0.8f, 0.45f, 0.3f)

private fun DrawScope.note() {
    val w = size.width; val h = size.height
    val o = Offset(w * 0.1f, h * 0.1f); val s = Size(w * 0.8f, h * 0.8f)
    drawRoundRect(Color.Black.copy(alpha = 0.10f), o + Offset(0f, h * 0.04f), s, r(0.08f))
    drawRoundRect(CreateDims.noteSheet, o, s, r(0.08f))
    drawRect(CreateDims.note, o, Size(s.width, s.height * 0.16f))
    val sw = w * 0.05f
    for (i in 0 until 3) {
        val y = o.y + s.height * (0.42f + i * 0.17f)
        drawLine(CreateDims.note, Offset(o.x + s.width * 0.16f, y), Offset(o.x + s.width * (if (i == 2) 0.55f else 0.84f), y), sw, StrokeCap.Round)
    }
}

private fun DrawScope.pdf(slate: Color, measurer: TextMeasurer, tag: String, style: TextStyle) {
    val w = size.width; val h = size.height
    drawRoundRect(slate.copy(alpha = 0.55f), Offset(w * 0.3f, h * 0.04f), Size(w * 0.56f, h * 0.76f), r(0.08f))
    drawRoundRect(slate, Offset(w * 0.18f, h * 0.12f), Size(w * 0.58f, h * 0.8f), r(0.08f))
    val sw = w * 0.045f
    for (i in 0 until 2) {
        val y = h * (0.3f + i * 0.12f)
        drawLine(CreateDims.paperLine, Offset(w * 0.28f, y), Offset(w * 0.64f, y), sw, StrokeCap.Round)
    }
    val text = measurer.measure(tag, style)
    val bw = text.size.width + w * 0.16f; val bh = text.size.height + h * 0.06f
    val bx = w * 0.06f; val by = h * 0.56f
    drawRoundRect(CreateDims.pdf, Offset(bx, by), Size(bw, bh), r(0.06f))
    drawText(text, topLeft = Offset(bx + (bw - text.size.width) / 2f, by + (bh - text.size.height) / 2f))
}

private fun DrawScope.image(path: Path, slate: Color) {
    val w = size.width; val h = size.height
    val o = Offset(w * 0.08f, h * 0.16f); val s = Size(w * 0.84f, h * 0.68f)
    drawRoundRect(slate, o, s, r(0.12f))
    drawCircle(CreateDims.note, w * 0.08f, Offset(o.x + s.width * 0.28f, o.y + s.height * 0.32f))
    path.reset()
    path.moveTo(o.x + s.width * 0.1f, o.y + s.height * 0.82f)
    path.lineTo(o.x + s.width * 0.4f, o.y + s.height * 0.5f)
    path.lineTo(o.x + s.width * 0.58f, o.y + s.height * 0.68f)
    path.lineTo(o.x + s.width * 0.72f, o.y + s.height * 0.54f)
    path.lineTo(o.x + s.width * 0.9f, o.y + s.height * 0.8f)
    drawPath(path, CreateDims.image, style = Stroke(w * 0.06f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
}

private fun DrawScope.folder(slate: Color) {
    val w = size.width; val h = size.height
    val back = vn.noteri.core.design.FolderColors.all[1].back
    drawRoundRect(back, Offset(w * 0.06f, h * 0.16f), Size(w * 0.4f, h * 0.2f), r(0.06f))
    drawRoundRect(back, Offset(w * 0.06f, h * 0.24f), Size(w * 0.88f, h * 0.6f), r(0.08f))
    drawRoundRect(slate.copy(alpha = 0.85f), Offset(w * 0.2f, h * 0.3f), Size(w * 0.36f, h * 0.36f), r(0.04f))
    drawRoundRect(CreateDims.folder, Offset(w * 0.06f, h * 0.44f), Size(w * 0.88f, h * 0.44f), r(0.08f))
    drawLine(Color.White.copy(alpha = 0.2f), Offset(w * 0.12f, h * 0.48f), Offset(w * 0.88f, h * 0.48f), w * 0.03f, StrokeCap.Round)
}
