package vn.noteri.feature.backup

import vn.noteri.core.data.db.DocEntity
import vn.noteri.core.data.db.FolderEntity
import vn.noteri.core.data.db.PageEntity
import java.io.File

/**
 * Everything a restore or legacy import wants to write, already validated and staged on disk. [staged] maps doc id to
 * a directory that will become `docs/<id>`. Nothing in the live data changed yet when a plan exists.
 */
class RestorePlan(
    val folders: List<FolderEntity>,
    val docs: List<DocEntity>,
    val pages: List<PageEntity>,
    val staged: Map<String, File>,
    /** Hôm nay data and settings: only applied by "Thay thế tất cả". */
    val today: TodayData? = null,
    val settings: Map<String, String> = emptyMap(),
    /** For [RestoreSummary]: how many items could not be read (legacy import only). */
    val unreadable: Int = 0,
    val counts: Map<String, Int> = emptyMap(),
)

/** What the user sees afterwards. */
data class RestoreSummary(val docs: Int, val folders: Int, val unreadable: Int, val counts: Map<String, Int>)

enum class RestoreMode { Add, Replace }
