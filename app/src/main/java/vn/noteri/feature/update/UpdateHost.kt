package vn.noteri.feature.update

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.App
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import java.net.URL

/** Overlay hosted once above the nav graph: update dialog + "Đã cập nhật" snackbar. */
@Composable
fun UpdateHost() {
    val ctx = LocalContext.current
    val controller = remember { (ctx.applicationContext as App).container.updates }
    val ui by controller.ui.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) controller.onResume() }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    LaunchedEffect(Unit) { controller.start() }

    val imageUrl = when (val s = ui) {
        is UpdateUi.Available -> s.info.image
        is UpdateUi.Downloading -> s.info.image
        is UpdateUi.Ready -> s.info.image
        is UpdateUi.WhatsNew -> s.info.image
        else -> ""
    }
    var hero by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(imageUrl) { hero = if (imageUrl.isBlank()) null else loadHero(imageUrl) }

    val actions = remember(controller) {
        UpdateActions(controller::download, controller::cancelDownload, controller::install, controller::later, controller::dismissUpdated)
    }
    val failed by controller.downloadFailed.collectAsStateWithLifecycle()
    UpdateDialog(ui, hero, actions, failed)
    (ui as? UpdateUi.Updated)?.let { u ->
        Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = Sizes.addButton + Space.xl), contentAlignment = Alignment.BottomCenter) {
            UpdatedSnackbar(u.versionName, hasNotes = u.info != null, onShow = controller::showWhatsNew, onDismiss = controller::dismissUpdated)
        }
    }
}

private suspend fun loadHero(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
        URL(url).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
    } catch (_: Exception) {
        null
    }
}
