package com.noono.app.data.blocker

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO для блокировщика. Только локальные операции, никаких сетевых вызовов.
 *
 * По соглашению предметной области:
 *  - BlockRuleEntity вставляется/обновляется пачкой при загрузке из assets.
 *  - AccessAttemptEntity вставляется на каждый DNS-запрос из VPN-сервиса,
 *    поэтому insert() — не suspend (Room сам делает это в фоне).
 */
@Dao
interface BlockerDao {

    // -- BlockRuleEntity ------------------------------------------------------

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRules(rules: List<BlockRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: BlockRuleEntity): Long

    @androidx.room.Delete
    suspend fun deleteRule(rule: BlockRuleEntity)

    @Query("SELECT * FROM block_rules WHERE enabled = 1")
    suspend fun loadActiveRules(): List<BlockRuleEntity>

    @Query("SELECT * FROM block_rules WHERE source != 'ASSET' ORDER BY created_at DESC")
    fun observeUserRules(): Flow<List<BlockRuleEntity>>

    @Query("SELECT * FROM block_rules WHERE source != 'ASSET'")
    suspend fun loadUserRules(): List<BlockRuleEntity>

    @Query("DELETE FROM block_rules WHERE source = :source")
    suspend fun deleteBySource(source: BlockRuleEntity.Source)

    @Query("SELECT COUNT(*) FROM block_rules WHERE enabled = 1")
    fun observeActiveRuleCount(): Flow<Int>

    // -- AccessAttemptEntity --------------------------------------------------

    /**
     * Вставка попытки. Синхронная — Room сам сериализует на writer-потоке.
     * VPN-сервис дёргает это тысячи раз в минуту, suspend тут лишний.
     */
    @Insert
    fun insertAttempt(attempt: AccessAttemptEntity): Long

    @Query("DELETE FROM access_attempts WHERE timestamp < :olderThan")
    suspend fun purgeOlderThan(olderThan: Long)

    @Query("SELECT * FROM access_attempts ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<AccessAttemptEntity>>
}
