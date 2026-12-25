package vn.noteri.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction

/**
 * Recognised handwriting of one page (P25). FTS4 so library search is instant. Queries always name the `body`
 * column (the diacritic-folded, lower-cased text, see `fold`), so the other columns never match. [text] keeps what the recogniser returned, for snippets and
 * titles; [stamp] is the ink file's `lastModified` when it was recognised (a changed stamp = recognise again).
 */
@Fts4
@Entity(tableName = "page_text")
data class PageText(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowId: Int = 0,
    /** Not called `docId`: FTS tables already have a `docid` alias for the rowid. */
    val doc: String,
    val pageIndex: Int,
    val stamp: Long,
    val text: String,
    val body: String,
)

/** One row of "which pages are already recognised, and from which ink version". */
data class PageStamp(val docId: String, val pageIndex: Int, val stamp: Long)

@Dao
interface PageTextDao {
    @Query("SELECT doc AS docId, pageIndex, stamp FROM page_text")
    suspend fun stamps(): List<PageStamp>

    @Query("DELETE FROM page_text WHERE doc = :docId AND pageIndex = :pageIndex")
    suspend fun delete(docId: String, pageIndex: Int)

    @Query("DELETE FROM page_text WHERE doc = :docId")
    suspend fun deleteDoc(docId: String)

    @Query("DELETE FROM page_text WHERE doc = :docId AND pageIndex >= :fromIndex")
    suspend fun deleteFrom(docId: String, fromIndex: Int)

    @Query("DELETE FROM page_text")
    suspend fun clear()

    @Insert
    suspend fun insert(row: PageText)

    /** Replaces the text of one page (FTS tables have no upsert). */
    @Transaction
    suspend fun put(row: PageText) { delete(row.doc, row.pageIndex); insert(row) }

    @Query("SELECT text FROM page_text WHERE doc = :docId AND pageIndex = :pageIndex")
    suspend fun text(docId: String, pageIndex: Int): String?

    /** [match] is an FTS4 expression such as `body:do* body:an*` (built by `PageTextQuery`). */
    @Query("SELECT rowid, doc, pageIndex, stamp, text, body FROM page_text WHERE body MATCH :match LIMIT :limit")
    suspend fun search(match: String, limit: Int): List<PageText>

    /** [search] in the text documents ([kind] = TEXT) only. */
    @Query("SELECT rowid, doc, pageIndex, stamp, text, body FROM page_text WHERE body MATCH :match AND doc IN (SELECT id FROM docs WHERE kind = :kind AND deletedAt IS NULL) LIMIT :limit")
    suspend fun searchKind(match: String, kind: String, limit: Int): List<PageText>

    /** [search] in everything that is not [kind]: handwriting. */
    @Query("SELECT rowid, doc, pageIndex, stamp, text, body FROM page_text WHERE body MATCH :match AND doc NOT IN (SELECT id FROM docs WHERE kind = :kind) LIMIT :limit")
    suspend fun searchOther(match: String, kind: String, limit: Int): List<PageText>
}
