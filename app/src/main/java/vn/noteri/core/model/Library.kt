package vn.noteri.core.model

import androidx.compose.runtime.Immutable

enum class DocKind { NOTEBOOK, PDF, NOTE, IMAGE, AUDIO, TEXT }
enum class PaperStyle { BLANK, LINED, GRID, DOTS }
enum class PaperSize { A4, A5, LETTER, SQUARE, INFINITE }
/** Spacing of lines, grid and dots (legacy "Thưa / Vừa / Sát"). [factor] scales the base spacing. */
enum class PaperDensity(val factor: Float) { LOOSE(1.4f), NORMAL(1f), TIGHT(0.7f) }

/** Index into [vn.noteri.core.design.PaperColors.all]; keeps the model free of UI types. */
@Immutable
data class Paper(
    val style: PaperStyle = PaperStyle.BLANK,
    val size: PaperSize = PaperSize.A4,
    val colorIndex: Int = 0,
    val density: PaperDensity = PaperDensity.NORMAL,
) {
    /** Width / height of one page. */
    val aspect: Float
        get() = when (size) {
            PaperSize.A4 -> 210f / 297f
            PaperSize.A5 -> 148f / 210f
            PaperSize.LETTER -> 216f / 279f
            PaperSize.SQUARE -> 1f
            PaperSize.INFINITE -> 3f / 4f
        }
}

@Immutable
data class Folder(
    val id: String,
    val parentId: String?,
    val name: String,
    val colorIndex: Int,
    val sort: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null,
    /** Index into [vn.noteri.core.design.FolderIcons.all]; 0 = the plain pocket. */
    val icon: Int = 0,
)

@Immutable
data class Doc(
    val id: String,
    val folderId: String?,
    val kind: DocKind,
    val title: String,
    val paper: Paper,
    val pageCount: Int,
    val lastPage: Int,
    val sort: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val openedAt: Long,
    val deletedAt: Long? = null,
)

/** Filter chips of "Gần đây". */
enum class DocFilter { ALL, NOTEBOOK, PDF, NOTE }
