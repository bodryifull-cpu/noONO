package com.noono.app.ui.relapse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.app.entity.RelapseEntity
import com.noono.app.data.app.repository.RelapseRepository
import com.noono.app.data.app.repository.util.LocalDate
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel карточки срыва (КПТ ABC-дневник).
 *
 * Два режима:
 *  - НОВЫЙ срыв (без аргумента relapseId): честное признание с Home.
 *    Сохранение идёт через [RelapseRepository.insert] — день помечается
 *    RELAPSE, стрик обнуляется, Доблесть и ордена НЕ трогаются (анти-стыд).
 *  - ДОЗАПОЛНЕНИЕ (relapseId задан): сюда попадаем из SOS после «не удержался»,
 *    когда UrgeRepository уже создал срыв-заглушку. Сохранение идёт через
 *    update — день уже помечен, повторно не трогаем.
 *
 * Философия ввода: ≤60 секунд. Данные, а не исповедь.
 */
@HiltViewModel
class RelapseViewModel @Inject constructor(
    private val relapseRepository: RelapseRepository,
    private val dailyDeedRepository: com.noono.app.data.app.repository.DailyDeedRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** id срыва-заглушки при дозаполнении из SOS; null — новая карточка. */
    private val existingRelapseId: Long? = savedStateHandle.get<String>("relapseId")
        ?.toLongOrNull()
        ?.takeIf { it > 0 }

    /**
     * Дата дозаполнения из карточки дня («YYYY-MM-DD»). Срыв фиксируется
     * в полдень этого дня — точное время давнего ранения неизвестно,
     * а полдень гарантированно не пересечёт границу дня ни в одном TZ
     * при любом сдвге utcOffset ±14ч.
     */
    private val backfillDate: String? = savedStateHandle.get<String>("date")
        ?.takeIf { LocalDate.isValid(it) }

    /** Режим дозаполнения (из SOS) вместо создания нового срыва. */
    val isEditMode: Boolean = existingRelapseId != null

    private val initialDatetime: Long =
        LocalDate.noonEpochOrNull(backfillDate ?: "") ?: System.currentTimeMillis()

    data class RelapseUiState(
        val loading: Boolean = false,
        val datetime: Long = 0,
        val tags: Set<String> = emptySet(),
        val moodBefore: Int? = null,
        val moodAfter: Int? = null,
        /** Сила тяги 1..10; заполнена всегда (по умолчанию середина шкалы). */
        val urgeIntensity: Int = 5,
        val freeText: String = "",
        val saving: Boolean = false,
        val saved: Boolean = false,
    ) {
        /** Можно сохранять, если есть хоть какие-то данные (тег или текст). */
        val canSave: Boolean
            get() = tags.isNotEmpty() || freeText.isNotBlank()
    }

    private val _uiState = MutableStateFlow(
        RelapseUiState(
            loading = existingRelapseId != null,
            datetime = initialDatetime,
        ),
    )
    val uiState: StateFlow<RelapseUiState> = _uiState.asStateFlow()

    init {
        loadExisting()
    }

    private fun loadExisting() {
        val id = existingRelapseId ?: return
        viewModelScope.launch {
            val existing = relapseRepository.getById(id) ?: run {
                // Заглушка не найдена (не должно случаться) — работаем как с новой.
                _uiState.value = _uiState.value.copy(loading = false)
                return@launch
            }
            _uiState.value = _uiState.value.copy(
                loading = false,
                datetime = existing.datetime,
                tags = existing.tagsCsv
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .toSet(),
                moodBefore = existing.moodBefore,
                moodAfter = existing.moodAfter,
                urgeIntensity = existing.urgeIntensity ?: 5,
                freeText = existing.freeText.orEmpty(),
            )
        }
    }

    fun toggleTag(tag: String) {
        val normalized = tag.trim().lowercase()
        if (normalized.isBlank()) return
        _uiState.value = _uiState.value.let { s ->
            s.copy(tags = if (normalized in s.tags) s.tags - normalized else s.tags + normalized)
        }
    }

    fun setMoodBefore(value: Int?) = run { _uiState.value = _uiState.value.copy(moodBefore = value) }

    fun setMoodAfter(value: Int?) = run { _uiState.value = _uiState.value.copy(moodAfter = value) }

    fun setUrgeIntensity(value: Int) = run {
        _uiState.value = _uiState.value.copy(urgeIntensity = value.coerceIn(1, 10))
    }

    fun setFreeText(text: String) = run { _uiState.value = _uiState.value.copy(freeText = text) }

    /**
     * Сохранить карточку. Идемпотентно: повторные вызовы до завершения игнорируются.
     *
     * Новый срыв вставляется с datetime «сейчас»; при дозаполнении дата/время
     * исходного срыва сохраняются (это момент боя, а не момент заполнения).
     */
    fun save() {
        val s = _uiState.value
        if (s.saving || s.saved || !s.canSave) return
        _uiState.value = s.copy(saving = true)
        viewModelScope.launch {
            val tagsCsv = s.tags.joinToString(",")
            val id = existingRelapseId
            if (id != null) {
                val existing = relapseRepository.getById(id)
                if (existing != null) {
                    relapseRepository.update(
                        existing.copy(
                            tagsCsv = tagsCsv,
                            moodBefore = s.moodBefore,
                            moodAfter = s.moodAfter,
                            urgeIntensity = s.urgeIntensity,
                            freeText = s.freeText.ifBlank { null },
                        )
                    )
                }
            } else {
                relapseRepository.insert(
                    RelapseEntity(
                        datetime = s.datetime,
                        dayId = backfillDate ?: LocalDate.fromEpoch(s.datetime),
                        tagsCsv = tagsCsv,
                        moodBefore = s.moodBefore,
                        moodAfter = s.moodAfter,
                        urgeIntensity = s.urgeIntensity,
                        freeText = s.freeText.ifBlank { null },
                    )
                )
            }
            _uiState.value = _uiState.value.copy(saving = false, saved = true)
            // Дозор разума (+20): разбор срыва по ABC — патрулирование
            // триггеров. Идемпотентно (UNIQUE(date, type)).
            val doneDay = backfillDate ?: LocalDate.fromEpoch(s.datetime)
            dailyDeedRepository.complete(doneDay, com.noono.app.data.app.enums.DailyDeedType.MIND_PATROL)
        }
    }
}
