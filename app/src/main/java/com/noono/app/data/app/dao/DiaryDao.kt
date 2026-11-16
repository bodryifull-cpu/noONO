package com.noono.app.data.app.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.noono.app.data.app.entity.DiaryEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO для записей дневника.
 *
 * Полнотекстовый поиск в MVP-1 — LIKE %query%. В v1.0 переедем на FTS4/FTS5
 * через @FtsVirtualTable, чтобы поддержать морфологию русского и быстрый
 * поиск по 10k+ записям.
 */
@Dao
interface DiaryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: DiaryEntity): Long

    @Update
    suspend fun update(entry: DiaryEntity)

    @Delete
    suspend fun delete(entry: DiaryEntity)

    @Query("SELECT * FROM diary_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DiaryEntity?

    @Query("SELECT * FROM diary_entries ORDER BY datetime DESC")
    fun observeAll(): Flow<List<DiaryEntity>>

    @Query("SELECT * FROM diary_entries ORDER BY datetime DESC")
    suspend fun loadAll(): List<DiaryEntity>

    @Query("SELECT * FROM diary_entries ORDER BY datetime DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DiaryEntity>>

    @Query("SELECT * FROM diary_entries WHERE day_id = :dayId ORDER BY datetime DESC")
    fun observeForDay(dayId: String): Flow<List<DiaryEntity>>

    @Query("SELECT * FROM diary_entries WHERE datetime BETWEEN :start AND :end ORDER BY datetime DESC")
    fun observeInRange(start: Long, end: Long): Flow<List<DiaryEntity>>

    @Query("SELECT * FROM diary_entries WHERE text LIKE '%' || :query || '%' ORDER BY datetime DESC")
    suspend fun search(query: String): List<DiaryEntity>

    @Query("SELECT COUNT(*) FROM diary_entries")
    suspend fun totalCount(): Int

    @Query("SELECT COUNT(*) FROM diary_entries WHERE datetime >= :since")
    suspend fun countSince(since: Long): Int
}
