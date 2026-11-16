package com.noono.app.ui.halloffame

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.app.entity.OrderEntity
import com.noono.app.data.app.enums.KnightRank
import com.noono.app.data.app.rules.OrderProgress
import com.noono.app.data.app.rules.OrderRuleEngine
import com.noono.app.data.app.repository.KnightRankRepository
import com.noono.app.data.app.repository.OrderRepository
import com.noono.app.data.app.repository.ValourRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Состояние Зала Славы.
 *
 * @property rank текущий ранг (не понижается — анти-стыд);
 * @property totalValour накопленная Доблесть;
 * @property nextRankValour порог следующего ранга; null — максимальный ранг;
 * @property orders прогресс всех орденов (из OrderRuleEngine, реактивно);
 * @property recentAwards свежие вручения (для ленты и анимации).
 */
data class HallUiState(
    val rank: KnightRank = KnightRank.NEWCOMER,
    val totalValour: Int = 0,
    val nextRankValour: Int? = KnightRank.SQUIRE.minValour,
    val orders: List<OrderProgress> = emptyList(),
    val recentAwards: List<OrderEntity> = emptyList(),
) {
    /** Доля прогресса к следующему рангу (0..1); 1 при максимальном. */
    val rankFraction: Float
        get() {
            val next = nextRankValour ?: return 1f
            val prev = rank.minValour
            if (next <= prev) return 1f
            return ((totalValour - prev).toFloat() / (next - prev)).coerceIn(0f, 1f)
        }
}

/**
 * ViewModel Зала Славы. Все данные реальные:
 * ранг и Доблесть — из БД, прогресс орденов — из [OrderRuleEngine].
 */
@HiltViewModel
class HallOfFameViewModel @Inject constructor(
    orderRuleEngine: OrderRuleEngine,
    knightRankRepository: KnightRankRepository,
    valourRepository: ValourRepository,
    orderRepository: OrderRepository,
) : ViewModel() {

    val uiState: StateFlow<HallUiState> = combine(
        orderRuleEngine.progress,
        knightRankRepository.observe(),
        valourRepository.observe(),
        orderRepository.observeCollection(),
    ) { orderProgress, rankEntity, valour, collection ->
        val rank = rankEntity?.currentRank ?: KnightRank.NEWCOMER
        val totalValour = valour?.totalValour ?: 0
        HallUiState(
            rank = rank,
            totalValour = totalValour,
            nextRankValour = rank.next?.minValour,
            orders = orderProgress,
            // Лента вручений: свежие сверху, не более пяти.
            recentAwards = collection
                .sortedByDescending { it.awardedAt }
                .take(5),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HallUiState(),
    )
}
