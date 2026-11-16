package com.noono.app.data.app.repository.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Утилиты для работы с локальной датой.
 *
 * Мы всегда храним дату как «YYYY-MM-DD» в локальном часовом поясе устройства.
 * Это сознательное решение: аналитика (тепловая карта «день недели × час»)
 * работает на ЛОКАЛЬНОМ времени пользователя, а не на UTC.
 */
object LocalDate {

    /** Строгая проверка формата «YYYY-MM-DD» (даты из SavedStateHandle/аргументов навигации). */
    private val DATE_PATTERN = Regex("""^\d{4}-\d{2}-\d{2}$""")

    fun isValid(date: String): Boolean {
        if (!DATE_PATTERN.matches(date)) return false
        // Парсинг не должен тихо «докручивать» несуществующие даты (2026-02-31).
        val parsed = formatter.get()?.parse(date) ?: return false
        return formatter.get()?.format(parsed) == date
    }

    /** Epoch полудня (12:00 локального TZ) для даты; null при невалидной дате. */
    fun noonEpochOrNull(date: String): Long? {
        if (!isValid(date)) return null
        return toEpochStartOfDay(date) + 12 * 60 * 60 * 1000L
    }

    private val formatter: ThreadLocal<SimpleDateFormat> = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }
    }

    /** Сегодня как «YYYY-MM-DD». */
    fun today(): String = formatter.get()!!.format(Date())

    /** Из epoch millis в «YYYY-MM-DD» (локальный часовой пояс). */
    fun fromEpoch(epochMillis: Long): String = formatter.get()!!.format(Date(epochMillis))

    /**
     * Парсинг «YYYY-MM-DD» обратно в epoch (начало дня, 00:00:00 локального TZ).
     */
    fun toEpochStartOfDay(date: String): Long {
        val cal = Calendar.getInstance()
        cal.time = formatter.get()!!.parse(date) ?: return 0L
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun toEpochEndOfDay(date: String): Long = toEpochStartOfDay(date) + 24 * 60 * 60 * 1000 - 1

    /** Сдвиг даты на ±N дней. */
    fun shift(date: String, days: Int): String {
        val cal = Calendar.getInstance()
        cal.time = formatter.get()!!.parse(date) ?: return date
        cal.add(Calendar.DAY_OF_YEAR, days)
        return formatter.get()!!.format(cal.time)
    }

    /**
     * Количество календарных дней между двумя датами, ВКЛЮЧАЯ обе границы.
     * daysBetween("2026-01-15", "2026-01-15") == 1.
     */
    fun daysBetween(start: String, endInclusive: String): Int {
        val ms = toEpochStartOfDay(endInclusive) - toEpochStartOfDay(start)
        return (ms / (24L * 60 * 60 * 1000)).toInt() + 1
    }

    /** Час дня (0..23) из epoch millis в локальном TZ. */
    fun hourOfDay(epochMillis: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochMillis
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    /** День недели (1=Пн..7=Вс) из epoch millis. */
    fun dayOfWeek(epochMillis: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochMillis
        // Calendar.DAY_OF_WEEK: SUNDAY=1, MONDAY=2, ..., SATURDAY=7
        // Переводим в ISO: MONDAY=1..SUNDAY=7
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> 7
            else -> cal.get(Calendar.DAY_OF_WEEK) - 1
        }
    }
}
