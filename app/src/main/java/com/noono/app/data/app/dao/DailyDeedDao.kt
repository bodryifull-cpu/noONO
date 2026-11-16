package com.noono.app.data.app.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.noono.app.data.app.entity.DailyDeedEntity
import com.noono.app.data.app.enums.DailyDeedType
import kotlinx.coroutines.flow.Flow

/**
 * DAO для ежедневных подвигов.
 *
 * UNIQUE(date, type) гарантируется индексом в [DailyDeedEntity].
 * При попытке вставить дубликат — [OnConflictStrategy.IGNORE] (вернётся -1).
 */
@Dao
interface DailyDeedDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(deed: DailyDeedEntity): Long

    @Update
    suspend fun update(deed: DailyDeedEntity)

    @Query("SELECT * FROM daily_deeds WHERE date = :date")
    fun observeForDate(date: String): Flow<List<DailyDeedEntity>>

    @Query("SELECT * FROM daily_deeds WHERE date = :date")
    suspend fun loadForDate(date: String): List<DailyDeedEntity>

    @Query("SELECT * FROM daily_deeds WHERE date = :date AND type = :type LIMIT 1")
    suspend fun getByDateAndType(date: String, type: DailyDeedType): DailyDeedEntity?

    @Query("UPDATE daily_deeds SET completed = 1, completed_at = :completedAt, valour_awarded = :valour WHERE date = :date AND type = :type")
    suspend fun markCompleted(date: String, type: DailyDeedType, completedAt: Long, valour: Int): Int

    @Query("SELECT COUNT(*) FROM daily_deeds WHERE date = :date AND completed = 1")
    suspend fun countCompletedOn(date: String): Int

    @Query("SELECT SUM(valour_awarded) FROM daily_deeds WHERE date BETWEEN :start AND :end")
    suspend fun sumValourInRange(start: String, end: String): Int?

    @Query("SELECT SUM(valour_awarded) FROM daily_deeds WHERE date = :date")
    fun observeValourForDate(date: String): Flow<Int?>
}
