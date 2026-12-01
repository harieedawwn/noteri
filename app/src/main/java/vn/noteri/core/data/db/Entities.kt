package vn.noteri.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import vn.noteri.core.model.Doc
import vn.noteri.core.model.DocKind
import vn.noteri.core.model.Folder
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperDensity
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle

@Entity(tableName = "folders", indices = [Index("parentId")])
data class FolderEntity(
    @PrimaryKey val id: String,
    val parentId: String?,
    val name: String,
    val colorIndex: Int,
    val sort: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    @ColumnInfo(defaultValue = "0") val icon: Int = 0,
)

@Entity(tableName = "docs", indices = [Index("folderId")])
data class DocEntity(
    @PrimaryKey val id: String,
    val folderId: String?,
    val kind: String,
    val title: String,
    val paperStyle: String,
    val paperSize: String,
    val paperColor: Int,
    val pageCount: Int,
    val lastPage: Int,
    val sort: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val openedAt: Long,
    val deletedAt: Long?,
    @ColumnInfo(defaultValue = "1") val paperDensity: Int = 1,
)

/** Page geometry; ink/objects live in files (architecture.md). Background: "paper" | "pdf:<n>" | "image:<fileId>". */
@Entity(tableName = "pages", primaryKeys = ["docId", "index"])
data class PageEntity(
    val docId: String,
    val index: Int,
    val widthPt: Float,
    val heightPt: Float,
    val background: String,
)

fun FolderEntity.toModel() = Folder(id, parentId, name, colorIndex, sort, createdAt, updatedAt, deletedAt, icon)
fun Folder.toEntity() = FolderEntity(id, parentId, name, colorIndex, sort, createdAt, updatedAt, deletedAt, icon)

fun DocEntity.toModel() = Doc(
    id, folderId, enumOr(kind, DocKind.NOTEBOOK), title,
    Paper(enumOr(paperStyle, PaperStyle.BLANK), enumOr(paperSize, PaperSize.A4), paperColor, PaperDensity.entries.getOrElse(paperDensity) { PaperDensity.NORMAL }),
    pageCount, lastPage, sort, createdAt, updatedAt, openedAt, deletedAt,
)

fun Doc.toEntity() = DocEntity(
    id, folderId, kind.name, title, paper.style.name, paper.size.name, paper.colorIndex,
    pageCount, lastPage, sort, createdAt, updatedAt, openedAt, deletedAt, paper.density.ordinal,
)

private inline fun <reified T : Enum<T>> enumOr(name: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
