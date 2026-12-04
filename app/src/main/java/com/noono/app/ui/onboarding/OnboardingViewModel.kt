package com.noono.app.ui.onboarding

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.app.repository.SettingsRepository
import com.noono.app.data.app.security.PinHasher
import com.noono.app.data.consent.ConsentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * DataStore онбординга — хранит ТОЛЬКО флаг «онбординг пройден».
 *
 * Почему так мало: флаг нужен ДО открытия зашифрованной Room-базы
 * (выбор startDestination). Все остальные настройки живут в Room
 * ([com.noono.app.data.app.entity.SettingsEntity]) — единый источник истины.
 * Согласие на самоконтроль — в [ConsentRepository] (его читает VpnController).
 */
private val Context.onboardingDataStore: DataStore<androidx.datastore.preferences.core.Preferences> by preferencesDataStore(name = "noono_onboarding")

@Singleton
class OnboardingDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dataStore = context.onboardingDataStore

    companion object {
        private val KEY_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    /** null-семантика нужна на уровне VM; здесь — честный Boolean. */
    val onboardingCompleted: Flow<Boolean> = dataStore.data
        .map { it[KEY_COMPLETED] ?: false }

    suspend fun markCompleted() {
        dataStore.edit { prefs -> prefs[KEY_COMPLETED] = true }
    }
}

/**
 * ViewModel онбординга.
 *
 * @HiltViewModel обязателен: без него hiltViewModel() падает в рантайме
 * (HiltViewModelFactory не находит ключ класса).
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val dataStore: OnboardingDataStore,
    private val settingsRepository: SettingsRepository,
    private val consentRepository: ConsentRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    /**
     * null = DataStore ещё не прочитан (показываем сплэш, NavHost не создаём).
     * Это убирает мигание онбординга у вернувшегося пользователя и гонку
     * со сменой startDestination.
     */
    val onboardingCompleted: StateFlow<Boolean?> = dataStore.onboardingCompleted
        .map<Boolean, Boolean?> { it }
        .stateIn(
            scope = viewModelScope,
            initialValue = null,
            started = SharingStarted.WhileSubscribed(5_000),
        )

    /**
     * Завершить онбординг.
     *
     * Порядок важен: навигация на Home происходит НЕ здесь и не из UI,
     * а в NoonoApp по факту смены onboardingCompleted → true (DataStore-эмит).
     * Поэтому гонки «уже ушли, ещё не записали» нет.
     *
     * @param startDate YYYY-MM-DD
     * @param reminderTime HH:mm (уже провалидировано на UI) или null
     * @param pin 4–6 цифр или пустая строка (PIN опционален)
     */
    fun completeOnboarding(
        startDate: String,
        reminderTime: String?,
        disguiseMode: Boolean,
        consentGiven: Boolean,
        pin: String,
    ) {
        if (!consentGiven) return // защита на уровне VM: UI тоже блокирует кнопку
        viewModelScope.launch {
            // Единый источник истины — Room settings.
            settingsRepository.setStartDate(startDate)
            settingsRepository.setReminderTime(reminderTime)
            settingsRepository.setDisguise(disguiseMode, null)

            // PIN: PBKDF2-HMAC-SHA256, 100k итераций, соль 16 байт.
            if (pin.length in 4..6) {
                val salt = PinHasher.generateSalt()
                val hash = PinHasher.hash(pin, salt, 100_000)
                settingsRepository.setPinHash(
                    hash = PinHasher.toHex(hash),
                    salt = PinHasher.toHex(salt),
                    iterations = 100_000,
                )
            }

            // Согласие на самоконтроль — его же читает VpnController.
            consentRepository.setAccepted(true)

            // Маскировку применяем сразу (пакет-менеджер), не ждём рестарта.
            com.noono.app.system.disguise.DisguiseManager.setDisguised(context, disguiseMode)

            // Напоминание планируем сразу: AlarmManager не переживает
            // перезагрузку, поэтому при старте процесса его всё равно
            // восстанавливает NoonoApplication.
            if (reminderTime != null) {
                com.noono.app.system.reminder.CheckinReminderScheduler.schedule(context, reminderTime)
            }
            // Утренняя клятва — всегда.
            com.noono.app.system.reminder.CheckinReminderScheduler.scheduleMorning(context)

            // Последним — флаг: именно он переключает приложение на Home.
            dataStore.markCompleted()
        }
    }

    /** Пропустить онбординг (стартовая дата = сегодня, ставится лениво на Home). */
    fun skipOnboarding() {
        viewModelScope.launch {
            dataStore.markCompleted()
        }
    }
}
