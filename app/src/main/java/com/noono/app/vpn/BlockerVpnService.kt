package com.noono.app.vpn

import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import com.noono.app.vpn.blacklist.BlockerBlacklist
import com.noono.app.vpn.notification.BlockerNotification
import dagger.hilt.android.AndroidEntryPoint
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground-сервис VPN-блокировщика.
 *
 * Жизненный цикл:
 *  1. ACTION_START → startForeground (с уведомлением), establish tunnel,
 *     запустить цикл чтения пакетов.
 *  2. ACTION_STOP → cancel цикл, закрыть tunnel, stopForeground, stopSelf.
 *
 * Внутри цикла (метод [packetLoop]):
 *  - читаем сырые IP-пакеты из [ParcelFileDescriptor]
 *  - даём их в [PacketProcessor.decide]
 *  - Block → пишем ответ обратно в туннель
 *  - Forward → отправляем upstream'у через [UpstreamDnsForwarder]
 *  - Drop → игнорируем
 *
 * Потокобезопасность:
 *  - Цикл чтения — один корутин на Dispatchers.IO.
 *  - Запись в output тоже через тот же канал — synchronized не нужен,
 *    потому что в одном туннеле пишем только из этого цикла.
 *  - Блэклист атомарный (см. BlockerBlacklist.snapshot).
 *  - Счётчик blockedCount — AtomicInteger, потому что его читает UI-thread
 *    через NotificationManager.notify / updateRunningState.
 */
@AndroidEntryPoint
class BlockerVpnService : VpnService() {

    @Inject lateinit var configurator: VpnConfigurator
    @Inject lateinit var blacklist: BlockerBlacklist
    @Inject lateinit var controller: VpnController
    @Inject lateinit var notifier: BlockerNotification

    private var tunnel: ParcelFileDescriptor? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null
    private val blockedCount = AtomicInteger(0)
    @Volatile private var lastAttackAlertAt: Long = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            when (intent?.action) {
                ACTION_START -> handleStart()
                ACTION_STOP  -> handleStop()
                else -> {
                    Log.w(TAG, "Unknown action: ${intent?.action}")
                    stopSelf(startId)
                }
            }
        } catch (t: Throwable) {
            // Никогда не даём исключению убить процесс — это foreground-сервис,
            // его краш убьёт и приложение, и VPN у пользователя.
            Log.e(TAG, "onStartCommand failed", t)
            try {
                controller.updateErrorState(VpnController.Reason.INTERNAL)
                handleStop()
            } catch (t2: Throwable) {
                Log.e(TAG, "Failed to stop service after error", t2)
            }
        }
        return START_STICKY
    }

    private fun handleStart() {
        try {
            // Создаём канал и ставим foreground ДО establish().
            notifier.ensureChannel()
            val notification = notifier.buildRunning(blockedCount.get())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    BlockerNotification.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(BlockerNotification.NOTIFICATION_ID, notification)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start foreground", t)
            controller.updateErrorState(VpnController.Reason.INTERNAL)
            handleStop()
            return
        }

        try {
            establishTunnel()
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to establish tunnel", t)
            controller.updateErrorState(VpnController.Reason.INTERNAL)
            handleStop()
            return
        }

        // Цикл чтения пакетов.
        loopJob = scope.launch { packetLoop() }
        controller.updateRunningState(blockedCount.get())
    }

    private fun establishTunnel() {
        // configurator.build() требует экземпляр VpnService, потому что
        // VpnService.Builder — inner-класс.
        val builder = configurator.build(this)
        // Если в системе уже есть активный VPN другого приложения — ОС
        // бросит IllegalStateException. Ловим, обновляем state и выходим.
        val pfd = builder.establish()
            ?: throw IOException("VpnService.Builder.establish() returned null")
        tunnel = pfd
        Log.i(TAG, "Tunnel established: ${VpnConfigurator.VPN_ADDRESS}")
    }

    private suspend fun packetLoop() = withContext(Dispatchers.IO) {
        val fd = tunnel?.fileDescriptor ?: return@withContext
        // Один и тот же FileDescriptor оборачиваем дважды — для чтения и
        // для записи. Это стандартный паттерн для VpnService: ОС позволяет
        // конкурентный read/write на одном fd.
        val inputStream = java.io.FileInputStream(fd)
        val outStream = java.io.FileOutputStream(fd)

        val buffer = ByteArray(32_768)
        val forwarder = UpstreamDnsForwarder(this@BlockerVpnService)

        try {
            while (isActive) {
                val n = try {
                    inputStream.read(buffer)
                } catch (e: IOException) {
                    Log.w(TAG, "input.read failed (tunnel closed?): ${e.message}")
                    break
                }
                if (n <= 0) continue

                val packet = buffer.copyOf(n)
                // КРИТИЧНО: одно исключение на пакете НЕ должно убивать цикл.
                // Иначе сервис продолжает «работать» (foreground, state=Running),
                // но ничего не обрабатывает — снаружи это выглядит как
                // «заблокировался весь интернет, счётчик замер».
                val decision = try {
                    PacketProcessor.decide(packet) { domain ->
                        val block = blacklist.shouldBlock(domain)
                        if (block) {
                            runCatching {
                                val newCount = blockedCount.incrementAndGet()
                                // Логируем попытку + уведомляем контроллер (UI).
                                controller.logAccessAttempt(domain, blocked = true, queryType = 1)
                                publishRunningTick(newCount)
                                // Friction (3.2): в момент пика тяги — мягкое
                                // уведомление «пережди волну». Троттлинг, чтобы
                                // серия запросов не превратилась в спам.
                                val now = System.currentTimeMillis()
                                if (now - lastAttackAlertAt > ATTACK_ALERT_MIN_INTERVAL_MS) {
                                    lastAttackAlertAt = now
                                    val nm = getSystemService(android.app.NotificationManager::class.java)
                                    nm?.notify(
                                        BlockerNotification.ATTACK_NOTIFICATION_ID,
                                        notifier.buildAttackAlert(domain),
                                    )
                                }
                            }.onFailure { e ->
                                Log.w(TAG, "block bookkeeping failed: ${e.message}")
                            }
                        }
                        block
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "decide() failed on packet: ${e.message}")
                    continue
                }

                when (decision) {
                    is Decision.Block -> {
                        try {
                            outStream.write(decision.responsePacket)
                            outStream.flush()
                        } catch (e: IOException) {
                            Log.w(TAG, "Failed to write block response: ${e.message}")
                        }
                    }
                    is Decision.Forward -> {
                        // Форвардим upstream'у и пишем ответ обратно в туннель
                        // С ОБЯЗАТЕЛЬНОЙ IP+UDP-обёрткой (buildResponse):
                        // голый DNS-payload ОС молча дропает.
                        val resp = try {
                            forwarder.forwardRequest(decision.rawDnsPayload)
                        } catch (e: Exception) {
                            Log.w(TAG, "upstream forward failed: ${e.message}")
                            null
                        }
                        try {
                            if (resp != null) {
                                outStream.write(decision.buildResponse(resp))
                            } else {
                                // upstream молчит → быстрый SERVFAIL вместо таймаута.
                                outStream.write(decision.servFailResponse)
                            }
                            outStream.flush()
                        } catch (e: IOException) {
                            Log.w(TAG, "Failed to write forward response: ${e.message}")
                        }
                    }
                    Decision.Drop -> {
                        // ничего не делаем
                    }
                }
            }
        } finally {
            runCatching { outStream.close() }
            runCatching { inputStream.close() }
        }
    }

    private fun publishRunningTick(currentCount: Int) {
        // UI-счётчик обновляем на КАЖДОЕ срабатывание (дешёвый set в
        // MutableStateFlow) — иначе в приложении счёт «замирал» между
        // десятками и выглядел сломанным. Уведомление (дорогой апдейт)
        // по-прежнему душим до каждого N-го.
        controller.updateRunningState(currentCount)
        if (currentCount % UPDATE_NOTIF_EVERY == 0) {
            val notif = notifier.buildRunning(currentCount)
            val nm = getSystemService(android.app.NotificationManager::class.java)
            nm?.notify(BlockerNotification.NOTIFICATION_ID, notif)
        }
    }

    private fun handleStop() {
        loopJob?.cancel()
        loopJob = null
        runCatching { tunnel?.close() }
        tunnel = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        controller.updateStoppedState()
        stopSelf()
    }

    override fun onRevoke() {
        // Пользователь (или система) отозвал VPN — корректно сворачиваемся.
        Log.w(TAG, "VPN revoked by system/user")
        handleStop()
        super.onRevoke()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.noono.app.vpn.START"
        const val ACTION_STOP  = "com.noono.app.vpn.STOP"
        private const val TAG = "BlockerVpnService"
        private const val UPDATE_NOTIF_EVERY = 10

        /** Минимальный интервал между friction-уведомлениями об атаке. */
        private const val ATTACK_ALERT_MIN_INTERVAL_MS = 120_000L
    }
}
