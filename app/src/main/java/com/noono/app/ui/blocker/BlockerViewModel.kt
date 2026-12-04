package com.noono.app.ui.blocker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.consent.ConsentRepository
import com.noono.app.vpn.VpnController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Состояние экрана «Блокировщик».
 */
data class BlockerUiState(
    val running: Boolean = false,
    val blockedCount: Int = 0,
    val needsConsent: Boolean = true,
    val error: VpnController.Reason? = null,
    val isStarting: Boolean = false,
    /** Hard Mode «Битва за щит» включён: отключение через челлендж. */
    val hardModeEnabled: Boolean = true,
    /** Щит опущен победой в битве до этого момента (0 = не на паузе). */
    val pauseUntil: Long = 0L,
)

/**
 * ViewModel для экрана блокировщика. Адаптер между [VpnController] и Compose,
 * плюс обработка шага «запрос VPN-разрешения» (он требует Activity).
 */
@HiltViewModel
class BlockerViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val controller: VpnController,
    private val consentRepository: ConsentRepository,
) : ViewModel() {

    private val _consentGiven = MutableStateFlow(false)
    private val _isStarting = MutableStateFlow(false)

    val uiState: StateFlow<BlockerUiState> = combine(
        controller.state,
        _consentGiven,
        _isStarting,
        com.noono.app.system.hardmode.HardModeStore.isEnabledFlow(context),
        com.noono.app.system.hardmode.HardModeStore.pauseUntilFlow(context),
    ) { state, consent, starting, hardMode, pauseUntil ->
        BlockerUiState(
            running = state is VpnController.State.Running,
            blockedCount = (state as? VpnController.State.Running)?.blockedCount ?: 0,
            needsConsent = !consent,
            error = (state as? VpnController.State.Error)?.reason,
            isStarting = starting,
            hardModeEnabled = hardMode,
            pauseUntil = pauseUntil,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BlockerUiState(),
    )

    init {
        // Подхватываем текущее состояние согласия.
        viewModelScope.launch {
            consentRepository.hasAcceptedSelfControl.collect { _consentGiven.value = it }
        }
    }

    fun acceptConsent() {
        viewModelScope.launch { consentRepository.setAccepted(true) }
    }

    fun revokeConsent() {
        viewModelScope.launch { consentRepository.setAccepted(false) }
    }

    /**
     * Шаг 1 из двух для запуска: проверить предусловия.
     *
     * @return null если ОК (можно запускать VPN-разрешение), иначе — причина,
     *         которую нужно показать пользователю.
     */
    suspend fun checkPreconditions(): VpnController.Reason? {
        val reason = controller.checkPreconditions()
        if (reason != null) {
            // ВАЖНО: controller.checkPreconditions() сам не обновляет _state
            // (это прерогатива сервиса), но мы хотим, чтобы UI увидел ошибку.
            // Используем внутренний метод контроллера.
            controller.updateErrorState(reason)
        }
        return reason
    }

    /**
     * Шаг 2: разрешение дано → запускаем сервис.
     * (Системный диалог VpnService.prepare() вызывается прямо из UI —
     *  потому что ему нужен Activity, а ViewModel к нему доступа не имеет.)
     */
    fun startBlocker() {
        controller.startBlockerService()
    }

    /** Остановить сервис. */
    fun stopBlocker() {
        controller.stopBlockerService()
    }

    fun markStarting(value: Boolean) {
        _isStarting.value = value
    }
}
