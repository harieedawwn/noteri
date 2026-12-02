package vn.noteri.core.design

import androidx.compose.ui.graphics.vector.ImageVector

/** Glyphs a folder pocket can wear (legacy "Chọn biểu tượng"). Index 0 = none. Stored as the index; append only. */
object FolderIcons {
    val all: List<ImageVector?> = listOf(
        null, NoteriIcons.Book, NoteriIcons.Star, NoteriIcons.Heart, NoteriIcons.Home, NoteriIcons.Bookmark,
        NoteriIcons.Pen, NoteriIcons.Calendar, NoteriIcons.Image, NoteriIcons.Mic, NoteriIcons.Bell, NoteriIcons.Pin,
        NoteriIcons.File, NoteriIcons.Note, NoteriIcons.Sticky, NoteriIcons.Mind, NoteriIcons.Palette, NoteriIcons.Camera,
        NoteriIcons.Moon, NoteriIcons.Lock, NoteriIcons.Archive, NoteriIcons.Play, NoteriIcons.Marker,
        NoteriIcons.Shapes, NoteriIcons.Text,
    )
    fun of(index: Int): ImageVector? = all.getOrNull(index)
}
