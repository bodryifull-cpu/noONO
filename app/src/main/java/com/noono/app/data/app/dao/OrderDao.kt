package com.noono.app.data.app.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.noono.app.data.app.entity.OrderEntity
import com.noono.app.data.app.enums.OrderTier
import com.noono.app.data.app.enums.OrderType
import kotlinx.coroutines.flow.Flow

/**
 * DAO для орденов.
 *
 * UNIQUE(type, tier) гарантируется индексом в [OrderEntity] — на одну комбинацию
 * (тип ордена, тир) — ровно одна запись. Повторное insert с тем же (type, tier)
 * проигнорируется (IGNORE) — это сознательно: повторно тот же тир того же ордена
 * не выдаётся.
 */
@Dao
interface OrderDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(order: OrderEntity): Long

    @Query("SELECT * FROM orders WHERE retained = 1 ORDER BY awarded_at DESC")
    fun observeCollection(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE retained = 1 ORDER BY awarded_at DESC")
    suspend fun loadCollection(): List<OrderEntity>

    @Query("SELECT * FROM orders ORDER BY awarded_at DESC")
    suspend fun loadAll(): List<OrderEntity>

    @Query("SELECT * FROM orders ORDER BY awarded_at DESC")
    fun observeAll(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE type = :type AND tier = :tier LIMIT 1")
    suspend fun findByTypeAndTier(type: OrderType, tier: OrderTier): OrderEntity?

    @Query("SELECT COUNT(*) FROM orders WHERE type = :type AND retained = 1")
    suspend fun countByType(type: OrderType): Int

    @Query("SELECT MAX(tier) FROM orders WHERE type = :type AND retained = 1")
    suspend fun highestTierForType(type: OrderType): OrderTier?

    /** Лента вручений (для UI «Зал Славы»). */
    @Query("SELECT * FROM orders WHERE awarded_at <= :beforeEpoch ORDER BY awarded_at DESC LIMIT :limit")
    suspend fun loadRecentAwards(beforeEpoch: Long, limit: Int): List<OrderEntity>

    /** Полное удаление коллекции (функция «стереть всё» в настройках). */
    @Query("DELETE FROM orders")
    suspend fun deleteAll(): Int
}
