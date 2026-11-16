package com.noono.app.data.app.repository

import com.noono.app.data.app.dao.KnightRankDao
import com.noono.app.data.app.entity.KnightRankEntity
import com.noono.app.data.app.enums.KnightRank
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Репозиторий для текущего ранга рыцаря.
 *
 * Повышение ранга вызывается из [ValourRepository.onDailyDeedCompleted] и
 * [ValourRepository.onUrgeWon] — то есть при любом событии, увеличивающем
 * Доблесть. Если накопленная Доблесть пересекла порог нового ранга — ранг
 * повышается. Понижения НЕ происходит.
 */
@Singleton
class KnightRankRepository @Inject constructor(
    private val knightRankDao: KnightRankDao,
    private val valourRepository: ValourRepository,
) {

    fun observe(): Flow<KnightRankEntity?> = knightRankDao.observe()

    /** get-or-create: если single-row отсутствует — создаём. */
    suspend fun get(): KnightRankEntity =
        knightRankDao.get() ?: KnightRankEntity().also { knightRankDao.upsert(it) }

    /**
     * Пересчитать ранг по текущей Доблести и обновить, если он повысился.
     * Вызывать ПОСЛЕ любого события, увеличивающего Доблесть.
     */
    suspend fun reevaluateAfterValourChange() {
        val totalValour = valourRepository.get().totalValour
        val currentEntity = get()
        val newRank = KnightRank.forValour(totalValour)

        if (newRank.minValour > currentEntity.currentRank.minValour) {
            // Повышение!
            knightRankDao.setRank(
                rank = newRank,
                achievedAt = System.currentTimeMillis(),
                valour = totalValour,
            )
        }
    }

    /** Ручное повышение (для тестов / спецсценариев). */
    suspend fun setRank(rank: KnightRank, valourAtAchievement: Int) {
        knightRankDao.setRank(rank, System.currentTimeMillis(), valourAtAchievement)
    }
}
