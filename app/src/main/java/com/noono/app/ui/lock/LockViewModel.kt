package com.noono.app.ui.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.app.repository.SettingsRepository
import com.noono.app.data.app.security.PinHasher
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel экрана блокировки (PIN).
 *
 * pinSet имеет null-семантику: null = Room ещё не отдал настройки
 * (показываем сплэш, чтобы не «мелькнул» контент без блокировки).
 */
@HiltViewModel
class LockViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val pinSet: StateFlow<Boolean?> = settingsRepository.observe()
        .map<com.noono.app.data.app.entity.SettingsEntity?, Boolean?> { it?.pinHash != null }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    /** Биометрия включена в настройках (для кнопки на экране блокировки). */
    val biometricsEnabled: StateFlow<Boolean> = settingsRepository.observe()
        .map { it?.biometricsEnabled == true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    /** Сверить введённый PIN с сохранённым хэшем (constant-time). */
    suspend fun verify(pin: String): Boolean {
        val settings = settingsRepository.get()
        val hash = settings.pinHash ?: return false
        val salt = settings.pinSalt ?: return false
        return PinHasher.verify(pin, salt, hash, settings.pinIterations)
    }
}
