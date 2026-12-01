package vn.noteri.widget

import vn.noteri.core.design.WidgetDims
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.noteri.R
import vn.noteri.core.design.LocalReducedMotion
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Space

/**
 * Translucent popup that shows one widget page large (pinch-zoom, pan). It lives in its own task and never starts
 * the main app unless "Mở trong Noteri" is pressed. Opens from the widget's bounds; closes on tap outside, back
 * or a downward swipe.
 */
class PagePeekActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overridePendingTransition(0, 0)
        val docId = intent.getStringExtra(WidgetIntents.EXTRA_DOC) ?: return finish()
        val page = intent.getIntExtra(WidgetIntents.EXTRA_PAGE, 0)
        val wid = intent.getIntExtra(WidgetIntents.EXTRA_WIDGET, 0)
        val from = intent.sourceBounds
        val dm = resources.displayMetrics
        setContent {
            WidgetTheme(this) {
                PeekContent(docId, page, wid, from?.let { Triple(it.exactCenterX(), it.exactCenterY(), it.width() / dm.widthPixels.toFloat()) },
                    onOpen = { startActivity(WidgetIntents.doc(this, docId, page)); finish() }, onClose = { finish() })
            }
        }
    }

    override fun finish() { super.finish(); overridePendingTransition(0, 0) }
}

@Composable
private fun PeekContent(docId: String, page: Int, wid: Int, from: Triple<Float, Float, Float>?, onOpen: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val dm = context.resources.displayMetrics
    val bmp by produceState<Bitmap?>(null, docId, page) {
        val max = (dm.widthPixels.toLong() * dm.heightPixels * 3 / 2)
        value = PageBitmaps.load(context.container, -(wid + 1), docId, page, dm.widthPixels, dm.heightPixels, max)?.bitmap
    }
    val reduced = LocalReducedMotion.current
    val open = remember { Animatable(if (reduced || from == null) 1f else 0f) }
    LaunchedEffect(Unit) { if (open.value < 1f) open.animateTo(1f, Motion.emphasized(320)) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var dragDown by remember { mutableFloatStateOf(0f) }
    val dismissPx = with(LocalDensity.current) { WidgetDims.d96.toPx() }
    val c = NoteriTheme.colors
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f * open.value)).clickable(remember { MutableInteractionSource() }, null) { onClose() }) {
        val b = bmp
        if (b != null) {
            val t = open.value
            val startScale = from?.third?.coerceIn(0.1f, 1f) ?: 1f
            val s = startScale + (1f - startScale) * t
            Box(
                Modifier.align(Alignment.Center).padding(horizontal = Space.l, vertical = WidgetDims.d72).aspectRatio(b.width.toFloat() / b.height)
                    .graphicsLayer {
                        scaleX = s * zoom; scaleY = s * zoom
                        translationX = pan.x + (if (from != null) (from.first - dm.widthPixels / 2f) * (1f - t) else 0f)
                        translationY = pan.y + dragDown + (if (from != null) (from.second - dm.heightPixels / 2f) * (1f - t) else 0f)
                        alpha = (0.3f + 0.7f * t) * (1f - (dragDown / (dismissPx * 3)).coerceIn(0f, 0.6f))
                    }
                    .clip(Shapes.pageThumb)
                    .clickable(remember { MutableInteractionSource() }, null) { /* swallow taps on the page */ }
                    .pointerInput(Unit) {
                        detectTransformGestures(onGesture = { _, p, z, _ ->
                            zoom = (zoom * z).coerceIn(1f, 5f)
                            if (zoom > 1.02f) pan += p else { pan = androidx.compose.ui.geometry.Offset.Zero; dragDown = (dragDown + p.y).coerceAtLeast(0f) }
                        })
                    }
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val e = awaitPointerEvent()
                                if (e.changes.none { it.pressed }) {
                                    if (dragDown > dismissPx) onClose() else dragDown = 0f
                                }
                            }
                        }
                    },
            ) { Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
        }
        Text(
            stringResource(R.string.widget_open_in_app), style = NoteriTheme.type.label, color = c.onAccent,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = Space.l)
                .background(c.accent, Shapes.capsule).clickable { onOpen() }.padding(horizontal = Space.xl, vertical = Space.m),
        )
    }
}
