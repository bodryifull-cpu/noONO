package com.noono.app.ui.challenge

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.system.hardmode.HardModeStore
import com.noono.app.system.hardmode.MathChallenge
import com.noono.app.vpn.VpnController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * ViewModel «Битвы за щит» (Hard Mode): 3 математических примера подряд,
 * на каждый — 20 секунд. Победа опускает щит на 15 минут (с автоподъёмом
 * при следующем запуске приложения), поражение оставляет щит на месте.
 *
 * Анти-стыд: поражение — «тяга выиграла раунд», без морали и потерь.
 */
@HiltViewModel
class ChallengeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vpnController: VpnController,
) : ViewModel() {

    enum class Result { NONE, WON, LOST }

    data class ChallengeUiState(
        val problems: List<MathChallenge.Problem> = emptyList(),
        val index: Int = 0,
        val input: String = "",
        val secondsLeft: Int = MathChallenge.SECONDS_PER_PROBLEM,
        val wrongAnswer: Boolean = false,
        val result: Result = Result.NONE,
    ) {
        val current: MathChallenge.Problem? get() = problems.getOrNull(index)
    }

    private val _uiState = MutableStateFlow(ChallengeUiState())
    val uiState: StateFlow<ChallengeUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var finished = false

    init {
        val problems = MathChallenge.generateBattle()
        _uiState.value = ChallengeUiState(problems = problems)
        startTimer()
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000)
                val left = _uiState.value.secondsLeft - 1
                if (left <= 0) {
                    lose() // время вышло — тяга выиграла раунд
                    break
                }
                _uiState.value = _uiState.value.copy(secondsLeft = left)
            }
        }
    }

    fun setInput(value: String) {
        // Только цифры и минус, ограничение длины — защита от мусора.
        val filtered = value.filterIndexed { i, c -> c.isDigit() || (c == '-' && i == 0) }.take(7)
        _uiState.value = _uiState.value.copy(input = filtered, wrongAnswer = false)
    }

    fun submit() {
        val s = _uiState.value
        if (s.result != Result.NONE) return
        val problem = s.current ?: return
        val answer = s.input.toIntOrNull()
        if (answer == null || answer != problem.answer) {
            // Неверный ответ — не мгновенное поражение: шанс исправиться,
            // пока идёт таймер (трение уже создано).
            _uiState.value = s.copy(wrongAnswer = true)
            return
        }
        val nextIndex = s.index + 1
        if (nextIndex >= s.problems.size) {
            win()
        } else {
            _uiState.value = s.copy(
                index = nextIndex,
                input = "",
                secondsLeft = MathChallenge.SECONDS_PER_PROBLEM,
                wrongAnswer = false,
            )
            startTimer()
        }
    }

    private fun win() {
        if (finished) return
        finished = true
        timerJob?.cancel()
        viewModelScope.launch {
            // Победа: пауза 15 минут + опускаем щит.
            HardModeStore.setPauseUntil(
                context,
                System.currentTimeMillis() + HardModeStore.PAUSE_MILLIS,
            )
            vpnController.stopBlockerService()
            _uiState.value = _uiState.value.copy(result = Result.WON)
        }
    }

    private fun lose() {
        if (finished) return
        finished = true
        timerJob?.cancel()
        _uiState.value = _uiState.value.copy(result = Result.LOST)
    }

    override fun onCleared() {
        timerJob?.cancel()
    }
}
