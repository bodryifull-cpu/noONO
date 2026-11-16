package com.noono.app.data.app.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Настройки приложения (single-row).
 *
 * Хранит:
 *  - PIN: PBKDF2-хэш + соль (сама соль не секрет, но хэш — да).
 *  - Дата старта трекера (для отображения «N дней с начала пути»).
 *  - Время ежедневного напоминания (HH:mm).
 *  - Режим маскировки (иконка/название «Заметки»).
 *  - Hard Mode (PIN на отключение + срок действия).
 *  - Риск-окно (часы автоматического включения VPN-блокировщика).
 *  - Биометрия.
 *  - Pro-флаги (AI insights, расширенные ордена).
 *
 * Анти-стыд: ничего из этого не отправляется наружу. Все настройки — только локально.
 */
@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = SINGLETON_ID,

    // --- Безопасность ---------------------------------------------------------

    /** PBKDF2-хэш PIN-кода (HEX, 64 символа для SHA-256). */
    @ColumnInfo(name = "pin_hash")
    val pinHash: String? = null,

    /** Соль для PBKDF2 (HEX, 32 символа = 16 байт). */
    @ColumnInfo(name = "pin_salt")
    val pinSalt: String? = null,

    /** Число итераций PBKDF2 (фиксируем на момент установки PIN). */
    @ColumnInfo(name = "pin_iterations")
    val pinIterations: Int = 100_000,

    /** Hard Mode: PIN на отключение (отдельный от PIN входа). */
    @ColumnInfo(name = "hardmode_pin_hash")
    val hardmodePinHash: String? = null,

    /** Hard Mode: активен до (epoch millis), nullable = не активен. */
    @ColumnInfo(name = "hardmode_until")
    val hardmodeUntil: Long? = null,

    /** Включена ли биометрия для входа. */
    @ColumnInfo(name = "biometrics_enabled")
    val biometricsEnabled: Boolean = false,

    // --- Трекер ---------------------------------------------------------------

    /** Дата старта трекера (YYYY-MM-DD). Устанавливается на онбординге. */
    @ColumnInfo(name = "start_date")
    val startDate: String? = null,

    /** Время ежедневного напоминания (HH:mm), nullable = напоминание выключено. */
    @ColumnInfo(name = "reminder_time")
    val reminderTime: String? = null,

    // --- Маскировка -----------------------------------------------------------

    /** Режим маскировки: иконка и название «Заметки». */
    @ColumnInfo(name = "disguise_on")
    val disguiseOn: Boolean = false,

    /** Кастомное название в режиме маскировки, nullable = «Заметки» по умолчанию. */
    @ColumnInfo(name = "disguise_name")
    val disguiseName: String? = null,

    // --- Риск-окно ------------------------------------------------------------

    /** Авто-включение блокировщика в риск-часы. */
    @ColumnInfo(name = "risk_window_enabled")
    val riskWindowEnabled: Boolean = false,

    /** Начало риск-окна (час 0..23). */
    @ColumnInfo(name = "risk_window_start_hour")
    val riskWindowStartHour: Int? = null,

    /** Конец риск-окна (час 0..23). */
    @ColumnInfo(name = "risk_window_end_hour")
    val riskWindowEndHour: Int? = null,

    // --- Pro ------------------------------------------------------------------

    /** Расширенные AI-инсайты (Pro). */
    @ColumnInfo(name = "ai_insights_enabled")
    val aiInsightsEnabled: Boolean = false,

    /** Последняя проверка подписки (epoch millis), для UI «осталось N дней». */
    @ColumnInfo(name = "subscription_checked_at")
    val subscriptionCheckedAt: Long? = null,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
