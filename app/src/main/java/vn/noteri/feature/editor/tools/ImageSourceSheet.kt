package vn.noteri.feature.editor.tools

import vn.noteri.core.design.NoteriIcons
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.feature.library.ActionRow
import vn.noteri.feature.library.NoteriSheet

/** "Thêm ảnh": gallery (system photo picker) or camera. */
@Composable
fun ImageSourceSheet(onGallery: () -> Unit, onCamera: () -> Unit, onDismiss: () -> Unit) {
    NoteriSheet(onDismiss, stringResource(R.string.image_source_title)) {
        ActionRow(NoteriIcons.Photos, stringResource(R.string.image_gallery), onGallery)
        ActionRow(NoteriIcons.Camera, stringResource(R.string.image_camera), onCamera)
    }
}
