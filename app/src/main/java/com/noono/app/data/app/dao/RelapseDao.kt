package com.noono.app.data.app.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.noono.app.data.app.entity.RelapseEntity
import kotlinx.coroutines.flow.Flow

/**
 * Проекция для топ-триггеров: тег + количество срывов.
 */
data class TriggerCount(
    val tag: String,
    val count: Int,
)

/**
 * DAO для карточек срывов.
 */
@Dao
interface RelapseDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(relapse: RelapseEntity): Long

    @Update
    suspend fun update(relapse: RelapseEntity)

    @Delete
    suspend fun delete(relapse: RelapseEntity)

    @Query("SELECT * FROM relapses WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RelapseEntity?

    @Query("SELECT * FROM relapses ORDER BY datetime DESC")
    fun observeAll(): Flow<List<RelapseEntity>>

    @Query("SELECT * FROM relapses ORDER BY datetime DESC")
    suspend fun loadAll(): List<RelapseEntity>

    @Query("SELECT * FROM relapses ORDER BY datetime DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<RelapseEntity>>

    /** Одноразовая загрузка свежих срывов (для rule-based движков). */
    @Query("SELECT * FROM relapses ORDER BY datetime DESC LIMIT :limit")
    suspend fun loadRecent(limit: Int): List<RelapseEntity>

    @Query("SELECT * FROM relapses WHERE datetime BETWEEN :start AND :end ORDER BY datetime DESC")
    fun observeInRange(start: Long, end: Long): Flow<List<RelapseEntity>>

    @Query("SELECT * FROM relapses WHERE day_id = :dayId ORDER BY datetime DESC")
    fun observeForDay(dayId: String): Flow<List<RelapseEntity>>

    @Query("SELECT COUNT(*) FROM relapses")
    suspend fun totalCount(): Int

    @Query("SELECT COUNT(*) FROM relapses WHERE datetime >= :since")
    suspend fun countSince(since: Long): Int

    /**
     * Топ-N тегов-триггеров за период.
     *
     * Реализация: вытаскиваем все relapses, разбираем tagsCsv в коде
     * (SQLite не умеет split), потом агрегируем в [com.noono.app.data.app.repository.RelapseRepository].
     * Для MVP-1 — простой подход. В v1.0 переедем на отдельную таблицу
     * relapse_tags(id, relapse_id, tag) с FTS-индексом для частотного поиска.
     */
    @Query("SELECT tags_csv FROM relapses WHERE datetime BETWEEN :start AND :end")
    suspend fun loadTagsInRange(start: Long, end: Long): List<String>
}
