package vn.noteri.feature.library

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.min
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.withContext
import vn.noteri.R
import vn.noteri.core.design.CreateDims
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.isCompactHeight
import vn.noteri.feature.library.thumbs.ThumbCache

/**
 * "Tạo mới": seven tiles of equal rank, two, two and three (four and three on a phone held sideways). The recording tile takes
 * [audioPress] (hold to record) instead of a click.
 */
@Composable
fun CreateTiles(
    onPage: () -> Unit, onNote: () -> Unit, onPdf: () -> Unit, onImage: () -> Unit, onAudio: () -> Unit, onFolder: () -> Unit, onText: () -> Unit = {},
    audioPress: Modifier? = null, audioRecording: Boolean = false,
) {
    val context = LocalContext.current.applicationContext
    // Normally loaded at app start; this only covers a sheet opened before that finished.
    LaunchedEffect(Unit) { withContext(ThumbCache.decoders) { CreateIcons.load(context) } }
    val click = mapOf(
        CreateKind.PAGE to onPage, CreateKind.NOTE to onNote, CreateKind.AUDIO to onAudio, CreateKind.PDF to onPdf,
        CreateKind.IMAGE to onImage, CreateKind.TEXT to onText, CreateKind.FOLDER to onFolder,
    )
    fun press(k: CreateKind) = audioPress.takeIf { k == CreateKind.AUDIO }
    fun title(k: CreateKind) = if (k == CreateKind.AUDIO && audioRecording) R.string.audio_hold_recording else k.title

    val compact = isCompactHeight()
    val rows = if (compact) listOf(CreateKind.entries.take(LOW_FIRST), CreateKind.entries.drop(LOW_FIRST))
    else listOf(CreateKind.entries.subList(0, 2), CreateKind.entries.subList(2, 4), CreateKind.entries.drop(4))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val shrink = if (compact) 1f else wideShrink((maxWidth - CreateDims.gap) / 2)
        Column(verticalArrangement = Arrangement.spacedBy(CreateDims.gap)) {
            for (row in rows) Row(horizontalArrangement = Arrangement.spacedBy(CreateDims.gap)) {
                for (k in row) {
                    val m = Modifier.weight(1f)
                    if (!compact && row.size == 2) WideTile(k, title(k), click.getValue(k), shrink, m, press(k))
                    else StandingTile(k, title(k), click.getValue(k), compact, m, press(k))
                }
            }
        }
    }
}

/** One factor for all four wide icons: as large as the longest name leaves room for, so they stay alike. */
@Composable
private fun wideShrink(tile: Dp): Float {
    val measurer = rememberTextMeasurer()
    val style = nameStyle(true)
    val density = LocalDensity.current
    var k = 1f
    for (kind in CreateKind.entries.take(WIDE)) {
        val name = with(density) { measurer.measure(stringResource(kind.title), style, maxLines = 1).size.width.toDp() }
        val over = if (kind == CreateKind.AUDIO) CreateDims.micOver else CreateDims.flush
        val room = (tile + over - CreateDims.nameStart - name - CreateDims.nameClear) / (1f - CreateDims.ICON_INSET)
        k = minOf(k, room / kind.iconSize)
    }
    return k.coerceAtLeast(MIN_SHRINK)
}

@Composable
private fun nameStyle(wide: Boolean): TextStyle = NoteriTheme.type.title.copy(
    fontSize = if (wide) CreateDims.wideName else CreateDims.smallName, fontWeight = FontWeight(CreateDims.NAME_WEIGHT),
)

@Composable
private fun WideTile(kind: CreateKind, title: Int, onClick: () -> Unit, shrink: Float, modifier: Modifier, press: Modifier?) =
    Tile(kind, title, onClick, modifier.height(CreateDims.wideHeight), press) { label, held ->
        val mic = kind == CreateKind.AUDIO
        val size = kind.iconSize * shrink
        Art(
            kind, size, held,
            Modifier.align(Alignment.TopEnd).offset(x = if (mic) CreateDims.micOver else CreateDims.flush, y = if (mic) CreateDims.micDrop else -CreateDims.wideIconRise),
        )
        Name(label, kind, true, Modifier.align(Alignment.CenterStart).padding(start = CreateDims.nameStart, end = CreateDims.nameClear))
    }

@Composable
private fun StandingTile(kind: CreateKind, title: Int, onClick: () -> Unit, low: Boolean, modifier: Modifier, press: Modifier?) =
    Tile(kind, title, onClick, modifier.height(if (low) CreateDims.lowHeight else CreateDims.smallHeight), press) { label, held ->
        Art(kind, min(kind.iconSize, if (low) CreateDims.lowIcon else CreateDims.smallIcon), held, Modifier.align(Alignment.TopCenter))
        Name(label, kind, false, Modifier.align(Alignment.BottomCenter).padding(bottom = if (low) CreateDims.lowNameBottom else CreateDims.smallNameBottom))
    }

@Composable
private fun Name(label: String, kind: CreateKind, wide: Boolean, modifier: Modifier) = Text(
    label, style = nameStyle(wide), color = if (NoteriTheme.colors.isDark) androidx.compose.ui.graphics.Color.White else kind.fill.darkEdge,
    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier,
)

/** The coloured slab. Its content gets the name and whether a finger is on the tile. */
@Composable
private fun Tile(
    kind: CreateKind, title: Int, onClick: () -> Unit, modifier: Modifier, press: Modifier?,
    content: @Composable androidx.compose.foundation.layout.BoxScope.(String, Boolean) -> Unit,
) {
    val dark = NoteriTheme.colors.isDark
    val label = stringResource(title)
    var held by remember { mutableStateOf(false) }
    val watch = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            held = true
            waitForUpOrCancellation(PointerEventPass.Initial)
            held = false
        }
    }
    val action = press?.semantics(mergeDescendants = true) { role = Role.Button; onClick(label) { onClick(); true } }
        ?: Modifier.clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
    Box(
        modifier.then(watch).then(action).drawWithCache {
            val fill = kind.fill
            val centre = Offset(size.width * CreateDims.LIGHT_X, size.height * CreateDims.LIGHT_Y)
            val light = Brush.radialGradient(
                listOf(if (dark) fill.darkCentre else fill.lightCentre, if (dark) fill.darkEdge else fill.lightEdge), centre, max(size.width, size.height),
            )
            val r = CornerRadius(CreateDims.radius.toPx())
            val line = CreateDims.hairline.toPx()
            onDrawBehind {
                drawRoundRect(light, cornerRadius = r)
                // A light top edge: the outline, seen only along the upper rim.
                if (dark) clipRect(bottom = r.y) {
                    drawRoundRect(CreateDims.hairlineInk, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), r, Stroke(line))
                }
            }
        },
    ) { content(label, held) }
}

/** The render over its shadow. It sinks a little under a finger and rises into place when the sheet opens. */
@Composable
private fun Art(kind: CreateKind, size: Dp, held: Boolean, modifier: Modifier) {
    val reduced = NoteriTheme.reducedMotion
    val dark = NoteriTheme.colors.isDark
    val icon = CreateIcons.all?.get(kind)
    val entered = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) entered.animateTo(1f, tween(Motion.MEDIUM_MS, delayMillis = kind.ordinal * Motion.STAGGER_MS, easing = Motion.emphasized))
    }
    val pressed by animateFloatAsState(
        if (held && !reduced) CreateDims.PRESS_SCALE else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "icon",
    )
    val tint = remember(kind) { ColorFilter.tint(kind.fill.darkEdge) }
    Box(
        modifier.requiredSize(size).graphicsLayer {
            scaleX = pressed; scaleY = pressed
            translationY = (1f - entered.value) * CreateDims.rise.toPx()
        }.drawBehind {
            if (icon == null) return@drawBehind
            val s = this.size.width
            drawImage(
                icon.shadow, dstOffset = IntOffset((icon.left * s).roundToInt(), (icon.top * s + CreateDims.shadowDrop.toPx()).roundToInt()),
                dstSize = IntSize((icon.width * s).roundToInt(), (icon.height * s).roundToInt()),
                alpha = if (dark) CreateDims.SHADOW_DARK else CreateDims.SHADOW_LIGHT, colorFilter = tint,
            )
            drawImage(icon.art, dstSize = IntSize(s.roundToInt(), s.roundToInt()))
        },
    )
}

private const val WIDE = 4
private const val LOW_FIRST = 4
private const val MIN_SHRINK = 0.6f
