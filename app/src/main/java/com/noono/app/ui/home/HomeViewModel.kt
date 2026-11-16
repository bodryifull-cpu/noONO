package com.noono.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.app.entity.DailyDeedEntity
import com.noono.app.data.app.enums.DailyDeedType
import com.noono.app.data.app.repository.DailyDeedRepository
import com.noono.app.data.app.repository.DayRepository
import com.noono.app.data.app.repository.SettingsRepository
import com.noono.app.data.app.repository.ValourRepository
import com.noono.app.data.app.repository.util.LocalDate
import com.noono.app.vpn.VpnController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Состояние главного экрана — только реальные данные, без демо-чисел.
 */
data class HomeUiState(
    /** Текущий стрик чистых дней. */
    val cleanDays: Int = 0,
    /** Фаза восстановления (1..3) по длине стрика. */
    val phase: Int = 1,
    /** Доблесть, заработанная сегодня. */
    val valourToday: Int = 0,
    /** Максимум Доблести за день = сумма ставок всех подвигов (100). */
    val valourTarget: Int = DailyDeedType.entries.sumOf { it.valour },
    /** Подвиги сегодня (могут отсутствовать — ещё не созданы). */
    val deeds: List<DailyDeedEntity> = emptyList(),
    /** Ближайший невыполненный подвиг (подсказка «что сделать сегодня»). */
    val nextDeed: DailyDeedType? = DailyDeedType.MORNING_OATH,
    val bestStreak: Int = 0,
    val totalCleanDays: Int = 0,
    val totalRelapses: Int = 0,
    /** Работает ли VPN-блокировщик. */
    val blockerRunning: Boolean = false,
    /** Ближайший орден по прогрессу: «Железной Воли · 12/30»; null — всё получено. */
    val nextOrder: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val valourRepository: ValourRepository,
    private val dailyDeedRepository: DailyDeedRepository,
    private val dayRepository: DayRepository,
    orderRuleEngine: com.noono.app.data.app.rules.OrderRuleEngine,
    vpnController: VpnController,
) : ViewModel() {

    private val today: String = LocalDate.today()

    val uiState: StateFlow<HomeUiState> = combine(
        settingsRepository.observe(),
        valourRepository.observe(),
        dailyDeedRepository.observeForDate(today),
        vpnController.state,
        orderRuleEngine.progress,
    ) { settings, totals, deeds, vpnState, orderProgress ->
        val cleanDays = computeCleanDays(
            streakStart = totals?.currentStreakStart,
            lastRelapse = totals?.lastRelapseDate,
            startDate = settings?.startDate,
        )
        val doneTypes = deeds.filter { it.completed }.map { it.type }.toSet()
        HomeUiState(
            cleanDays = cleanDays,
            phase = phaseFor(cleanDays),
            valourToday = deeds.filter { it.completed }.sumOf { it.valourAwarded },
            deeds = deeds,
            nextDeed = DailyDeedType.entries.firstOrNull { it !in doneTypes },
            bestStreak = totals?.bestStreakDays ?: 0,
            totalCleanDays = totals?.totalCleanDays ?: 0,
            totalRelapses = totals?.totalRelapses ?: 0,
            blockerRunning = vpnState is VpnController.State.Running,
            nextOrder = nextOrderLabel(orderProgress),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    /** Отметить подвиг выполненным (идемпотентно, см. DailyDeedRepository). */
    fun completeDeed(type: DailyDeedType) {
        viewModelScope.launch {
            dailyDeedRepository.complete(today, type)
            if (type == DailyDeedType.MORNING_OATH) {
                // Утренняя клятва = чек-ин дня.
                dayRepository.markClean(today)
            }
        }
    }

    /**
     * Чистых дней подряд (daysBetween ВКЛЮЧИТЕЛЬНЫЙ):
     *  - идёт стрик → от его начала до сегодня;
     *  - был срыв, стрик ещё не начат заново → дней после срыва
     *    (минус день самого срыва: срыв сегодня → 0);
     *  - ни стрика, ни срывов → от даты старта;
     *  - ничего нет (skip onboarding) → 0.
     */
    private fun computeCleanDays(
        streakStart: String?,
        lastRelapse: String?,
        startDate: String?,
    ): Int = when {
        streakStart != null -> LocalDate.daysBetween(streakStart, today)
        lastRelapse != null -> (LocalDate.daysBetween(lastRelapse, today) - 1).coerceAtLeast(0)
        startDate != null -> LocalDate.daysBetween(startDate, today)
        else -> 0
    }

    /** Фазы восстановления: 1 = дни 1–7, 2 = 8–29, 3 = 30+ (пороги совпадают с тирами ордена Стойкости). */
    private fun phaseFor(cleanDays: Int): Int = when {
        cleanDays <= 7 -> 1
        cleanDays <= 29 -> 2
        else -> 3
    }

    /**
     * Подпись ближайшего ордена: самый «близкий к порогу» из незавершённых.
     * Безопасно на пустом списке (движок ещё не успел отработать).
     */
    private fun nextOrderLabel(progress: List<com.noono.app.data.app.rules.OrderProgress>): String? =
        progress
            .filter { it.target != null }
            .maxByOrNull { it.fraction }
            ?.let { "${it.type.displayName} · ${it.progress}/${it.target}" }
}
