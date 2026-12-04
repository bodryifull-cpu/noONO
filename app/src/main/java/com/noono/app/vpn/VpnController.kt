package com.noono.app.vpn

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.core.content.ContextCompat
import com.noono.app.data.blocker.AccessAttemptEntity
import com.noono.app.data.blocker.BlockerDao
import com.noono.app.data.consent.ConsentRepository
import com.noono.app.vpn.blacklist.BlacklistLoader
import com.noono.app.vpn.blacklist.BlockerBlacklist
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Фасад для управления VPN из UI/ViewModel.
 *
 * Responsibilities:
 *  - проверка согласия (ConsentRepository) и конфликта VPN (VpnConflictDetector)
 *  - запрос системного диалога VpnService.prepare()
 *  - запуск/остановка BlockerVpnService
 *  - публикация состояния для UI (running / stopped / blockedCount)
 *
 * Не содержит бизнес-логики фильтрации — она внутри BlockerVpnService и
 * в [BlockerBlacklist]. Здесь только оркестрация.
 */
@Singleton
class VpnController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val conflictDetector: VpnConflictDetector,
    private val consentRepository: ConsentRepository,
    private val blockerDao: BlockerDao,
    private val blacklistLoader: BlacklistLoader,
    private val blacklist: BlockerBlacklist,
) {

    /** Состояние, которое видит UI. */
    sealed class State {
        object Stopped : State()
        data class Running(val blockedCount: Int) : State()
        data class Error(val reason: Reason) : State()
    }

    enum class Reason {
        CONSENT_MISSING,
        VPN_CONFLICT,
        PERMISSION_DENIED,
        INTERNAL,
    }

    private val _state = MutableStateFlow<State>(State.Stopped)
    val state: StateFlow<State> = _state.asStateFlow()

    /** Скоуп для фоновых задач контроллера (не сервиса — там свой). */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        // На старте контроллера подгружаем блэклист из assets + пользовательские правила.
        // Это происходит ДО запуска VPN-сервиса, чтобы он сразу мог отвечать
        // на DNS-запросы без холодного старта.
        scope.launch {
            refreshBlacklist()
        }
    }

    /** Обновить блэклист из assets + БД. Вызывайте после добавления пользовательских правил. */
    suspend fun refreshBlacklist() {
        val assetRules = blacklistLoader.loadFromAssets()
        // Добавляем пользовательские правила отдельным слоем (без REPLACE по source,
        // чтобы не сносить кастомные при перезагрузке assets).
        // Для прототипа — полная замена: assets + БД → единый список.
        val userRules = runCatching {
            blockerDao.loadActiveRules().filter { it.source != com.noono.app.data.blocker.BlockRuleEntity.Source.ASSET }
        }.getOrDefault(emptyList())
        blacklist.replace(assetRules + userRules)
    }

    /**
     * Шаг 1: проверить все предусловия. Возвращает null если ОК, иначе —
     * описание проблемы для UI.
     */
    suspend fun checkPreconditions(): Reason? {
        if (!consentRepository.isAcceptedNow()) return Reason.CONSENT_MISSING
        if (conflictDetector.hasActiveForeignVpn()) return Reason.VPN_CONFLICT
        return null
    }

    /**
     * Шаг 2: запросить системное разрешение на VPN. Если уже дано —
     * сразу запускаем сервис. Иначе — возвращаем Intent для запуска
     * системного диалога через ActivityResult.
     */
    fun requestVpnPermissionOrStart(activity: Activity): Intent? {
        val prepareIntent = VpnService.prepare(context)
        return if (prepareIntent != null) {
            // Разрешение ещё не дано — вернём Intent, Activity покажет диалог.
            prepareIntent
        } else {
            // Уже разрешено — запускаем сервис.
            startBlockerService()
            null
        }
    }

    /** Запустить BlockerVpnService. Вызывается после успешного prepare(). */
    fun startBlockerService() {
        val intent = Intent(context, BlockerVpnService::class.java).apply {
            action = BlockerVpnService.ACTION_START
        }
        ContextCompat.startForegroundService(context, intent)
    }

    /** Остановить BlockerVpnService. */
    fun stopBlockerService() {
        val intent = Intent(context, BlockerVpnService::class.java).apply {
            action = BlockerVpnService.ACTION_STOP
        }
        context.startService(intent)
    }

    /**
     * Обновить наблюдаемое состояние. Вызывается из самого сервиса (через
     * broadcast или binder — здесь используем простой механизм через
     * [BlockerVpnService.publishState] и прямое обновление, чтобы не тащить
     * Messenger/AIDL).
     */
    internal fun updateRunningState(blockedCount: Int) {
        _state.value = State.Running(blockedCount)
    }

    internal fun updateStoppedState() {
        _state.value = State.Stopped
    }

    internal fun updateErrorState(reason: Reason) {
        _state.value = State.Error(reason)
    }

    /** Логировать попытку доступа. Используется из BlockerVpnService. */
    internal fun logAccessAttempt(domain: String, blocked: Boolean, queryType: Int) {
        // Запись идёт не на UI-потоке. Room сам сериализует insert'ы.
        // runCatching обязателен: любая ошибка БД НЕ должна убивать
        // пакетный цикл VPN (иначе «умирал» весь блокировщик молча).
        runCatching {
            blockerDao.insertAttempt(
                AccessAttemptEntity(
                    domain = domain,
                    timestamp = System.currentTimeMillis(),
                    blocked = blocked,
                    queryType = queryType,
                )
            )
        }.onFailure { e ->
            android.util.Log.w(TAG, "Failed to log access attempt: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "VpnController"
    }
}
