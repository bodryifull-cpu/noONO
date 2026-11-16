package com.noono.app.data.app.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Накопители — single-row таблица с агрегатами по всей истории пользователя.
 *
 * Принцип анти-стыда: ЭТИ ЧИСЛА НИКОГДА НЕ УМЕНЬШАЮТСЯ (кроме currentStreak
 * при срыве — но currentStreak и не считается «достижением», это просто метрика).
 *
 *  - [totalValour]         — накопленная Доблесть за всё время (НИКОГДА не обнуляется).
 *  - [totalCleanDays]      — всего чистых дней за историю (НИКОГДА не обнуляется).
 *  - [totalRelapses]       — всего срывов (для аналитики, не для стигмы).
 *  - [totalUrgesWon]       — успешно отражённых тяг.
 *  - [bestStreakDays]      — лучший стрик в истории (НИКОГДА не уменьшается).
 *  - [currentStreakStart]  — дата начала текущего стрика (YYYY-MM-DD, nullable).
 *                            Обнуляется при срыве. Используется для счётчика дней.
 *
 * Один-рядность обеспечивается через PRIMARY KEY = 1 (см. companion).
 */
@Entity(tableName = "valour_total")
data class ValourTotalEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = SINGLETON_ID,

    @ColumnInfo(name = "total_valour")
    val totalValour: Int = 0,

    @ColumnInfo(name = "total_clean_days")
    val totalCleanDays: Int = 0,

    @ColumnInfo(name = "total_relapses")
    val totalRelapses: Int = 0,

    @ColumnInfo(name = "total_urges_won")
    val totalUrgesWon: Int = 0,

    @ColumnInfo(name = "total_diary_entries")
    val totalDiaryEntries: Int = 0,

    @ColumnInfo(name = "best_streak_days")
    val bestStreakDays: Int = 0,

    /** «YYYY-MM-DD» начала текущего стрика, nullable. */
    @ColumnInfo(name = "current_streak_start")
    val currentStreakStart: String? = null,

    /** Дата последнего срыва, nullable (для Ордена Восставшего). */
    @ColumnInfo(name = "last_relapse_date")
    val lastRelapseDate: String? = null,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
