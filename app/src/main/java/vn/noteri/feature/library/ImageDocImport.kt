package vn.noteri.feature.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import vn.noteri.App
import java.io.File

/** "Ảnh" tile: pick or take a photo and create a photo document from it. [pickGallery]/[takePhoto] open the system UI. */
@Stable
class ImageDocImport(val pickGallery: () -> Unit, val takePhoto: () -> Unit)

/** [onCreated] gets the new doc id; [onFailed] runs when the picture cannot be read. Both are called on the main thread. */
@Composable
fun rememberImageDocImport(parentId: String?, onCreated: (String) -> Unit, onFailed: () -> Unit): ImageDocImport {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as App).container }
    val scope = rememberCoroutineScope()
    val parent by rememberUpdatedState(parentId)
    val created by rememberUpdatedState(onCreated)
    val failed by rememberUpdatedState(onFailed)
    fun import(uri: Uri) {
        scope.launch {
            val doc = runCatching { container.imageDocs.create(context.contentResolver, uri, parent) }.getOrNull()
            if (doc != null) created(doc.id) else failed()
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) import(uri) }
    var cameraTarget by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraTarget
        if (ok && uri != null) import(uri)
    }
    return remember(gallery, camera) {
        ImageDocImport(
            pickGallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            takePhoto = {
                val dir = File(context.cacheDir, "editor").apply { mkdirs() }
                val u = FileProvider.getUriForFile(context, "${context.packageName}.files", File(dir, "camera-${System.currentTimeMillis()}.jpg"))
                cameraTarget = u; camera.launch(u)
            },
        )
    }
}
