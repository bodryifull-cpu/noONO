package com.noono.app.data.app.repository

import com.noono.app.data.app.dao.SettingsDao
import com.noono.app.data.app.entity.SettingsEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Репозиторий для настроек приложения.
 *
 * Хранит single-row [SettingsEntity]. Вся приватная информация (PIN-хэши)
 * остаётся только здесь — никаких логов, никакой отправки наружу.
 *
 * PIN-код: PBKDF2-HMAC-SHA256, итерации см. в [SettingsEntity.pinIterations].
 * Соль — 16 случайных байт, хранится рядом с хэшем (не секрет).
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val settingsDao: SettingsDao,
) {

    fun observe(): Flow<SettingsEntity?> = settingsDao.observe()

    /** get-or-create: если single-row отсутствует (потеряна/не сидирована) — создаём. */
    suspend fun get(): SettingsEntity =
        settingsDao.get() ?: SettingsEntity().also { settingsDao.upsert(it) }

    suspend fun setPinHash(hash: String, salt: String, iterations: Int = 100_000) =
        settingsDao.setPin(hash, salt, iterations)

    suspend fun clearPin() = settingsDao.setPin(null, null, 100_000)

    suspend fun setHardmode(pinHash: String?, untilEpochMillis: Long?) =
        settingsDao.setHardmode(pinHash, untilEpochMillis)

    suspend fun setDisguise(enabled: Boolean, name: String?) =
        settingsDao.setDisguise(enabled, name)

    suspend fun setStartDate(date: String) = settingsDao.setStartDate(date)

    suspend fun setReminderTime(time: String?) = settingsDao.setReminderTime(time)

    suspend fun setBiometrics(enabled: Boolean) = settingsDao.setBiometrics(enabled)

    suspend fun setRiskWindow(enabled: Boolean, startHour: Int?, endHour: Int?) =
        settingsDao.setRiskWindow(enabled, startHour, endHour)

    suspend fun updateAll(entity: SettingsEntity) = settingsDao.upsert(entity)

    suspend fun isPinSet(): Boolean = get().pinHash != null
}
