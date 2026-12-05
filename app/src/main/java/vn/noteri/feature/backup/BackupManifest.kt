package vn.noteri.feature.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import vn.noteri.core.data.db.DocEntity
import vn.noteri.core.data.db.FolderEntity
import vn.noteri.core.data.db.PageEntity
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.TodayCard
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.data.today.Todo

const val BACKUP_FORMAT = 2
const val BACKUP_APP = "noteri-android"

/** `manifest.json` of a v2 backup (docs/spec/data.md). Doc files live in the zip under `docs/<id>/`. */
@Serializable
data class BackupManifest(
    val app: String = BACKUP_APP,
    val fmt: Int = BACKUP_FORMAT,
    val appVersion: String = "",
    val createdAt: Long = 0,
    val scope: String = SCOPE_ALL,
    val rootFolderId: String? = null,
    val folders: List<FolderDto> = emptyList(),
    val docs: List<DocDto> = emptyList(),
    val pages: List<PageDto> = emptyList(),
    val today: TodayData = TodayData(),
    val settings: Map<String, String> = emptyMap(),
) {
    companion object {
        const val SCOPE_ALL = "all"
        const val SCOPE_FOLDER = "folder"
    }
}

@Serializable
data class FolderDto(
    val id: String, val parentId: String?, val name: String, val colorIndex: Int,
    val sort: Long, val createdAt: Long, val updatedAt: Long, val icon: Int = 0,
)

@Serializable
data class DocDto(
    val id: String, val folderId: String?, val kind: String, val title: String,
    val paperStyle: String, val paperSize: String, val paperColor: Int,
    val pageCount: Int, val lastPage: Int, val sort: Long, val createdAt: Long, val updatedAt: Long, val openedAt: Long,
    val paperDensity: Int = 1,
)

@Serializable
data class PageDto(val docId: String, val index: Int, val widthPt: Float, val heightPt: Float, val background: String)

@Serializable
data class TodoDto(
    val id: Long, val date: String?, val time: Int?, val reminderMinutes: Int?, val text: String,
    val done: Boolean, val sort: Long,
)

@Serializable
data class CardDto(val id: String, val type: String, val sort: Long, val text: String, val date: String?, val docId: String?)

@Serializable
data class MarkDto(val date: String, val color: Int?, val note: String?, val important: Boolean = false)

/** Hôm nay data. Quick notes and countdowns are cards (type tells which); kept in [cards] together. */
@Serializable
data class TodayData(
    val todos: List<TodoDto> = emptyList(),
    val cards: List<CardDto> = emptyList(),
    val dayMarks: List<MarkDto> = emptyList(),
    val timetable: List<SlotDto> = emptyList(),
)

@Serializable
data class SlotDto(val weekday: Int, val start: Int, val end: Int, val subject: String, val room: String?, val colorIndex: Int)

/** Stable JSON (no pretty print, defaults written) so identical data gives identical bytes. */
val BackupJson = Json { encodeDefaults = true; ignoreUnknownKeys = true; explicitNulls = true }

fun FolderEntity.dto() = FolderDto(id, parentId, name, colorIndex, sort, createdAt, updatedAt, icon)
fun FolderDto.entity() = FolderEntity(id, parentId, name, colorIndex, sort, createdAt, updatedAt, null, icon)
fun DocEntity.dto() = DocDto(id, folderId, kind, title, paperStyle, paperSize, paperColor, pageCount, lastPage, sort, createdAt, updatedAt, openedAt, paperDensity)
fun DocDto.entity() = DocEntity(id, folderId, kind, title, paperStyle, paperSize, paperColor, pageCount, lastPage, sort, createdAt, updatedAt, openedAt, null, paperDensity)
fun PageEntity.dto() = PageDto(docId, index, widthPt, heightPt, background)
fun PageDto.entity() = PageEntity(docId, index, widthPt, heightPt, background)
fun Todo.dto() = TodoDto(id, date, time, reminderMinutes, text, done, sort)
fun TodoDto.entity() = Todo(id, date, time, reminderMinutes, text, done, sort)
fun TodayCard.dto() = CardDto(id, type, sort, text, date, docId)
fun CardDto.entity() = TodayCard(id, type, sort, text, date, docId)
fun DayMark.dto() = MarkDto(date, color, note, important)
fun TimetableSlot.dto() = SlotDto(weekday, start, end, subject, room, colorIndex)
fun SlotDto.entity() = TimetableSlot(0, weekday, start, end, subject, room, colorIndex)
fun MarkDto.entity() = DayMark(date, color, note, important)
