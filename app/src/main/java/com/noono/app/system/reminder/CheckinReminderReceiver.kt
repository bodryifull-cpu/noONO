package com.noono.app.system.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.noono.app.R
import com.noono.app.ui.MainActivity

/**
 * Приёмник ежедневного напоминания: публикует локальное уведомление чек-ина.
 *
 * Privacy: никакой сети, тексты — статические строки из ресурсов.
 * POST_NOTIFICATIONS (Android 13+) проверяется в рантайме — без него
 * просто молча не показываем (не крашимся).
 */
class CheckinReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        ensureChannel(context)

        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        // Утренняя клятва — отдельный текст; вечерний чек-ин — прежний.
        val isMorning = intent.action == CheckinReminderScheduler.ACTION_MORNING
        val titleRes = if (isMorning) R.string.reminder_morning_title else R.string.reminder_title
        val textRes = if (isMorning) R.string.reminder_morning_text else R.string.reminder_text
        val notificationId = if (isMorning) NOTIFICATION_ID_MORNING else NOTIFICATION_ID

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(context.getString(titleRes))
            .setContentText(context.getString(textRes))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = context.getString(R.string.reminder_channel_desc) }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "daily_checkin"
        private const val NOTIFICATION_ID = 100
        private const val NOTIFICATION_ID_MORNING = 101
    }
}
