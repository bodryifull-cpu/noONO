package com.noono.app.data.consent

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Хранилище согласия пользователя на самоконтроль.
 *
 * Этически и юридически важно: VPN-блокировщик трафика — потенциально
 * шпионский функционал. Без явного согласия пользователя («устанавливаю
 * на СВОЁ устройство для самоконтроля») сервис НЕ запускается.
 *
 * Хранение: DataStore Preferences. НЕ в облаке, НЕ в аналитике.
 */
@Singleton
class ConsentRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val Context.dataStore by preferencesDataStore(name = STORE_NAME)

    /** True, если пользователь явно подтвердил самоконтроль. */
    val hasAcceptedSelfControl: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_ACCEPTED] ?: false }

    /**
     * Сохранить согласие.
     *
     * @param accepted true — согласие дано, false — отозвано (при удалении аккаунта/сбросе).
     */
    suspend fun setAccepted(accepted: Boolean) {
        context.dataStore.edit { it[KEY_ACCEPTED] = accepted }
    }

    /** Удобный синхронный (на момент вызова) snapshot для guards в UI/контроллере. */
    suspend fun isAcceptedNow(): Boolean = hasAcceptedSelfControl.first()

    companion object {
        private const val STORE_NAME = "noono_consent"
        private val KEY_ACCEPTED = booleanPreferencesKey("accepted_self_control")
    }
}
