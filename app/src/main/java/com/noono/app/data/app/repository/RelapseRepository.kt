package com.noono.app.data.app.repository

import com.noono.app.data.app.dao.TriggerCount
import com.noono.app.data.app.entity.RelapseEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Репозиторий для карточек срыва.
 *
 * Инкапсулирует:
 *  - CRUD по срывам;
 *  - автоматическое обновление статуса дня (через [DayRepository]);
 *  - аналитику триггеров (частотный анализ CSV-тегов).
 */
@Singleton
class RelapseRepository @Inject constructor(
    private val relapseDao: com.noono.app.data.app.dao.RelapseDao,
    private val dayRepository: DayRepository,
) {

    suspend fun insert(relapse: RelapseEntity): Long {
        // Срыв нельзя зафиксировать «в будущее» (испорченные часы/баг UI).
        if (relapse.dayId > com.noono.app.data.app.repository.util.LocalDate.today()) return -1
        // FK relapses.day_id → days.date: день должен существовать до вставки.
        dayRepository.getOrCreate(relapse.dayId)
        val id = relapseDao.insert(relapse)
        // Помечаем день как RELAPSE.
        dayRepository.markRelapse(relapse.dayId)
        return id
    }

    suspend fun update(relapse: RelapseEntity) = relapseDao.update(relapse)

    suspend fun delete(relapse: RelapseEntity) {
        relapseDao.delete(relapse)
        // Не «разотмечаем» день — даже если удалили срыв, день остаётся в истории
        // как минимум EMPTY (если других событий нет). UI сам решит, как показать.
    }

    suspend fun getById(id: Long): RelapseEntity? = relapseDao.getById(id)

    fun observeAll(): Flow<List<RelapseEntity>> = relapseDao.observeAll()

    fun observeRecent(limit: Int): Flow<List<RelapseEntity>> = relapseDao.observeRecent(limit)

    suspend fun loadRecent(limit: Int): List<RelapseEntity> = relapseDao.loadRecent(limit)

    suspend fun loadAll(): List<RelapseEntity> = relapseDao.loadAll()

    fun observeInRange(startEpoch: Long, endEpoch: Long): Flow<List<RelapseEntity>> =
        relapseDao.observeInRange(startEpoch, endEpoch)

    fun observeForDay(dayId: String): Flow<List<RelapseEntity>> =
        relapseDao.observeForDay(dayId)

    /**
     * Топ-N тегов-триггеров за период (в днях).
     *
     * Алгоритм:
     *  1. Достаём все tags_csv за период.
     *  2. Разбиваем CSV на отдельные теги.
     *  3. Нормализуем (trim, lowercase).
     *  4. Считаем частоту, сортируем по убыванию.
     */
    suspend fun topTriggers(startEpoch: Long, endEpoch: Long, topN: Int = 10): List<TriggerCount> {
        val allCsv = relapseDao.loadTagsInRange(startEpoch, endEpoch)
        return aggregateTriggerTags(allCsv, topN)
    }

    /** Всего срывов за всё время. */
    suspend fun totalCount(): Int = relapseDao.totalCount()

    /** Срывов с момента [since]. */
    suspend fun countSince(since: Long): Int = relapseDao.countSince(since)

    companion object {
        /**
         * Чистая функция агрегации тегов. Вынесена отдельно для удобства тестирования
         * и для переиспользования в других местах (например, в UI предпросмотра).
         *
         * @param csvList список CSV-строк (по одной на срыв)
         * @param topN максимальное количество возвращаемых тегов
         */
        fun aggregateTriggerTags(csvList: List<String>, topN: Int = 10): List<TriggerCount> {
            val counts = HashMap<String, Int>()
            for (csv in csvList) {
                csv.split(',')
                    .map { it.trim().lowercase() }
                    .filter { it.isNotBlank() }
                    .forEach { tag -> counts[tag] = (counts[tag] ?: 0) + 1 }
            }
            return counts.entries
                .sortedByDescending { it.value }
                .take(topN)
                .map { (tag, count) -> TriggerCount(tag, count) }
        }
    }
}
