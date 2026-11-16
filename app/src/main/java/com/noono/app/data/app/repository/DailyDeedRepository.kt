package com.noono.app.data.app.repository

import com.noono.app.data.app.dao.DailyDeedDao
import com.noono.app.data.app.entity.DailyDeedEntity
import com.noono.app.data.app.enums.DailyDeedType
import com.noono.app.data.app.repository.util.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Репозиторий для ежедневных подвигов.
 *
 * Логика «выполнения» подвига:
 *  1. Получить или создать запись [DailyDeedEntity] для (date, type).
 *  2. Если уже completed — ничего не делаем (идемпотентно).
 *  3. Иначе — markCompleted + инкремент Доблести через [ValourRepository].
 *
 * Проверка условий (например, «не было ночного срыва после 22:00» для NIGHT_GUARD)
 * выполняется в отдельном модуле (см. DailyDeedRuleEngine в v1.0). Здесь —
 * только CRUD.
 */
@Singleton
class DailyDeedRepository @Inject constructor(
    private val dailyDeedDao: DailyDeedDao,
    private val valourRepository: ValourRepository,
    private val dayRepository: DayRepository,
) {

    /**
     * Отметить подвиг как выполненный. Идемпотентно: повторный вызов для уже
     * выполненного подвига — no-op.
     */
    suspend fun complete(date: String, type: DailyDeedType): Boolean {
        // FK daily_deeds.day_id → days.date: запись дня ОБЯЗАНА существовать,
        // иначе insert падает с SQLiteConstraintException (FOREIGN KEY).
        dayRepository.getOrCreate(date)

        // Пытаемся вставить — если UNIQUE конфликт, row уже был.
        val insertId = dailyDeedDao.insert(
            DailyDeedEntity(
                date = date,
                dayId = date,
                type = type,
                completed = false,
                valourAwarded = 0,
            )
        )
        // Если insertId == -1, значит запись уже была → просто достаём.
        val existing: DailyDeedEntity = if (insertId == -1L) {
            dailyDeedDao.getByDateAndType(date, type) ?: return false
        } else {
            DailyDeedEntity(
                id = insertId,
                date = date,
                dayId = date,
                type = type,
                completed = false,
                valourAwarded = 0,
            )
        }

        if (existing.completed) return false

        val now = System.currentTimeMillis()
        dailyDeedDao.markCompleted(date, type, now, type.valour)
        valourRepository.onDailyDeedCompleted(type)
        return true
    }

    /** Получить подвиги за дату. */
    fun observeForDate(date: String): Flow<List<DailyDeedEntity>> =
        dailyDeedDao.observeForDate(date)

    suspend fun loadForDate(date: String): List<DailyDeedEntity> =
        dailyDeedDao.loadForDate(date)

    /** Сколько подвигов выполнено сегодня. */
    suspend fun completedToday(): Int =
        dailyDeedDao.countCompletedOn(LocalDate.today())

    /** Суммарная Доблесть за сегодня (по выполненным подвигам). */
    fun observeValourToday(date: String = LocalDate.today()): Flow<Int> =
        dailyDeedDao.observeValourForDate(date).map { it ?: 0 }
}
