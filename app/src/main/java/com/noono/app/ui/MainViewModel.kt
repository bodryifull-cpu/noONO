package com.noono.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.system.hardmode.HardModeStore
import com.noono.app.vpn.VpnController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * ViewModel корня приложения.
 *
 * Автоподъём щита после «Битвы за щит»: победа опускает блокировщик на
 * 15 минут ([HardModeStore.PAUSE_MILLIS]); когда пауза истекла, щит
 * поднимается сам — при ближайшем запуске приложения (старт foreground-
 * сервиса разрешён только из foreground, поэтому не из AlarmManager).
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vpnController: VpnController,
    private val settingsRepository: com.noono.app.data.app.repository.SettingsRepository,
) : ViewModel() {

    /** Поднять щит, если победная пауза «Битвы за щит» истекла. Идемпотентно. */
    fun resumeShieldIfPauseExpired() {
        viewModelScope.launch {
            runCatching {
                val pauseUntil = HardModeStore.pauseUntil(context)
                if (pauseUntil > 0 && pauseUntil <= System.currentTimeMillis()) {
                    HardModeStore.clearPause(context)
                    if (HardModeStore.isEnabled(context)) {
                        vpnController.startBlockerService()
                    }
                }
            }
        }
    }

    /**
     * Риск-окно (ФАЗА 3.4): приложение открыто ВНУТРИ опасного окна, а щит
     * опущен — поднимаем автоматически (foreground-старт разрешён).
     */
    fun enforceRiskWindowOnOpen() {
        viewModelScope.launch {
            runCatching {
                val settings = settingsRepository.get()
                if (!settings.riskWindowEnabled) return@runCatching
                val start = settings.riskWindowStartHour ?: return@runCatching
                val end = settings.riskWindowEndHour ?: return@runCatching
                val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                if (!com.noono.app.system.riskwindow.RiskWindow.isActive(hour, start, end)) {
                    return@runCatching
                }
                if (vpnController.state.value is VpnController.State.Running) return@runCatching
                if (vpnController.checkPreconditions() != null) return@runCatching
                vpnController.startBlockerService()
            }
        }
    }
}
