package vn.noteri.feature.editor.canvas

import android.graphics.Bitmap
import android.graphics.Picture
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.ink.authoring.InProgressStrokesView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Page open/close with a live ink surface (docs/spec/v3/motion.md, root cause 1): Ink's wet layer is a front-buffered
 * SurfaceView, which does not follow Compose scale/clip and shows as a pop or a black hole mid-transition.
 *
 * While the editor's destination is moving: the wet layer is hidden (no surface to punch through), and if the page was
 * already on screen (closing, predictive back) its viewport is frozen into a bitmap that is scaled instead of the view.
 * Everything is restored when the transition settles. A Picture recording is used rather than PixelCopy: it is
 * synchronous (ready for the very first transition frame) and captures exactly the committed layer, without chrome.
 */
@Composable
fun rememberSurfaceSnapshot(view: ViewGroup?, moving: Boolean): ImageBitmap? {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // The wet layer also hides while the window has no focus or the screen is not resumed: a swipe home or to recents
    // scales the app window, and a front-buffered surface does not follow that system animation (it lags, tears or
    // flashes). Drawing is impossible then anyway; it reappears when the editor is back in front.
    DisposableEffect(view, moving, lifecycle) {
        val v = view ?: return@DisposableEffect onDispose { }
        val apply = { showWetLayer(v, !moving && v.hasWindowFocus() && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
        val focus = ViewTreeObserver.OnWindowFocusChangeListener { apply() }
        val events = LifecycleEventObserver { _, _ -> apply() }
        v.viewTreeObserver.addOnWindowFocusChangeListener(focus)
        lifecycle.addObserver(events)
        apply()
        onDispose {
            if (v.viewTreeObserver.isAlive) v.viewTreeObserver.removeOnWindowFocusChangeListener(focus)
            lifecycle.removeObserver(events)
        }
    }
    // Recording the view is quick and must happen on the UI thread; turning the recording into pixels is the slow
    // part and runs on Default. The live view stays visible until the bitmap is ready (same pixels, so no flicker).
    // The producer is cancelled when the transition stops moving (a cancelled predictive back), so nothing stale lands.
    val snap = produceState<ImageBitmap?>(null, view, moving) {
        value = null
        val v = view
        if (moving && v != null) {
            showWetLayer(v, false)   // idempotent; the recording must not include the surface's punched hole
            val picture = recordViewport(v) ?: return@produceState
            value = withContext(Dispatchers.Default) { rasterize(picture) }?.asImageBitmap()
        }
    }
    return if (moving) snap.value else null
}

/** The frozen viewport, drawn where the live view sits (the view itself is faded to 0 meanwhile). */
@Composable
fun SnapshotImage(snap: ImageBitmap?) {
    if (snap != null) Image(snap, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
}

/** Shows or hides Ink's front-buffered wet layer; committed ink is drawn by the parent and is unaffected. */
fun showWetLayer(root: ViewGroup, show: Boolean) {
    val want = if (show) View.VISIBLE else View.INVISIBLE
    for (i in 0 until root.childCount) {
        val child = root.getChildAt(i)
        if (child is InProgressStrokesView && child.visibility != want) child.visibility = want
    }
}

/** Records the view into a [Picture] (UI thread, no pixels yet); null if it is not laid out. */
fun recordViewport(view: View): Picture? {
    if (view.width <= 0 || view.height <= 0) return null
    return runCatching {
        val picture = Picture()
        val canvas = picture.beginRecording(view.width, view.height)
        view.draw(canvas)
        picture.endRecording()
        picture
    }.getOrNull()
}

/** Pixels of a recorded viewport; any thread. Null when a bitmap the recording points at was recycled meanwhile. */
fun rasterize(picture: Picture): Bitmap? = runCatching { Bitmap.createBitmap(picture) }.getOrNull()
