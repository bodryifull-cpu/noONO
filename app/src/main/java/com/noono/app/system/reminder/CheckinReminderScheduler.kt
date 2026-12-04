package com.noono.app.system.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.noono.app.data.app.repository.util.LocalDate

/**
 * Планировщик ежедневного чек-ина (локальное уведомление, офлайн).
 *
 * Inexact-режим AlarmManager: точность ±несколько минут, зато не требует
 * SCHEDULE_EXACT_ALARM (спецразрешения) и бережёт батарею — для ежедневного
 * напоминания точность до минуты не нужна.
 *
 * Безопасность: время парсится строго (HH:mm, 24-часовой формат),
 * триггер всегда в будущем; при невалидном времени — отмена расписания.
 */
object CheckinReminderScheduler {

    private const val REQUEST_CODE = 1_001
    private const val REQUEST_CODE_MORNING = 1_002
    private const val ACTION = "com.noono.app.action.CHECKIN_REMINDER"
    const val ACTION_MORNING = "com.noono.app.action.CHECKIN_REMINDER_MORNING"

    /** Время утреннего напоминания о клятве. */
    const val MORNING_TIME = "08:00"

    /**
     * Ближайший триггер для HH:mm: сегодня в это время, а если уже прошло —
     * завтра. Эпоха вычисляется через локальный TZ ([LocalDate]), без TZ-сдвигов.
     *
     * @return epoch millis (> [now]) или null при невалидном формате.
     */
    fun nextTriggerMillis(time: String, now: Long = System.currentTimeMillis()): Long? {
        if (!TIME_REGEX.matches(time)) return null
        val hour = time.substring(0, 2).toIntOrNull() ?: return null
        val minute = time.substring(3, 5).toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null

        val todayStart = LocalDate.toEpochStartOfDay(LocalDate.fromEpoch(now))
        var trigger = todayStart + hour * 3_600_000L + minute * 60_000L
        if (trigger <= now) trigger += 24 * 60 * 60 * 1000L
        return trigger
    }

    private val TIME_REGEX = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

    /** Поставить ежедневное вечернее напоминание. Невалидное время — отменяет расписание. */
    fun schedule(context: Context, time: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        val trigger = nextTriggerMillis(time) ?: run {
            cancel(context)
            return
        }
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            trigger,
            AlarmManager.INTERVAL_DAY,
            pendingIntent(context, ACTION, REQUEST_CODE),
        )
    }

    /**
     * Утреннее напоминание «не забудь дать утреннюю клятву» — всегда на
     * [MORNING_TIME]. Ставится при старте приложения (часть ритуала
     * самоконтроля, отдельного тумблера не требует).
     */
    fun scheduleMorning(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        val trigger = nextTriggerMillis(MORNING_TIME) ?: return
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            trigger,
            AlarmManager.INTERVAL_DAY,
            pendingIntent(context, ACTION_MORNING, REQUEST_CODE_MORNING),
        )
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        alarmManager.cancel(pendingIntent(context, ACTION, REQUEST_CODE))
    }

    private fun pendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, CheckinReminderReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
