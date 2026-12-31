package vn.noteri.feature.library

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.unit.Dp
import vn.noteri.R
import vn.noteri.core.design.CreateDims

/** What can be made, all equal in rank, in the order of the tiles. [iconSize] is the largest the render is shown at. */
enum class CreateKind(@StringRes val title: Int, @DrawableRes val icon: Int, val fill: CreateDims.Fill, val iconSize: Dp = CreateDims.wideIcon) {
    PAGE(R.string.create_page, R.drawable.create3d_trang, CreateDims.page),
    NOTE(R.string.create_note, R.drawable.create3d_note, CreateDims.note),
    AUDIO(R.string.create_audio, R.drawable.create3d_ghiam, CreateDims.audio, CreateDims.micIcon),
    PDF(R.string.create_pdf, R.drawable.create3d_pdf, CreateDims.pdf),
    IMAGE(R.string.create_image, R.drawable.create3d_anh, CreateDims.image, CreateDims.smallIcon),
    TEXT(R.string.create_text, R.drawable.create3d_vanban, CreateDims.text, CreateDims.smallIcon),
    FOLDER(R.string.create_folder, R.drawable.create3d_thumuc, CreateDims.folder, CreateDims.smallIcon),
}
