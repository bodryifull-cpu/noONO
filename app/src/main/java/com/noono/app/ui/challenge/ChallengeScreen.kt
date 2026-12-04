package com.noono.app.ui.challenge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.system.hardmode.HardModeStore
import com.noono.app.system.hardmode.MathChallenge
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoPrimaryButton
import com.noono.app.ui.components.NoonoProgress
import com.noono.app.ui.components.NoonoSecondaryButton
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType

/**
 * Экран «Битва за щит»: чтобы опустить блокировщик, реши [MathChallenge.BATTLE_SIZE]
 * примера подряд, на каждый — [MathChallenge.SECONDS_PER_PROBLEM] секунд.
 *
 * Смысл механики (friction): пауза на счёт пережидает пик тяги, а математика
 * переключает мозг в рациональный режим. Победа — щит опущен на 15 минут
 * с автоподъёмом. Поражение — щит на месте, без морали.
 */
@Composable
fun ChallengeScreen(
    onDone: () -> Unit,
    viewModel: ChallengeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            when (state.result) {
                ChallengeViewModel.Result.NONE -> BattleContent(
                    state = state,
                    onInput = viewModel::setInput,
                    onSubmit = viewModel::submit,
                    onRetreat = onDone,
                )
                ChallengeViewModel.Result.WON -> ResultContent(
                    title = "Победа в битве",
                    text = "Щит опущен на ${HardModeStore.PAUSE_MILLIS / 60_000} минут — " +
                        "потом встанет на стражу сам. Используй это время осознанно.",
                    buttonText = "Вернуться",
                    onDone = onDone,
                )
                ChallengeViewModel.Result.LOST -> ResultContent(
                    title = "Тяга выиграла этот раунд",
                    text = "Щит остаётся на месте — и это хорошо: он защищает тебя. " +
                        "Волна спадёт. Можно переждать её на экране SOS.",
                    buttonText = "Вернуться",
                    onDone = onDone,
                )
            }
        }
    }
}

@Composable
private fun BattleContent(
    state: ChallengeViewModel.ChallengeUiState,
    onInput: (String) -> Unit,
    onSubmit: () -> Unit,
    onRetreat: () -> Unit,
) {
    NoonoLargeTitle(text = "Битва за щит")
    Text(
        text = "Реши ${state.problems.size} примера подряд — щит опустится на 15 минут.",
        style = NoonoType.Callout,
        color = NoonoPalette.SteelDim,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(10.dp))
    NoonoHeraldicDivider()
    Spacer(Modifier.height(24.dp))

    // Прогресс битвы: пример N из M + таймер.
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Пример ${state.index + 1} из ${state.problems.size}",
            style = NoonoType.Caption,
            color = NoonoPalette.Steel,
        )
        Text(
            text = "${state.secondsLeft} сек",
            style = NoonoType.Mono,
            color = if (state.secondsLeft <= 5) NoonoPalette.Burgundy else NoonoPalette.Gold,
        )
    }
    Spacer(Modifier.height(6.dp))
    NoonoProgress(
        value = state.secondsLeft / MathChallenge.SECONDS_PER_PROBLEM.toFloat(),
        color = if (state.secondsLeft <= 5) NoonoPalette.Burgundy else NoonoPalette.Gold,
    )

    Spacer(Modifier.height(24.dp))

    // Сам пример — крупной «высечкой».
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = state.current?.text ?: "",
            style = NoonoType.Display,
            color = NoonoPalette.Ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    Spacer(Modifier.height(16.dp))

    OutlinedTextField(
        value = state.input,
        onValueChange = onInput,
        placeholder = { Text("ответ", style = NoonoType.Callout) },
        singleLine = true,
        isError = state.wrongAnswer,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = NoonoType.Display.copy(textAlign = TextAlign.Center),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = NoonoPalette.Gold,
            unfocusedBorderColor = NoonoPalette.HairlineStrong,
            focusedTextColor = NoonoPalette.Ink,
            unfocusedTextColor = NoonoPalette.Ink,
            errorBorderColor = NoonoPalette.Burgundy,
            cursorColor = NoonoPalette.Gold,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    if (state.wrongAnswer) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Не сходится. Ещё попытка — время идёт.",
            style = NoonoType.Caption,
            color = NoonoPalette.Burgundy,
        )
    }

    Spacer(Modifier.height(20.dp))

    NoonoPrimaryButton(
        text = "Ответить",
        onClick = onSubmit,
        enabled = state.input.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(Modifier.height(12.dp))

    NoonoSecondaryButton(
        text = "Отступить (щит останется)",
        onClick = onRetreat,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ResultContent(
    title: String,
    text: String,
    buttonText: String,
    onDone: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize(),
    ) {
        NoonoCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(12.dp),
            ) {
                Text(
                    text = title,
                    style = NoonoType.Title,
                    color = NoonoPalette.Gold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = text,
                    style = NoonoType.Body,
                    color = NoonoPalette.Steel,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        NoonoPrimaryButton(
            text = buttonText,
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
