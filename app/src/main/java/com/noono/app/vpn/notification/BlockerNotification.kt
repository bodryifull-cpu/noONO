package com.noono.app.vpn.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.noono.app.R
import com.noono.app.ui.MainActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Управление foreground-уведомлением для VPN-блокировщика.
 *
 * Android 14+ требует [android.app.Notification.FLAG_FOREGROUND_SERVICE]
 * и foregroundServiceType=specialUse (мы его уже задекларировали в манифесте).
 * Уведомление ОБЯЗАТЕЛЬНО быть видимым, иначе ОС убьёт сервис через ~30 сек.
 *
 * Тон текста — анти-стыд, рыцарский:
 *  «Дозор активен — твой щит на страже»
 *  «Пауза 15 мин — рыцарь отдыхает»
 */
@Singleton
class BlockerNotification @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * Создать канал уведомлений. На Android 8+ без канала foreground-уведомление
     * не покажется.
     */
    fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_blocker),
            NotificationManager.IMPORTANCE_LOW, // без звука, ненавязчиво
        ).apply {
            description = context.getString(R.string.notif_channel_blocker_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    /** Постоянное foreground-уведомление «блокировщик работает». */
    fun buildRunning(blockedCount: Int): Notification {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            context, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield) // см. res/drawable
            .setContentTitle(context.getString(R.string.notif_blocker_running_title))
            .setContentText(context.getString(R.string.notif_blocker_running_text, blockedCount))
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppPending)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /**
     * Friction-уведомление о заблокированной попытке (ФАЗА 3.2).
     *
     * Момент срабатывания блокировки — это пик тяги: уведомление называет
     * волну и предлагает переждать её (тап открывает приложение, откуда
     * рукой подать до SOS). НЕ постоянное — показывается с троттлингом
     * из сервиса, чтобы не спамить.
     */
    fun buildAttackAlert(domain: String): Notification {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            context, 1, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(context.getString(R.string.notif_attack_title))
            .setContentText(context.getString(R.string.notif_attack_text, domain))
            .setAutoCancel(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openAppPending)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "noono_blocker_running"
        const val NOTIFICATION_ID = 0xB10C  // «BLOC» в hex
        const val ATTACK_NOTIFICATION_ID = 0xA77AC // «ATTACK»
    }
}
