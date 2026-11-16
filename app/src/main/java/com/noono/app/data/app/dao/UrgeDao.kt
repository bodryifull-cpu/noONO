package com.noono.app.data.app.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.noono.app.data.app.entity.UrgeEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO для фиксаций тяги (SOS-таймер).
 */
@Dao
interface UrgeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(urge: UrgeEntity): Long

    @Query("SELECT * FROM urges ORDER BY datetime DESC")
    fun observeAll(): Flow<List<UrgeEntity>>

    @Query("SELECT * FROM urges ORDER BY datetime DESC")
    suspend fun loadAll(): List<UrgeEntity>

    @Query("SELECT * FROM urges WHERE day_id = :dayId ORDER BY datetime DESC")
    fun observeForDay(dayId: String): Flow<List<UrgeEntity>>

    @Query("SELECT * FROM urges WHERE datetime BETWEEN :start AND :end ORDER BY datetime DESC")
    fun observeInRange(start: Long, end: Long): Flow<List<UrgeEntity>>

    @Query("SELECT COUNT(*) FROM urges WHERE coped = 1")
    suspend fun countWon(): Int

    @Query("SELECT COUNT(*) FROM urges WHERE coped = 1 AND datetime >= :since")
    suspend fun countWonSince(since: Long): Int

    @Query("SELECT * FROM urges WHERE coped = 1 ORDER BY datetime DESC LIMIT :limit")
    fun observeRecentWon(limit: Int): Flow<List<UrgeEntity>>
}
