package com.noono.app.data.app.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.noono.app.data.app.entity.DayEntity
import com.noono.app.data.app.enums.DayStatus
import kotlinx.coroutines.flow.Flow

/**
 * DAO для дней. Ключ — строковая дата YYYY-MM-DD.
 */
@Dao
interface DayDao {

    /**
     * Вставка дня. ТОЛЬКО IGNORE: никаких REPLACE-upsert — REPLACE физически
     * удаляет строку и вставляет заново, что срабатывает ON DELETE CASCADE
     * и стирает daily_deeds/relapses/urges/diary_entries этого дня.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(day: DayEntity): Long

    /** Обновление существующего дня — НЕ удаляет строку (CASCADE безопасен). */
    @Update
    suspend fun update(day: DayEntity)

    @Query("SELECT * FROM days WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): DayEntity?

    @Query("SELECT * FROM days WHERE date = :date LIMIT 1")
    fun observeByDate(date: String): Flow<DayEntity?>

    @Query("SELECT * FROM days WHERE date BETWEEN :start AND :end ORDER BY date ASC")
    fun observeRange(start: String, end: String): Flow<List<DayEntity>>

    @Query("SELECT * FROM days ORDER BY date ASC")
    fun observeAll(): Flow<List<DayEntity>>

    @Query("SELECT * FROM days WHERE date BETWEEN :start AND :end ORDER BY date ASC")
    suspend fun loadRange(start: String, end: String): List<DayEntity>

    @Query("SELECT COUNT(*) FROM days WHERE status = :status AND date BETWEEN :start AND :end")
    suspend fun countByStatus(start: String, end: String, status: DayStatus): Int

    @Query("UPDATE days SET status = :status, updated_at = :now WHERE date = :date")
    suspend fun updateStatus(date: String, status: DayStatus, now: Long = System.currentTimeMillis())

    @Query("UPDATE days SET checkin_mood = :mood, updated_at = :now WHERE date = :date")
    suspend fun updateMood(date: String, mood: Int?, now: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM days")
    suspend fun totalCount(): Int

    @Query("SELECT * FROM days ORDER BY date ASC")
    suspend fun loadAll(): List<DayEntity>

    /** Полное удаление истории дней; записи-сателлиты удаляются по FK CASCADE. */
    @Query("DELETE FROM days")
    suspend fun deleteAll(): Int
}
