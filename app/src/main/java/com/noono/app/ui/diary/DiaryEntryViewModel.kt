package com.noono.app.ui.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.app.repository.DiaryRepository
import com.noono.app.data.app.rules.TriggerDictionary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel новой записи дневника.
 *
 * Исповедь пером (+15 Доблести) начисляется в DiaryRepository.insert —
 * идемпотентно, за день один раз.
 */
@HiltViewModel
class DiaryEntryViewModel @Inject constructor(
    private val diaryRepository: DiaryRepository,
) : ViewModel() {

    data class DiaryEntryUiState(
        val text: String = "",
        val mood: Int? = null,
        val tags: Set<String> = emptySet(),
        val saving: Boolean = false,
        val saved: Boolean = false,
    ) {
        val canSave: Boolean get() = text.isNotBlank()
        /** Авто-теги по словарю (preview до сохранения). */
        val autoTags: List<String>
            get() = TriggerDictionary.tagsFor(text)
    }

    private val _uiState = MutableStateFlow(DiaryEntryUiState())
    val uiState: StateFlow<DiaryEntryUiState> = _uiState.asStateFlow()

    fun setText(value: String) {
        _uiState.value = _uiState.value.copy(text = value.take(2_000))
    }

    fun setMood(value: Int?) {
        _uiState.value = _uiState.value.copy(mood = value?.coerceIn(1, 5))
    }

    fun toggleTag(tag: String) {
        val normalized = tag.trim().lowercase().take(24)
        if (normalized.isBlank()) return
        _uiState.value = _uiState.value.let { s ->
            s.copy(tags = if (normalized in s.tags) s.tags - normalized else s.tags + normalized)
        }
    }

    fun save() {
        val s = _uiState.value
        if (s.saving || s.saved || !s.canSave) return
        _uiState.value = s.copy(saving = true)
        viewModelScope.launch {
            diaryRepository.newEntry(
                text = s.text.trim(),
                mood = s.mood,
                autoTagsCsv = s.autoTags.take(5).takeIf { it.isNotEmpty() }?.joinToString(","),
                userTagsCsv = s.tags.takeIf { it.isNotEmpty() }?.joinToString(","),
            )
            _uiState.value = _uiState.value.copy(saving = false, saved = true)
        }
    }
}
