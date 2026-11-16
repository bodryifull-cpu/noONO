package com.noono.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.app.entity.DayEntity
import com.noono.app.data.app.entity.DiaryEntity
import com.noono.app.data.app.entity.RelapseEntity
import com.noono.app.data.app.entity.UrgeEntity
import com.noono.app.data.app.enums.DayStatus
import com.noono.app.data.app.repository.DayRepository
import com.noono.app.data.app.repository.DiaryRepository
import com.noono.app.data.app.repository.RelapseRepository
import com.noono.app.data.app.repository.UrgeRepository
import com.noono.app.data.app.repository.util.LocalDate
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/**
 * Состояние ячейки календаря.
 *
 * @property date «YYYY-MM-DD» (у пустых ячеек выравнивания — пустая строка);
 * @property status статус дня из БД; null — записи о дне нет (EMPTY);
 * @property hasUrge есть фиксации тяги, не отражённые в статусе;
 * @property hasDiary есть записи дневника.
 */
data class DayCell(
    val date: String = "",
    val dayOfMonth: Int? = null,
    val status: DayStatus? = null,
    val hasUrge: Boolean = false,
    val hasDiary: Boolean = false,
    val isToday: Boolean = false,
    val isFuture: Boolean = false,
)

data class CalendarUiState(
    val month: YearMonth = YearMonth.now(),
    val cells: List<DayCell> = emptyList(),
    /** Можно ли листнуть вперёд (нельзя смотреть в будущее). */
    val canGoNext: Boolean = false,
    val canGoPrev: Boolean = true,
)

/**
 * ViewModel календаря: месячная сетка с маркерами.
 *
 * Маркеры: 🟢 чистый · 🔴 ранение · 🟡 отражённая тяга · ⚪ запись дневника.
 * Навигация в будущее заблокирована; в прошлое — без ограничений (запросы
 * идут только по видимому месяцу).
 *
 * Безопасность: сетка собирается только из валидных строк дат формата
 * YYYY-MM-DD (генерируются через java.time, а не парсятся извне).
 */
@HiltViewModel
class CalendarViewModel @Inject constructor(
    dayRepository: DayRepository,
    relapseRepository: RelapseRepository,
    urgeRepository: UrgeRepository,
    diaryRepository: DiaryRepository,
) : ViewModel() {

    private val today: String = LocalDate.today()
    private val thisMonth: YearMonth = YearMonth.now()

    private val visibleMonth = MutableStateFlow(thisMonth)

    val uiState: StateFlow<CalendarUiState> = visibleMonth
        .flatMapLatest { month ->
            val startDate = month.atDay(1).toString()
            val endDate = month.atEndOfMonth().toString()
            val startEpoch = LocalDate.toEpochStartOfDay(startDate)
            val endEpoch = LocalDate.toEpochEndOfDay(endDate)

            combine(
                dayRepository.observeRange(startDate, endDate),
                relapseRepository.observeInRange(startEpoch, endEpoch),
                urgeRepository.observeInRange(startEpoch, endEpoch),
                diaryRepository.observeInRange(startEpoch, endEpoch),
            ) { days, relapses, urges, diary ->
                buildCells(month, days, relapses, urges, diary)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CalendarUiState(month = thisMonth, canGoNext = false),
        )

    fun nextMonth() {
        val next = visibleMonth.value.plusMonths(1)
        // В будущее не смотрим — защита от «предсказаний» и багов с часами.
        if (next <= thisMonth) visibleMonth.value = next
    }

    fun prevMonth() {
        visibleMonth.value = visibleMonth.value.minusMonths(1)
    }

    private fun buildCells(
        month: YearMonth,
        days: List<DayEntity>,
        relapses: List<RelapseEntity>,
        urges: List<UrgeEntity>,
        diary: List<DiaryEntity>,
    ): CalendarUiState {
        val daysByDate: Map<String, DayEntity> = days.associateBy { it.date }

        // Группировка событий по дню. fromEpoch даёт валидную строку даты —
        // сюда попадают только записи из БД, парсить нечего.
        val relapseDays: Set<String> = relapses.mapTo(HashSet()) { it.dayId }
        val urgeDays: Set<String> = urges.mapTo(HashSet()) { it.dayId }
        val diaryDays: Set<String> = diary.mapTo(HashSet()) { it.dayId }

        val cells = mutableListOf<DayCell>()
        // Пустые ячейки перед 1-м числом (недели начинаются с понедельника).
        val firstDayOffset = month.atDay(1).dayOfWeek.value - 1 // ISO: Пн=1..Вс=7
        repeat(firstDayOffset) { cells.add(DayCell()) }

        for (dayOfMonth in 1..month.lengthOfMonth()) {
            val date = month.atDay(dayOfMonth).toString()
            val entity = daysByDate[date]
            // Защитная нормализация: если срыв есть, а строка дня потерялась —
            // статус всё равно показываем как ранение (не опираемся на FK).
            val status = entity?.status
                ?: if (date in relapseDays) DayStatus.RELAPSE else null

            cells.add(
                DayCell(
                    date = date,
                    dayOfMonth = dayOfMonth,
                    status = status,
                    // Тягу показываем отдельной точкой, только если статус
                    // дня ещё не говорит об отражённой тяге (иначе дубль).
                    hasUrge = date in urgeDays && status != DayStatus.URGE_WON,
                    hasDiary = date in diaryDays,
                    isToday = date == today,
                    isFuture = date > today,
                )
            )
        }
        return CalendarUiState(
            month = month,
            cells = cells,
            canGoNext = month < thisMonth,
            canGoPrev = true,
        )
    }
}
