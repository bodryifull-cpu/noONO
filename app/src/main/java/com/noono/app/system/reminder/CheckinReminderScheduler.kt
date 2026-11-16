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
    private const val ACTION = "com.noono.app.action.CHECKIN_REMINDER"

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

    /** Поставить ежедневное напоминание. Невалидное время — отменяет расписание. */
    fun schedule(context: Context, time: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        val trigger = nextTriggerMillis(time) ?: run {
            cancel(context)
            return
        }
        val intent = pendingIntent(context)
        // setInexactRepeating: RTC_WAKEUP будит устройство для уведомления.
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            trigger,
            AlarmManager.INTERVAL_DAY,
            intent,
        )
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        alarmManager.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, CheckinReminderReceiver::class.java).setAction(ACTION)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
