package com.noono.app.system.riskwindow

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.noono.app.system.reminder.CheckinReminderScheduler

/**
 * Планировщик риск-окна (ФАЗА 3.4): два ежедневных будильника —
 * начало окна (поднять щит) и конец (опустить).
 *
 * Inexact-режим AlarmManager: точность ±минуты достаточна, спецразрешения
 * не нужны. Восстанавливается при старте приложения (как и чек-ин напоминание).
 */
object RiskWindowScheduler {

    const val ACTION_START = "com.noono.app.action.RISK_WINDOW_START"
    const val ACTION_END = "com.noono.app.action.RISK_WINDOW_END"

    private const val REQUEST_START = 2_001
    private const val REQUEST_END = 2_002

    /** Поставить будильники на HH:00 начала и конца окна. */
    fun schedule(context: Context, startHour: Int, endHour: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        cancel(context)
        scheduleOne(
            alarmManager, context,
            hour = startHour, action = ACTION_START, requestCode = REQUEST_START,
        )
        scheduleOne(
            alarmManager, context,
            hour = endHour, action = ACTION_END, requestCode = REQUEST_END,
        )
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        alarmManager.cancel(pendingIntent(context, ACTION_START, REQUEST_START))
        alarmManager.cancel(pendingIntent(context, ACTION_END, REQUEST_END))
    }

    private fun scheduleOne(
        alarmManager: AlarmManager,
        context: Context,
        hour: Int,
        action: String,
        requestCode: Int,
    ) {
        val time = "%02d:00".format(hour.coerceIn(0, 23))
        val trigger = CheckinReminderScheduler.nextTriggerMillis(time) ?: return
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            trigger,
            AlarmManager.INTERVAL_DAY,
            pendingIntent(context, action, requestCode),
        )
    }

    private fun pendingIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, RiskWindowReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
