package com.noono.app.data.app.repository

import com.noono.app.data.app.dao.DayDao
import com.noono.app.data.app.entity.DayEntity
import com.noono.app.data.app.enums.DayStatus
import com.noono.app.data.app.repository.util.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Репозиторий для дней.
 *
 * Главные сценарии:
 *  - счётчик дней на главном экране (currentStreakDays из [valourRepository]);
 *  - календарь (observeRange);
 *  - пометка дня после срыва / SOS / утреннего чек-ина.
 */
@Singleton
class DayRepository @Inject constructor(
    private val dayDao: DayDao,
    private val valourRepository: ValourRepository,
) {

    /** Получить или создать запись дня (если её ещё нет — будет EMPTY). */
    suspend fun getOrCreate(date: String): DayEntity {
        return dayDao.getByDate(date) ?: DayEntity(date = date).also { dayDao.insertIgnore(it) }
    }

    suspend fun getByDate(date: String): DayEntity? = dayDao.getByDate(date)

    fun observeByDate(date: String): Flow<DayEntity?> = dayDao.observeByDate(date)

    fun observeRange(start: String, end: String): Flow<List<DayEntity>> =
        dayDao.observeRange(start, end)

    fun observeAll(): Flow<List<DayEntity>> = dayDao.observeAll()

    suspend fun loadRange(start: String, end: String): List<DayEntity> =
        dayDao.loadRange(start, end)

    suspend fun loadAll(): List<DayEntity> = dayDao.loadAll()

    /** Полное удаление истории дней (CASCADE сотрёт срывы/тяги/дневник/подвиги). */
    suspend fun deleteAllHistory(): Int = dayDao.deleteAll()

    /**
     * Пометить день как [CLEAN]. Используется утренним чек-ином или
     * автоматически в полночь (work manager в v1.0).
     *
     * ВАЖНО: статус меняется через UPDATE (не REPLACE) — иначе сработает
     * ON DELETE CASCADE и сотрёт все записи дня (подвиги, срывы, дневник).
     */
    suspend fun markClean(date: String) {
        if (date > LocalDate.today()) return // будущее не отмечаем (двойная защита под UI)
        val existing = getOrCreate(date)
        if (existing.status == DayStatus.RELAPSE) return // срыв не перезаписываем
        if (existing.status == DayStatus.CLEAN) return
        dayDao.updateStatus(date, DayStatus.CLEAN, System.currentTimeMillis())
        valourRepository.onCleanDayMarked(date)
    }

    /** Пометить день как срыв (вызывается из [RelapseRepository.insert]). */
    suspend fun markRelapse(date: String) {
        if (date > LocalDate.today()) return
        getOrCreate(date)
        dayDao.updateStatus(date, DayStatus.RELAPSE, System.currentTimeMillis())
        valourRepository.onRelapseMarked(date)
    }

    /** Пометить день как отражённую тягу. */
    suspend fun markUrgeWon(date: String) {
        if (date > LocalDate.today()) return
        val existing = getOrCreate(date)
        if (existing.status == DayStatus.RELAPSE) return
        dayDao.updateStatus(date, DayStatus.URGE_WON, System.currentTimeMillis())
        valourRepository.onUrgeWon(date)
    }

    suspend fun updateMood(date: String, mood: Int?) = dayDao.updateMood(date, mood)

    /**
     * Текущий стрик в днях (от даты [start] до сегодня, если в Days они все CLEAN/URGE_WON).
     *
     * Простая реализация: берём последнюю запись из valour_total.currentStreakStart
     * и считаем дни до today.
     */
    suspend fun currentStreakDays(today: String = LocalDate.today()): Int {
        val start = valourRepository.getStreakStartOrNull() ?: return 0
        if (start > today) return 0
        // daysBetween включительный: start == today → 1 день стрика.
        return LocalDate.daysBetween(start, today)
    }
}
