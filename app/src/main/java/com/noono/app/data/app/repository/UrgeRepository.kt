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
/**
 * Результат фиксации тяги через [UrgeRepository.record].
 *
 * @property urgeId id записи тяги (всегда).
 * @property relapseId id созданной карточки срыва — только если не справился
 *           (дозаполнение КПТ открывается по нему).
 */
data class UrgeRecord(val urgeId: Long, val relapseId: Long? = null)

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
     * @return id записи тяги и (если был срыв) id созданной карточки срыва —
     *         UI открывает её в режиме дозаполнения (КПТ).
     */
    suspend fun record(
        datetime: Long,
        coped: Boolean,
        usedSos: Boolean = false,
        durationSeconds: Int? = null,
        triggerWord: String? = null,
    ): UrgeRecord {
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

        return if (coped) {
            // Подвиг «Отражённый натиск» + Доблесть
            valourRepository.onUrgeWon(dayId)
            dayRepository.markUrgeWon(dayId)
            UrgeRecord(urgeId = id)
        } else {
            // Срыв → создаём Relapse без тегов и автоматически помечаем день
            // как RELAPSE. Пользователь потом может открыть карточку и дозаполнить.
            val relapseId = relapseRepository.insert(
                com.noono.app.data.app.entity.RelapseEntity(
                    datetime = datetime,
                    dayId = dayId,
                    tagsCsv = "sos_overflow",
                    urgeIntensity = 10,
                    freeText = "Тяга была зафиксирована через SOS, но удержаться не удалось.",
                )
            )
            UrgeRecord(urgeId = id, relapseId = relapseId)
        }
    }

    fun observeAll(): Flow<List<UrgeEntity>> = urgeDao.observeAll()

    fun observeForDay(dayId: String): Flow<List<UrgeEntity>> = urgeDao.observeForDay(dayId)

    fun observeInRange(startEpoch: Long, endEpoch: Long): Flow<List<UrgeEntity>> =
        urgeDao.observeInRange(startEpoch, endEpoch)

    suspend fun countWon(): Int = urgeDao.countWon()

    suspend fun loadAll(): List<UrgeEntity> = urgeDao.loadAll()

    suspend fun countWonSince(since: Long): Int = urgeDao.countWonSince(since)
}
