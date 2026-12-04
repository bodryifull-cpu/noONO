package com.noono.app.system.hardmode

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.hardModeDataStore: DataStore<Preferences> by preferencesDataStore(name = "noono_hardmode")

/**
 * Хранилище Hard Mode «Битва за щит».
 *
 *  - [KEY_ENABLED] — включён ли челлендж на отключение блокировщика
 *    (по умолчанию ВКЛЮЧЁН: это заявленная пользователем механика);
 *  - [KEY_PAUSE_UNTIL] — до какого момента щит опущен победой в битве
 *    (0 = не на паузе). По истечении щит поднимается автоматически
 *    при следующем запуске приложения.
 */
object HardModeStore {

    private val KEY_ENABLED = booleanPreferencesKey("hardmode_enabled")
    private val KEY_PAUSE_UNTIL = longPreferencesKey("pause_until")

    /** Длительность паузы после победы в битве. */
    const val PAUSE_MILLIS: Long = 15L * 60 * 1000 // 15 минут

    fun isEnabledFlow(context: Context): Flow<Boolean> =
        context.hardModeDataStore.data.map { it[KEY_ENABLED] ?: true }

    suspend fun isEnabled(context: Context): Boolean = isEnabledFlow(context).first()

    suspend fun setEnabled(context: Context, enabled: Boolean) {
        context.hardModeDataStore.edit { it[KEY_ENABLED] = enabled }
    }

    fun pauseUntilFlow(context: Context): Flow<Long> =
        context.hardModeDataStore.data.map { it[KEY_PAUSE_UNTIL] ?: 0L }

    suspend fun pauseUntil(context: Context): Long = pauseUntilFlow(context).first()

    suspend fun setPauseUntil(context: Context, epochMillis: Long) {
        context.hardModeDataStore.edit { it[KEY_PAUSE_UNTIL] = epochMillis }
    }

    suspend fun clearPause(context: Context) {
        context.hardModeDataStore.edit { it[KEY_PAUSE_UNTIL] = 0L }
    }
}
