package com.noono.app.data.app.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.noono.app.data.app.entity.KnightRankEntity
import com.noono.app.data.app.enums.KnightRank
import kotlinx.coroutines.flow.Flow

/**
 * DAO для текущего ранга рыцаря (single-row).
 */
@Dao
interface KnightRankDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: KnightRankEntity)

    @Update
    suspend fun update(entity: KnightRankEntity)

    @Query("SELECT * FROM knight_rank WHERE id = 1 LIMIT 1")
    suspend fun get(): KnightRankEntity?

    @Query("SELECT * FROM knight_rank WHERE id = 1 LIMIT 1")
    fun observe(): Flow<KnightRankEntity?>

    @Query("UPDATE knight_rank SET current_rank = :rank, achieved_at = :achievedAt, valour_at_achievement = :valour WHERE id = 1")
    suspend fun setRank(rank: KnightRank, achievedAt: Long, valour: Int): Int
}
