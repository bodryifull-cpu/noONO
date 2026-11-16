package com.noono.app.data.app.export

import com.noono.app.data.app.repository.DayRepository
import com.noono.app.data.app.repository.DiaryRepository
import com.noono.app.data.app.repository.KnightRankRepository
import com.noono.app.data.app.repository.OrderRepository
import com.noono.app.data.app.repository.RelapseRepository
import com.noono.app.data.app.repository.SettingsRepository
import com.noono.app.data.app.repository.UrgeRepository
import com.noono.app.data.app.repository.ValourRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Экспорт всех пользовательских данных в JSON и полное их удаление.
 *
 * PRIVACY: экспорт — только по явному действию пользователя и только в
 * локально выбранное им место (Storage Access Framework). В JSON НЕ попадают
 * PIN-хэши, соли, Keystore-обёртки и any секреты — только трекер-данные.
 *
 * Удаление стирает дни (срывы/тяги/дневник/подвиги — по FK CASCADE), ордена,
 * накопители и ранг. PIN и настройки сохраняются — иначе пользователь
 * заблокирует себя из приложения.
 */
@Singleton
class DataPortabilityRepository @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val dayRepository: DayRepository,
    private val relapseRepository: RelapseRepository,
    private val urgeRepository: UrgeRepository,
    private val diaryRepository: DiaryRepository,
    private val orderRepository: OrderRepository,
    private val valourRepository: ValourRepository,
    private val knightRankRepository: KnightRankRepository,
) {

    @Serializable
    private data class ExportDto(
        val exportedAt: Long,
        val app: String = "noONO",
        val startDate: String? = null,
        val totalValour: Int,
        val totalCleanDays: Int,
        val totalRelapses: Int,
        val totalUrgesWon: Int,
        val bestStreakDays: Int,
        val knightRank: String,
        val days: List<DayDto>,
        val relapses: List<RelapseDto>,
        val urges: List<UrgeDto>,
        val diaryEntries: List<DiaryDto>,
        val orders: List<OrderDto>,
    )

    @Serializable
    private data class DayDto(val date: String, val status: String, val checkinMood: Int?)

    @Serializable
    private data class RelapseDto(
        val datetime: Long,
        val tagsCsv: String,
        val moodBefore: Int?,
        val moodAfter: Int?,
        val urgeIntensity: Int?,
        val freeText: String?,
    )

    @Serializable
    private data class UrgeDto(val datetime: Long, val coped: Boolean, val durationSeconds: Int?)

    @Serializable
    private data class DiaryDto(val datetime: Long, val text: String, val mood: Int?)

    @Serializable
    private data class OrderDto(val type: String, val tier: String, val awardedAt: Long)

    private val json = Json { prettyPrint = true; encodeDefaults = true }

    /** Собрать полный JSON дамп (БЕЗ секретов). Операция чтения — идемпотентна. */
    suspend fun exportJson(): String {
        val settings = settingsRepository.get()
        val valour = valourRepository.get()
        val rank = knightRankRepository.get()
        val days = dayRepository.loadAll()
        val relapses = relapseRepository.loadAll()
        val urges = urgeRepository.loadAll()
        val diary = diaryRepository.loadAll()

        val dto = ExportDto(
            exportedAt = System.currentTimeMillis(),
            startDate = settings.startDate,
            totalValour = valour.totalValour,
            totalCleanDays = valour.totalCleanDays,
            totalRelapses = valour.totalRelapses,
            totalUrgesWon = valour.totalUrgesWon,
            bestStreakDays = valour.bestStreakDays,
            knightRank = rank.currentRank.name,
            days = days.map { DayDto(it.date, it.status.name, it.checkinMood) },
            relapses = relapses.map {
                RelapseDto(it.datetime, it.tagsCsv, it.moodBefore, it.moodAfter, it.urgeIntensity, it.freeText)
            },
            urges = urges.map { UrgeDto(it.datetime, it.coped, it.durationSeconds) },
            diaryEntries = diary.map { DiaryDto(it.datetime, it.text, it.mood) },
            orders = orderRepository.loadAll().map { OrderDto(it.type.name, it.tier.name, it.awardedAt) },
        )
        return json.encodeToString(ExportDto.serializer(), dto)
    }

    /**
     * Стереть весь прогресс. НЕ трогает: PIN, настройки, блэклист VPN,
     * согласие. Возвращает количество удалённых дней (информация для UI).
     */
    suspend fun deleteAllProgress(): Int {
        val removedDays = dayRepository.deleteAllHistory()
        orderRepository.deleteAll()
        // Накопители и ранг — get-or-create пересоздаст single-row при
        // следующем обращении, поэтому просто сбрасываем значения.
        valourRepository.resetAll()
        knightRankRepository.setRank(
            com.noono.app.data.app.enums.KnightRank.NEWCOMER,
            valourAtAchievement = 0,
        )
        return removedDays
    }
}
