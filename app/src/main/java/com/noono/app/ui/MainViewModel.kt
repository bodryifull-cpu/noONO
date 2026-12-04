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
) : ViewModel() {

    /** Поднять щит, если победная пауза истекла. Идемпотентно. */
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
}
