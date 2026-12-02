package vn.noteri.core.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import android.content.Context
import kotlinx.coroutines.flow.Flow
import vn.noteri.core.data.today.DayMark
import vn.noteri.core.data.today.DayMarkDao
import vn.noteri.core.data.today.MIGRATION_1_2
import vn.noteri.core.data.today.MIGRATION_2_3
import vn.noteri.core.data.today.MIGRATION_4_5
import vn.noteri.core.data.today.TimetableDao
import vn.noteri.core.data.today.TimetableSlot
import vn.noteri.core.data.today.TodayCard
import vn.noteri.core.data.today.TodayCardDao
import vn.noteri.core.data.today.Todo
import vn.noteri.core.data.today.TodoDao

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders WHERE deletedAt IS NULL ORDER BY sort ASC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE deletedAt IS NULL")
    suspend fun live(): List<FolderEntity>

    @Query("UPDATE folders SET deletedAt = :at WHERE id IN (:ids) AND deletedAt IS NULL")
    suspend fun trash(ids: List<String>, at: Long)

    @Query("UPDATE folders SET deletedAt = NULL WHERE deletedAt = :at")
    suspend fun restore(at: Long)

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun get(id: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(f: FolderEntity)

    @Query("DELETE FROM folders WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purge(before: Long)

    @Query("SELECT COALESCE(MAX(sort), 0) FROM folders")
    suspend fun maxSort(): Long
}

@Dao
interface DocDao {
    @Query("SELECT * FROM docs WHERE deletedAt IS NULL ORDER BY sort ASC")
    fun observeAll(): Flow<List<DocEntity>>

    @Query("SELECT * FROM docs WHERE deletedAt IS NULL")
    suspend fun live(): List<DocEntity>

    @Query("SELECT * FROM docs WHERE id = :id")
    suspend fun get(id: String): DocEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(d: DocEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(d: List<DocEntity>)

    @Query("UPDATE docs SET deletedAt = :at WHERE id = :id AND deletedAt IS NULL")
    suspend fun trash(id: String, at: Long)

    @Query("UPDATE docs SET deletedAt = :at WHERE folderId IN (:folderIds) AND deletedAt IS NULL")
    suspend fun trashInFolders(folderIds: List<String>, at: Long)

    @Query("UPDATE docs SET deletedAt = NULL WHERE deletedAt = :at")
    suspend fun restore(at: Long)

    @Query("SELECT id FROM docs WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeable(before: Long): List<String>

    @Query("DELETE FROM docs WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purge(before: Long)

    @Query("SELECT COALESCE(MAX(sort), 0) FROM docs")
    suspend fun maxSort(): Long
}

@Dao
interface PageDao {
    @Query("SELECT * FROM pages WHERE docId = :docId ORDER BY `index`")
    suspend fun forDoc(docId: String): List<PageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(p: List<PageEntity>)

    @Query("DELETE FROM pages WHERE docId = :docId")
    suspend fun deleteForDoc(docId: String)
}

@Database(
    entities = [FolderEntity::class, DocEntity::class, PageEntity::class, DayMark::class, Todo::class, TodayCard::class, TimetableSlot::class, PageText::class],
    version = 6, exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun folders(): FolderDao
    abstract fun docs(): DocDao
    abstract fun pages(): PageDao
    abstract fun dayMarks(): DayMarkDao
    abstract fun todos(): TodoDao
    abstract fun todayCards(): TodayCardDao
    abstract fun timetable(): TimetableDao
    abstract fun pageText(): PageTextDao

    companion object {
        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "noteri.db")
                // Migrations go in core/data/db/migrations as the schema grows; never destructive.
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .build()
    }
}
