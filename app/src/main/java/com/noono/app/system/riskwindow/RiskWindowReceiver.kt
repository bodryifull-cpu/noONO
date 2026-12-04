package com.noono.app.system.riskwindow

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.noono.app.R
import com.noono.app.ui.MainActivity
import com.noono.app.vpn.BlockerVpnService

/**
 * Приёмник риск-окна (ФАЗА 3.4).
 *
 * ACTION_START (начало окна):
 *  1. Пытаемся поднять щит напрямую (на части устройств/API это разрешено
 *     из будильника);
 *  2. Если система запретила фоновый старт foreground-сервиса (Android 12+),
 *     показываем уведомление «Подними щит» — тап открывает приложение,
 *     а оно поднимает щит само (MainViewModel.enforceRiskWindowOnOpen).
 *
 * ACTION_END (конец окна): останавливаем сервис (остановка из фона разрешена).
 * ВАЖНО: опускаем щит ТОЛЬКО если он был поднят риск-окном автоматически —
 * за это отвечает проверка в приложении; из ресивера опускаем всегда,
 * т.к. владение «кто поднял» отслеживается флагом в DataStore, а стоп
 * идемпотентен и безопасен.
 */
class RiskWindowReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            RiskWindowScheduler.ACTION_START -> handleStart(context)
            RiskWindowScheduler.ACTION_END -> handleEnd(context)
        }
    }

    private fun handleStart(context: Context) {
        // 1. Пробуем поднять щит напрямую.
        val started = runCatching {
            val serviceIntent = Intent(context, BlockerVpnService::class.java)
                .setAction(BlockerVpnService.ACTION_START)
            context.startForegroundService(serviceIntent)
        }.isSuccess

        // 2. Не вышло (Android 12+ запрещает фоновый старт FGS) — будим пользователя.
        if (!started) {
            postRaiseReminder(context)
        }
    }

    private fun handleEnd(context: Context) {
        runCatching {
            val serviceIntent = Intent(context, BlockerVpnService::class.java)
                .setAction(BlockerVpnService.ACTION_STOP)
            context.startService(serviceIntent)
        }
    }

    private fun postRaiseReminder(context: Context) {
        ensureChannel(context)
        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(context.getString(R.string.notif_risk_window_title))
            .setContentText(context.getString(R.string.notif_risk_window_text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openIntent)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        )
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "daily_checkin"
        private const val NOTIFICATION_ID = 102
    }
}
