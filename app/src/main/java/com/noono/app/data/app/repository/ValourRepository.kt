package com.noono.app.data.app.repository

import com.noono.app.data.app.dao.ValourDao
import com.noono.app.data.app.entity.ValourTotalEntity
import com.noono.app.data.app.enums.DailyDeedType
import com.noono.app.data.app.repository.util.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Репозиторий для накопителей (valour_total, single-row).
 *
 * Гарантии:
 *  - [totalValour], [totalCleanDays], [bestStreakDays], [totalUrgesWon] —
 *    монотонно НЕУБЫВАЮЩИЕ (анти-стыд). Срыв не отбирает Доблесть.
 *  - [currentStreakStart] обнуляется при срыве; это просто метрика, не достижение.
 *  - [totalRelapses] — счётчик для аналитики, не для стигмы.
 *
 * Все мутации идут через атомарные SQL-UPDATE (см. ValourDao), чтобы избежать
 * race condition при параллельных операциях (несколько экранов, WorkManager).
 */
@Singleton
class ValourRepository @Inject constructor(
    private val valourDao: ValourDao,
) {

    fun observe(): Flow<ValourTotalEntity?> = valourDao.observe()

    /** get-or-create: если single-row отсутствует — создаём (UPDATE'ы DAO молча no-op на пустой таблице). */
    suspend fun get(): ValourTotalEntity =
        valourDao.get() ?: ValourTotalEntity().also { valourDao.upsert(it) }

    suspend fun getStreakStartOrNull(): String? = valourDao.get()?.currentStreakStart

    // --- События -------------------------------------------------------------

    /** Юзер отметил утренний чек-ин / день признан чистым. */
    suspend fun onCleanDayMarked(date: String) {
        val existing = valourDao.get() ?: ValourTotalEntity()
        val previousStart = existing.currentStreakStart
        val today = LocalDate.today()

        if (previousStart == null && date >= today) {
            // Начинаем новый стрик. Дозаполнение ПРОШЛОГО чистого дня
            // стрик не начинает — иначе счётчик на главном «дорисует» дни
            // между той датой и сегодня, в которых юзер не отмечался.
            valourDao.setCurrentStreakStart(date)
        }
        // Если стрик уже шёл — start не меняется.

        valourDao.incrementCleanDays()
        // Текущий стрик (в днях) для возможного обновления best.
        // daysBetween включительный: start == date → 1.
        val newStreak = run {
            val start = previousStart ?: date
            LocalDate.daysBetween(start, date)
        }
        // Отрицательный результат (дата раньше start) best не портит:
        // MAX(best, streak) в DAO отсекает.
        valourDao.updateBestStreakIfHigher(newStreak)
    }

    /** Юзер отметил отражённую тягу (SOS справился). */
    suspend fun onUrgeWon(date: String) {
        valourDao.incrementUrgesWon()
        // Доблесть за REPELLED_ASSAULT подвиг — отдельно, через DailyDeedRepository.
        // Здесь — только счётчик.
    }

    /**
     * Юзер зафиксировал срыв.
     *
     * Стрик обнуляется ТОЛЬКО если срыв попадает в него (дата срыва не раньше
     * начала стрика). Дозаполнение давней истории действующий стрик не роняет.
     * Доблесть и bestStreak НЕ трогаем (анти-стыд).
     */
    suspend fun onRelapseMarked(date: String) {
        val existing = valourDao.get() ?: ValourTotalEntity()
        val streakStart = existing.currentStreakStart

        valourDao.incrementRelapses(date)
        if (streakStart == null || date >= streakStart) {
            valourDao.resetCurrentStreak()
        }
        // totalRelapses нужен для анти-стигмы-логики Ордена Восставшего —
        // он считается «после первого срыва, юзер вернулся к 7 чистым».
    }

    /** Юзер создал запись в дневнике. */
    suspend fun onDiaryEntryAdded() {
        valourDao.incrementDiaryEntries()
    }

    /** Юзер выполнил ежедневный подвиг. */
    suspend fun onDailyDeedCompleted(type: DailyDeedType) {
        valourDao.addValour(type.valour)
    }

    // --- Сброс (только для «полное удаление прогресса») -----------------------

    suspend fun resetAll() {
        valourDao.reset()
    }
}
