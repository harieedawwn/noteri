package vn.noteri.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

/** Where the nearest [Desk] lies, so that bars covering the content can show the same piece of desk ([deskFill]). */
class DeskFrame internal constructor() {
    internal var coords: LayoutCoordinates? = null
}

private val LocalDeskFrame = compositionLocalOf<DeskFrame?> { null }

/** How far (px) the content of the enclosing pager page is away from the desk that stays still behind it. */
val LocalDeskShift = compositionLocalOf<() -> Float> { { 0f } }

/**
 * The ground every shell screen stands on: `colors.bg` with the ink wash of the look. Never used behind the writing surface.
 * A desk inside another desk paints nothing, so pages slide or crossfade over one still picture.
 * [inner] applies inside the painted area (safe insets).
 */
@Composable
fun Desk(modifier: Modifier = Modifier, inner: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val nested = LocalDeskFrame.current != null
    val frame = remember { DeskFrame() }
    val paint = if (nested) null else rememberDeskPaint()
    CompositionLocalProvider(LocalDeskFrame provides frame) {
        Box(modifier.onPlaced { frame.coords = it }.then(if (paint == null) Modifier else Modifier.drawBehind { paint.draw(this, size, Offset.Zero) }).then(inner), content = content)
    }
}

/** Fill of a bar that hides scrolling content: exactly the part of the desk behind it. Outside a [Desk] it is the plain colour. */
@Composable
fun Modifier.deskFill(): Modifier {
    val frame = LocalDeskFrame.current
    val c = NoteriTheme.colors
    if (frame == null || LocalDeskInk.current == null) return background(c.bg)
    val paint = rememberDeskPaint()
    val shift = LocalDeskShift.current
    val self = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onPlaced { self[0] = it }.drawBehind {
        val desk = frame.coords; val me = self[0]
        if (desk == null || me == null || !desk.isAttached || !me.isAttached) drawRect(paint.bg)
        else clipRect {
            val at = desk.localPositionOf(me, Offset.Zero)
            paint.draw(this, Size(desk.size.width.toFloat(), desk.size.height.toFloat()), Offset(-at.x - shift(), -at.y))
        }
    }
}

/** Fill of fields and chips that stand on the desk: paper laid over the wash, or the usual grey on a plain desk. */
@Composable
fun deskField(): Color {
    val c = NoteriTheme.colors
    return if (LocalDeskInk.current == null) c.surface2 else (if (c.isDark) c.surface2 else c.surface).copy(alpha = FIELD_ALPHA)
}

private const val FIELD_ALPHA = 0.72f
/** Wait for the palette sliders to rest before mixing a picture for the colour. */
private const val SETTLE_MS = 250L
/** The wash is at most this many times wider than the screen is high, so a landscape screen keeps paper on the left. */
private const val MAX_WIDTH_PER_HEIGHT = 1.25f

@Composable
private fun rememberDeskPaint(): DeskPaint {
    val bg = NoteriTheme.colors.bg
    val ink = LocalDeskInk.current ?: return remember(bg) { DeskPaint(bg, null, null, null, null) }
    val res = LocalContext.current.resources
    val masks = remember { DeskArt.load(res) }
    var mixed by remember(bg, ink) { mutableStateOf(DeskArt.of(bg, ink)) }
    LaunchedEffect(bg, ink) { if (mixed == null) { delay(SETTLE_MS); mixed = withContext(Dispatchers.Default) { DeskArt.mix(bg, ink) } } }
    return remember(bg, ink, mixed) { DeskPaint(bg, ink, mixed, masks.edge, masks.core) }
}

/** Everything a frame needs, prepared outside the draw loop. */
private class DeskPaint(val bg: Color, ink: DeskInk?, private val mixed: ImageBitmap?, private val edge: ImageBitmap?, private val core: ImageBitmap?) {
    private val edgeTint = ink?.let { ColorFilter.tint(it.edge.copy(alpha = 1f), BlendMode.SrcIn) }
    private val coreTint = ink?.let { ColorFilter.tint(it.core.copy(alpha = 1f), BlendMode.SrcIn) }
    private val edgeAlpha = ink?.edge?.alpha ?: 0f
    private val coreAlpha = ink?.core?.alpha ?: 0f

    /** The wash hangs from the top right corner of [desk]; [at] = where that desk starts in this scope. */
    fun draw(s: DrawScope, desk: Size, at: Offset) = with(s) {
        drawRect(bg)
        if (edge == null || core == null) return@with
        val w = min(desk.width, desk.height * MAX_WIDTH_PER_HEIGHT)
        val size = IntSize(w.roundToInt(), (w * edge.height / edge.width).roundToInt())
        val to = IntOffset((at.x + desk.width - w).roundToInt(), at.y.roundToInt())
        if (mixed != null) drawImage(mixed, dstOffset = to, dstSize = size)
        else {
            drawImage(edge, dstOffset = to, dstSize = size, alpha = edgeAlpha, colorFilter = edgeTint)
            drawImage(core, dstOffset = to, dstSize = size, alpha = coreAlpha, colorFilter = coreTint)
        }
    }
}

/** A small desk in [look] for the previews of the settings. */
@Composable
fun Modifier.miniDesk(look: ThemeLook): Modifier {
    val ink = look.ink ?: return background(look.colors.bg)
    val res = LocalContext.current.resources
    val paint = remember(look.colors.bg, ink) { DeskArt.load(res).let { DeskPaint(look.colors.bg, ink, null, it.miniEdge, it.miniCore) } }
    return drawBehind { paint.draw(this, size, Offset.Zero) }
}
