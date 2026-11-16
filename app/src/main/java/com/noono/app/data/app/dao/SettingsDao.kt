package com.noono.app.data.app.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.noono.app.data.app.entity.SettingsEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO для настроек (single-row, id = 1).
 */
@Dao
interface SettingsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: SettingsEntity)

    @Update
    suspend fun update(settings: SettingsEntity)

    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    suspend fun get(): SettingsEntity?

    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    fun observe(): Flow<SettingsEntity?>

    // --- Частичные обновления (атомарные) -----------------------------------

    @Query("UPDATE settings SET pin_hash = :hash, pin_salt = :salt, pin_iterations = :iter WHERE id = 1")
    suspend fun setPin(hash: String?, salt: String?, iter: Int): Int

    @Query("UPDATE settings SET hardmode_pin_hash = :hash, hardmode_until = :until WHERE id = 1")
    suspend fun setHardmode(hash: String?, until: Long?): Int

    @Query("UPDATE settings SET disguise_on = :on, disguise_name = :name WHERE id = 1")
    suspend fun setDisguise(on: Boolean, name: String?): Int

    @Query("UPDATE settings SET start_date = :date WHERE id = 1")
    suspend fun setStartDate(date: String): Int

    @Query("UPDATE settings SET reminder_time = :time WHERE id = 1")
    suspend fun setReminderTime(time: String?): Int

    @Query("UPDATE settings SET biometrics_enabled = :enabled WHERE id = 1")
    suspend fun setBiometrics(enabled: Boolean): Int

    @Query("UPDATE settings SET risk_window_enabled = :enabled, risk_window_start_hour = :startHour, risk_window_end_hour = :endHour WHERE id = 1")
    suspend fun setRiskWindow(enabled: Boolean, startHour: Int?, endHour: Int?): Int
}
