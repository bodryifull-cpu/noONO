package com.noono.app.ui.sos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.app.enums.DailyDeedType
import com.noono.app.data.app.repository.DailyDeedRepository
import com.noono.app.data.app.repository.UrgeRepository
import com.noono.app.data.app.repository.util.LocalDate
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * ViewModel SOS-таймера (urge surfing).
 *
 * Механика:
 *  - 10 минут общего таймера — пик тяги физиологически проходит за это время;
 *  - дыхание 4-4-6 (вдох 4с → задержка 4с → выдох 6с) — снижает возбуждение;
 *  - «Волна отступила» → urge(coped=true) + подвиг «Отражённый натиск» (+25);
 *  - «Не удержался» → urge(coped=false), UrgeRepository сам создаст карточку
 *    срыва (ранение, без стигмы); Доблесть и ордена НЕ отбираются;
 *  - дожил до конца таймера → автоматически coped=true.
 */
@HiltViewModel
class SosViewModel @Inject constructor(
    private val urgeRepository: UrgeRepository,
    private val dailyDeedRepository: DailyDeedRepository,
) : ViewModel() {

    enum class BreathPhase(val label: String, val seconds: Int) {
        INHALE("Вдох", 4),
        HOLD("Задержка", 4),
        EXHALE("Выдох", 6),
    }

    enum class Result { NONE, WON, LOST }

    data class SosUiState(
        val remainingSeconds: Int = TOTAL_SECONDS,
        val breathPhase: BreathPhase = BreathPhase.INHALE,
        val breathSecondsLeft: Int = BreathPhase.INHALE.seconds,
        val result: Result = Result.NONE,
        val valourAwarded: Int = 0,
        /** id срыва-заглушки, созданного при «не удержался» — для дозаполнения КПТ. */
        val relapseId: Long? = null,
    )

    companion object {
        const val TOTAL_SECONDS = 10 * 60 // 10 минут
        private const val BREATH_CYCLE = 14 // 4 + 4 + 6
    }

    private val _uiState = MutableStateFlow(SosUiState())
    val uiState: StateFlow<SosUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var elapsedSeconds = 0
    private var recorded = false

    init {
        startTimer()
    }

    private fun startTimer() {
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000)
                elapsedSeconds++
                val remaining = TOTAL_SECONDS - elapsedSeconds
                if (remaining <= 0) {
                    // Дожил до конца волны — победа.
                    finish(coped = true)
                    break
                }
                _uiState.value = _uiState.value.copy(
                    remainingSeconds = remaining,
                    breathPhase = breathPhaseAt(elapsedSeconds),
                    breathSecondsLeft = breathSecondsLeftAt(elapsedSeconds),
                )
            }
        }
    }

    /** Фаза дыхания по секунде внутри 14-секундного цикла (4-4-6). */
    private fun breathPhaseAt(elapsed: Int): BreathPhase = when (val t = elapsed % BREATH_CYCLE) {
        in 0..3 -> BreathPhase.INHALE
        in 4..7 -> BreathPhase.HOLD
        else -> BreathPhase.EXHALE
    }

    /** Сколько секунд осталось в текущей фазе дыхания. */
    private fun breathSecondsLeftAt(elapsed: Int): Int {
        val within = elapsed % BREATH_CYCLE
        return when (breathPhaseAt(elapsed)) {
            BreathPhase.INHALE -> BreathPhase.INHALE.seconds - within
            BreathPhase.HOLD -> BreathPhase.HOLD.seconds - (within - 4)
            BreathPhase.EXHALE -> BreathPhase.EXHALE.seconds - (within - 8)
        }
    }

    /**
     * Завершить сессию. Идемпотентно: повторные вызовы игнорируются.
     */
    fun finish(coped: Boolean) {
        if (recorded) return
        recorded = true
        timerJob?.cancel()
        viewModelScope.launch {
            val record = urgeRepository.record(
                datetime = System.currentTimeMillis(),
                coped = coped,
                usedSos = true,
                durationSeconds = elapsedSeconds,
                triggerWord = null,
            )
            if (coped) {
                // Подвиг «Отражённый натиск» +25 (идемпотентно, UNIQUE(date, type)).
                val awarded = dailyDeedRepository.complete(
                    LocalDate.today(),
                    DailyDeedType.REPELLED_ASSAULT,
                )
                _uiState.value = _uiState.value.copy(
                    result = Result.WON,
                    valourAwarded = if (awarded) DailyDeedType.REPELLED_ASSAULT.valour else 0,
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    result = Result.LOST,
                    relapseId = record.relapseId,
                )
            }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
    }
}
