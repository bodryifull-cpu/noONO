package com.noono.app.ui.day

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Состояние карточки дня.
 *
 * @property invalidDate аргумент навигации не прошёл валидацию — показываем
 *           экран ошибки, ничего не пишем в БД.
 */
data class DayUiState(
    val invalidDate: Boolean = false,
    val date: String = "",
    val status: DayStatus = DayStatus.EMPTY,
    val mood: Int? = null,
    val relapses: List<RelapseEntity> = emptyList(),
    val urges: List<UrgeEntity> = emptyList(),
    val diary: List<DiaryEntity> = emptyList(),
    val isToday: Boolean = false,
    val isFuture: Boolean = false,
)

/**
 * ViewModel карточки дня: статус, настроение и события одного дня
 * + дозаполнение прошлого (чистый день, ранение, настроение).
 *
 * Безопасность: дата из аргументов навигации валидируется строго
 * ([LocalDate.isValid]); при невалидной дате все действия — no-op,
 * экран показывает состояние ошибки. Будущие дни недоступны для записи
 * (двойная защита: здесь + в DayRepository).
 */
@HiltViewModel
class DayViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val dayRepository: DayRepository,
    relapseRepository: RelapseRepository,
    urgeRepository: UrgeRepository,
    diaryRepository: DiaryRepository,
) : ViewModel() {

    private val date: String? = savedStateHandle.get<String>("date")
        ?.takeIf { LocalDate.isValid(it) }

    private val today: String = LocalDate.today()

    val uiState: StateFlow<DayUiState> = if (date == null) {
        MutableStateFlow(DayUiState(invalidDate = true))
    } else {
        combine(
            dayRepository.observeByDate(date),
            relapseRepository.observeForDay(date),
            urgeRepository.observeForDay(date),
            diaryRepository.observeForDay(date),
        ) { day, relapses, urges, diary ->
            DayUiState(
                invalidDate = false,
                date = date,
                status = day?.status ?: DayStatus.EMPTY,
                mood = day?.checkinMood,
                relapses = relapses,
                urges = urges,
                diary = diary,
                isToday = date == today,
                isFuture = date > today,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DayUiState(date = date, isFuture = date > today),
        )
    }

    /** Отметить прошедший день чистым (дозаполнение). Идемпотентно в репозитории. */
    fun markClean() {
        val d = date ?: return
        if (d > today) return
        viewModelScope.launch { dayRepository.markClean(d) }
    }

    /** Поставить/снять настроение дня (1..5, null — снять). */
    fun setMood(mood: Int?) {
        val d = date ?: return
        if (d > today) return
        val safeMood = mood?.coerceIn(1, 5)
        viewModelScope.launch { dayRepository.updateMood(d, safeMood) }
    }
}
