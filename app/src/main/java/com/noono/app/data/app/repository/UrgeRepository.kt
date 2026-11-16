package com.noono.app.data.app.repository

import com.noono.app.data.app.dao.UrgeDao
import com.noono.app.data.app.entity.UrgeEntity
import com.noono.app.data.app.repository.util.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Репозиторий для фиксаций тяги (SOS-таймер, urge surfing).
 *
 * Сценарии:
 *  - юзер нажал SOS → 10–20 мин guided → отметил «справился» или «сорвался»;
 *  - автоматически начисляется Доблесть (REPELLED_ASSAULT) если coped=true;
 *  - автоматически создаётся Relapse если coped=false.
 */
@Singleton
class UrgeRepository @Inject constructor(
    private val urgeDao: UrgeDao,
    private val dayRepository: DayRepository,
    private val valourRepository: ValourRepository,
    private val relapseRepository: RelapseRepository,
) {

    /**
     * Зафиксировать тягу.
     *
     * @param coped справился (true) или сорвался (false).
     */
    suspend fun record(
        datetime: Long,
        coped: Boolean,
        usedSos: Boolean = false,
        durationSeconds: Int? = null,
        triggerWord: String? = null,
    ): Long {
        val dayId = LocalDate.fromEpoch(datetime)
        // FK urges.day_id → days.date: день должен существовать до вставки.
        dayRepository.getOrCreate(dayId)
        val urge = UrgeEntity(
            datetime = datetime,
            dayId = dayId,
            coped = coped,
            usedSos = usedSos,
            durationSeconds = durationSeconds,
            triggerWord = triggerWord,
        )
        val id = urgeDao.insert(urge)

        if (coped) {
            // Подвиг «Отражённый натиск» + Доблесть
            valourRepository.onUrgeWon(dayId)
            dayRepository.markUrgeWon(dayId)
        } else {
            // Срыв → создаём Relapse без тегов и автоматически помечаем день
            // как RELAPSE. Пользователь потом может открыть карточку и дозаполнить.
            relapseRepository.insert(
                com.noono.app.data.app.entity.RelapseEntity(
                    datetime = datetime,
                    dayId = dayId,
                    tagsCsv = "sos_overflow",
                    urgeIntensity = 10,
                    freeText = "Тяга была зафиксирована через SOS, но удержаться не удалось.",
                )
            )
        }
        return id
    }

    fun observeAll(): Flow<List<UrgeEntity>> = urgeDao.observeAll()

    fun observeForDay(dayId: String): Flow<List<UrgeEntity>> = urgeDao.observeForDay(dayId)

    fun observeInRange(startEpoch: Long, endEpoch: Long): Flow<List<UrgeEntity>> =
        urgeDao.observeInRange(startEpoch, endEpoch)

    suspend fun countWon(): Int = urgeDao.countWon()

    suspend fun countWonSince(since: Long): Int = urgeDao.countWonSince(since)
}
