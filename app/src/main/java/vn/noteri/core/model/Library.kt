package vn.noteri.core.model

import androidx.compose.runtime.Immutable

enum class DocKind { NOTEBOOK, PDF, NOTE, IMAGE, AUDIO, TEXT }
enum class PaperGroup { BASIC, SCHOOL, EXAM, IELTS }

/** Stored by name; append only. [form] = a printed form that only makes sense on A4 at its own spacing. */
enum class PaperStyle(val group: PaperGroup, val form: Boolean = false) {
    BLANK(PaperGroup.BASIC), LINED(PaperGroup.BASIC), GRID(PaperGroup.BASIC), DOTS(PaperGroup.BASIC),
    MARGIN(PaperGroup.SCHOOL), OLY(PaperGroup.SCHOOL), CORNELL(PaperGroup.SCHOOL), MILLI(PaperGroup.SCHOOL), MUSIC(PaperGroup.SCHOOL),
    EXAM_THPT(PaperGroup.EXAM, true), EXAM_CLASS(PaperGroup.EXAM, true), ANSWERS_THPT(PaperGroup.EXAM, true),
    IELTS_TASK1(PaperGroup.IELTS, true), IELTS_TASK2(PaperGroup.IELTS, true), IELTS_ANSWERS(PaperGroup.IELTS, true),
    ANSWERS_18(PaperGroup.EXAM, true), ANSWERS_12(PaperGroup.EXAM, true), ANSWERS_HSG(PaperGroup.EXAM, true), ANSWERS_50(PaperGroup.EXAM, true),
}
/** Stored by name; append only. [INFINITE] = "Một trang dài", one page that grows; the others are separate pages that follow each other (PageFlow). */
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
    /** This paper with another pattern; a form brings its own size and spacing. */
    fun with(s: PaperStyle): Paper = if (s.form) copy(style = s, size = PaperSize.A4, density = PaperDensity.NORMAL) else copy(style = s)

    /** One long page, or separate pages; a printed form is always separate pages, so it gives way to plain paper. */
    fun withPages(long: Boolean): Paper = when {
        !long -> if (size == PaperSize.INFINITE) copy(size = PaperSize.A4) else this
        style.form -> copy(style = PaperStyle.LINED, size = PaperSize.INFINITE)
        else -> copy(size = PaperSize.INFINITE)
    }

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
