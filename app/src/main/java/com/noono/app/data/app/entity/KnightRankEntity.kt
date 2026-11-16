package com.noono.app.data.app.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.noono.app.data.app.enums.KnightRank

/**
 * Текущий ранг рыцаря (single-row).
 *
 * Анти-стыд: ранг НЕ понижается при срыве. Если пользователь накопил 2500 Доблести
 * (ранг Рыцарь), потом сорвался — он остаётся Рыцарем. Срыв ранит, но не разжалует.
 *
 * Переходы:
 *  - вперёд: при достижении minValour следующего ранга (см. [KnightRank.next]).
 *  - назад: только если пользователь вручную сбросил весь прогресс
 *           (через «полное удаление» в настройках).
 *
 * История повышений хранится в ленте вручений в [OrderEntity] (там же, где
 * и ордена — для UI «Зал Славы»).
 */
@Entity(tableName = "knight_rank")
data class KnightRankEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = SINGLETON_ID,

    @ColumnInfo(name = "current_rank")
    val currentRank: KnightRank = KnightRank.NEWCOMER,

    @ColumnInfo(name = "achieved_at")
    val achievedAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "valour_at_achievement")
    val valourAtAchievement: Int = 0,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
