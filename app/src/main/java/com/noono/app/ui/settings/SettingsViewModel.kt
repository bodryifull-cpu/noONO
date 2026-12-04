package com.noono.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.app.export.DataPortabilityRepository
import com.noono.app.data.app.repository.SettingsRepository
import com.noono.app.data.app.security.PinHasher
import com.noono.app.system.disguise.DisguiseManager
import com.noono.app.system.reminder.CheckinReminderScheduler
import com.noono.app.system.security.BiometricGate
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Состояние настроек.
 */
data class SettingsUiState(
    val pinSet: Boolean = false,
    val biometricsEnabled: Boolean = false,
    /** Есть ли на устройстве рабочая биометрия. */
    val biometricsAvailable: Boolean = false,
    val disguiseOn: Boolean = false,
    val reminderTime: String? = null,
    /** Hard Mode «Битва за щит» (отключение блокировщика через примеры). */
    val hardModeEnabled: Boolean = true,
    /** Светлая тема. */
    val lightTheme: Boolean = false,
    /** Риск-окно (ФАЗА 3.4): авто-блок в опасные часы. */
    val riskWindowEnabled: Boolean = false,
    val riskStartHour: Int? = null,
    val riskEndHour: Int? = null,
    val working: Boolean = false,
    val doneMessage: String? = null,
)

/**
 * ViewModel настроек и безопасности.
 *
 * Безопасность: PIN валидируется строго (4–6 цифр), хэшируется PBKDF2
 * до касания БД; биометрия не включается без доступного сенсора;
 * маскировка синхронизирует PackageManager и настройки; напоминание
 * планируется только валидным HH:mm; удаление прогресса не трогает PIN.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val dataPortability: DataPortabilityRepository,
    private val relapseRepository: com.noono.app.data.app.repository.RelapseRepository,
    private val urgeRepository: com.noono.app.data.app.repository.UrgeRepository,
) : ViewModel() {

    private val pinRegex = Regex("""^\d{4,6}$""")

    val uiState: StateFlow<SettingsUiState> = kotlinx.coroutines.flow.combine(
        settingsRepository.observe(),
        com.noono.app.system.hardmode.HardModeStore.isEnabledFlow(context),
        com.noono.app.system.theme.ThemeStore.isLightFlow(context),
    ) { entity, hardMode, lightTheme ->
        SettingsUiState(
            pinSet = entity?.pinHash != null,
            biometricsEnabled = entity?.biometricsEnabled == true,
            biometricsAvailable = BiometricGate.canAuthenticate(context),
            disguiseOn = entity?.disguiseOn == true,
            reminderTime = entity?.reminderTime,
            hardModeEnabled = hardMode,
            lightTheme = lightTheme,
            riskWindowEnabled = entity?.riskWindowEnabled == true,
            riskStartHour = entity?.riskWindowStartHour,
            riskEndHour = entity?.riskWindowEndHour,
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(biometricsAvailable = BiometricGate.canAuthenticate(context)),
        )

    /** Установить/сменить PIN. @return null при успехе, текст ошибки иначе. */
    fun changePin(pin: String): String? {
        if (!pinRegex.matches(pin)) return "PIN — от 4 до 6 цифр"
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hash(pin, salt, iterations = 100_000)
        viewModelScope.launch {
            try {
                settingsRepository.setPinHash(
                    hash = PinHasher.toHex(hash),
                    salt = PinHasher.toHex(salt),
                    iterations = 100_000,
                )
            } finally {
                // Обнуляем ПОСЛЕ сохранения (внутри корутины), иначе fill(0)
                // снаружи обнулит массивы до того, как coroutine их прочитает.
                hash.fill(0)
                salt.fill(0)
            }
        }
        return null
    }

    fun clearPin() {
        viewModelScope.launch { settingsRepository.clearPin() }
    }

    fun setBiometrics(enabled: Boolean) {
        if (enabled && !BiometricGate.canAuthenticate(context)) return
        viewModelScope.launch { settingsRepository.setBiometrics(enabled) }
    }

    fun setDisguise(on: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDisguise(on, null)
            DisguiseManager.setDisguised(context, on)
        }
    }

    /** Hard Mode «Битва за щит»: вкл/выкл челлендж на отключение блокировщика. */
    fun setHardMode(enabled: Boolean) {
        viewModelScope.launch {
            com.noono.app.system.hardmode.HardModeStore.setEnabled(context, enabled)
        }
    }

    /** Светлая тема: сохранить и применить сразу. */
    fun setLightTheme(light: Boolean) {
        viewModelScope.launch {
            com.noono.app.system.theme.ThemeStore.setLight(context, light)
        }
    }

    /** Риск-окно: сохранить настройку и перепланировать будильники (ФАЗА 3.4). */
    fun setRiskWindow(enabled: Boolean, startHour: Int?, endHour: Int?) {
        val safeStart = startHour?.coerceIn(0, 23)
        val safeEnd = endHour?.coerceIn(0, 23)
        viewModelScope.launch {
            settingsRepository.setRiskWindow(enabled, safeStart, safeEnd)
            if (enabled && safeStart != null && safeEnd != null && safeStart != safeEnd) {
                com.noono.app.system.riskwindow.RiskWindowScheduler.schedule(context, safeStart, safeEnd)
            } else {
                com.noono.app.system.riskwindow.RiskWindowScheduler.cancel(context)
            }
        }
    }

    /**
     * Подобрать риск-окно по аналитике (связка 2.7 → 3.4): 3-часовое окно
     * с пиком тяг и срывов. При нехватке данных — честное сообщение.
     */
    fun suggestRiskWindowFromAnalytics(onResult: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val relapses = relapseRepository.loadAll()
                val urges = urgeRepository.loadAll()
                val histogram = IntArray(24)
                (relapses.map { it.datetime } + urges.map { it.datetime }).forEach { epoch ->
                    histogram[com.noono.app.data.app.repository.util.LocalDate.hourOfDay(epoch)]++
                }
                val suggestion = com.noono.app.system.riskwindow.RiskWindow.suggestWindow(histogram)
                if (suggestion != null) {
                    setRiskWindow(true, suggestion.first, suggestion.second)
                    onResult(
                        "Риск-окно подобрано: %02d:00–%02d:00 — твой пик по данным.".format(
                            suggestion.first, suggestion.second,
                        ),
                    )
                } else {
                    onResult("Данных пока мало. Отметь несколько тяг и срывов — тогда подберу окно.")
                }
            }.onFailure {
                onResult("Не удалось посчитать: ${it.message}")
            }
        }
    }

    /** Включить напоминание на HH:mm; null — выключить. */
    fun setReminder(time: String?) {
        viewModelScope.launch {
            settingsRepository.setReminderTime(time)
            if (time != null) {
                CheckinReminderScheduler.schedule(context, time)
            } else {
                CheckinReminderScheduler.cancel(context)
            }
        }
    }

    /** Экспорт JSON (синхронно для записи в выбранный документ). */
    suspend fun exportJson(): String = dataPortability.exportJson()

    /** Полный сброс прогресса. PIN и настройки сохраняются. */
    fun deleteAllProgress(onDone: (removedDays: Int) -> Unit) {
        viewModelScope.launch {
            val removed = dataPortability.deleteAllProgress()
            onDone(removed)
        }
    }

    fun consumeDoneMessage() {
        // doneMessage используется одноразово через stateIn-копию; здесь —
        // заглушка для будущего расширения (snackbar-подобный фидбек).
    }
}
