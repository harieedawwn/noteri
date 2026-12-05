package vn.noteri.core.data.today

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DayMarkDao {
    @Query("SELECT * FROM day_marks WHERE date >= :from AND date <= :to")
    fun observeRange(from: String, to: String): Flow<List<DayMark>>

    @Query("SELECT * FROM day_marks WHERE date = :date")
    suspend fun get(date: String): DayMark?

    @Query("SELECT * FROM day_marks WHERE important = 1")
    suspend fun important(): List<DayMark>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(m: DayMark)

    @Query("DELETE FROM day_marks WHERE date = :date")
    suspend fun delete(date: String)
}

@Dao
interface TodoDao {
    @Query("SELECT * FROM todos ORDER BY done ASC, sort ASC")
    fun observeAll(): Flow<List<Todo>>

    @Query("SELECT * FROM todos")
    suspend fun all(): List<Todo>

    @Query("SELECT * FROM todos WHERE id = :id")
    suspend fun get(id: Long): Todo?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(t: Todo): Long

    @Query("DELETE FROM todos WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COALESCE(MAX(sort), 0) FROM todos")
    suspend fun maxSort(): Long
}

@Dao
interface TodayCardDao {
    @Query("SELECT * FROM today_cards ORDER BY sort ASC")
    fun observeAll(): Flow<List<TodayCard>>

    @Query("SELECT COUNT(*) FROM today_cards")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(c: TodayCard)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(c: List<TodayCard>)

    @Query("DELETE FROM today_cards WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface TimetableDao {
    @Query("SELECT * FROM timetable_slots ORDER BY weekday ASC, start ASC")
    fun observeAll(): Flow<List<TimetableSlot>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(s: TimetableSlot): Long

    @Query("DELETE FROM timetable_slots WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM timetable_slots ORDER BY id ASC")
    suspend fun all(): List<TimetableSlot>

    @Query("DELETE FROM timetable_slots")
    suspend fun clear()
}
