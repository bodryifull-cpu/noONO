package com.noono.app.data.app.repository

import com.noono.app.data.app.dao.DiaryDao
import com.noono.app.data.app.entity.DiaryEntity
import com.noono.app.data.app.enums.DailyDeedType
import com.noono.app.data.app.repository.util.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Репозиторий для записей дневника.
 *
 * Подвиг PEN_CONFESSION (+15 Доблести) начисляется при создании записи.
 * В v1.0 сюда добавится rule-based авто-тегирование (см. README).
 */
@Singleton
class DiaryRepository @Inject constructor(
    private val diaryDao: DiaryDao,
    private val valourRepository: ValourRepository,
    private val dayRepository: DayRepository,
    private val dailyDeedRepository: DailyDeedRepository,
) {

    suspend fun insert(entry: DiaryEntity): Long {
        // FK diary_entries.day_id → days.date: день должен существовать до вставки.
        dayRepository.getOrCreate(entry.dayId)
        val id = diaryDao.insert(entry)
        valourRepository.onDiaryEntryAdded()
        // Исповедь пером (+15): подвиг начисляется за сам факт записи.
        // complete() идемпотентен — за день начислится один раз.
        dailyDeedRepository.complete(entry.dayId, DailyDeedType.PEN_CONFESSION)
        return id
    }

    suspend fun update(entry: DiaryEntity) = diaryDao.update(entry)

    suspend fun delete(entry: DiaryEntity) {
        diaryDao.delete(entry)
        // НЕ декрементируем total_diary_entries — это может привести к «отрицательной»
        // истории. Если нужно — добавим отдельный счётчик «удалено» в v1.0.
    }

    suspend fun getById(id: Long): DiaryEntity? = diaryDao.getById(id)

    fun observeAll(): Flow<List<DiaryEntity>> = diaryDao.observeAll()

    suspend fun loadAll(): List<DiaryEntity> = diaryDao.loadAll()

    fun observeRecent(limit: Int): Flow<List<DiaryEntity>> = diaryDao.observeRecent(limit)

    fun observeForDay(dayId: String): Flow<List<DiaryEntity>> = diaryDao.observeForDay(dayId)

    fun observeInRange(startEpoch: Long, endEpoch: Long): Flow<List<DiaryEntity>> =
        diaryDao.observeInRange(startEpoch, endEpoch)

    /** Поиск по подстроке (для MVP-1 LIKE, в v1.0 переедем на FTS). */
    suspend fun search(query: String): List<DiaryEntity> = diaryDao.search(query)

    suspend fun totalCount(): Int = diaryDao.totalCount()

    suspend fun countSince(since: Long): Int = diaryDao.countSince(since)

    /** Удобный конструктор: создать запись с автоматическим днём по timestamp. */
    suspend fun newEntry(
        text: String,
        mood: Int? = null,
        autoTagsCsv: String? = null,
        userTagsCsv: String? = null,
        relatedRelapseId: Long? = null,
        relatedUrgeId: Long? = null,
        datetime: Long = System.currentTimeMillis(),
    ): Long = insert(
        DiaryEntity(
            datetime = datetime,
            dayId = LocalDate.fromEpoch(datetime),
            text = text,
            mood = mood,
            autoTagsCsv = autoTagsCsv,
            userTagsCsv = userTagsCsv,
            relatedRelapseId = relatedRelapseId,
            relatedUrgeId = relatedUrgeId,
        )
    )
}
