package com.noono.app.ui.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.app.entity.DiaryEntity
import com.noono.app.data.app.repository.DiaryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Состояние дневника: лента + поисковый запрос.
 */
data class DiaryUiState(
    val query: String = "",
    val entries: List<DiaryEntity> = emptyList(),
)

/**
 * ViewModel дневника: лента записей + локальный поиск (LIKE, без сети).
 *
 * Безопасность: запрос обрезается до 100 символов и trim'ится — защита от
 * перегруза SQL-LIKE и UI; спецсимволы LIKE (% _) в MVP допустимы
 * (это wildcard-поиск, а не инъекция — Room использует bind-параметры).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DiaryViewModel @Inject constructor(
    private val diaryRepository: DiaryRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<DiaryUiState> = query
        .flatMapLatest { q ->
            if (q.isBlank()) {
                diaryRepository.observeRecent(300)
            } else {
                flow { emit(diaryRepository.search(q)) }
            }
        }
        .map { entries -> DiaryUiState(query = query.value, entries = entries) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DiaryUiState(),
        )

    fun setQuery(value: String) {
        query.value = value.take(100)
    }
}
