package com.noono.app.ui.sos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoPrimaryButton
import com.noono.app.ui.components.NoonoSecondaryButton
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType

/**
 * SOS-экран (urge surfing): таймер волны тяги + дыхание 4-4-6 + HRT-предложения.
 *
 * Анти-стыд:
 *  - победа награждается («Отражённый натиск», +25 Доблести);
 *  - поражение = «ранение в бою»: заслуги не отбираются, без морали.
 */
@Composable
fun SosScreen(
    viewModel: SosViewModel = hiltViewModel(),
    onDone: () -> Unit,
    onNavigateToRelapse: (Long) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            when (state.result) {
                SosViewModel.Result.NONE -> TimerContent(
                    state = state,
                    onWon = { viewModel.finish(coped = true) },
                    onLost = { viewModel.finish(coped = false) },
                )
                SosViewModel.Result.WON -> ResultContent(
                    title = "Натиск отражён",
                    text = "Волна пережита. Так тренируется сила воли — " +
                        "каждая отражённая тяга делает следующую слабее." +
                        if (state.valourAwarded > 0) "\n+${state.valourAwarded} Доблести" else "",
                    buttonText = "Вернуться на пост",
                    onDone = onDone,
                )
                SosViewModel.Result.LOST -> ResultContent(
                    title = "Ранение — не поражение",
                    text = "Срыв зафиксирован как ранение в бою. " +
                        "Доблесть, ордена и ранг остаются при тебе. " +
                        "Когда будешь готов — разбери триггер в карточке ранения: " +
                        "это работает лучше самокритики.",
                    buttonText = "Вернуться на пост",
                    onDone = onDone,
                    // КПТ-дозаполнение: срыв-заглушка уже создана, добиваем ABC-данные.
                    secondaryButtonText = if (state.relapseId != null) {
                        "Дозаполнить карточку ранения"
                    } else {
                        null
                    },
                    onSecondary = { state.relapseId?.let(onNavigateToRelapse) },
                )
            }
        }
    }
}

@Composable
private fun TimerContent(
    state: SosViewModel.SosUiState,
    onWon: () -> Unit,
    onLost: () -> Unit,
) {
    Text(
        text = "Пережди волну",
        style = NoonoType.LargeTitle,
        color = NoonoPalette.Ink,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = "Тяга — как волна: набирает силу, достигает пика и спадает. Дыши.",
        style = NoonoType.Callout,
        color = NoonoPalette.Steel,
        textAlign = TextAlign.Center,
    )
    // Признание тяги — первый шаг (КПТ): назвать волну, а не бороться вслепую.
    Text(
        text = "То, что ты здесь — уже признание тяги. Это половина победы.",
        style = NoonoType.Caption,
        color = NoonoPalette.SteelDim,
        textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(28.dp))

    BreathCircle(
        phase = state.breathPhase,
        secondsLeft = state.breathSecondsLeft,
    )

    Spacer(Modifier.height(24.dp))

    // Общий обратный отсчёт
    val mm = state.remainingSeconds / 60
    val ss = state.remainingSeconds % 60
    Text(
        text = "%d:%02d".format(mm, ss),
        style = NoonoType.Display,
        color = NoonoPalette.Ink,
    )
    Text(
        text = "до спада волны",
        style = NoonoType.Caption,
        color = NoonoPalette.SteelDim,
    )

    Spacer(Modifier.height(24.dp))

    // HRT (Habit Reversal Training): конкурирующий ответ —
    // телесное действие, перебивающее тягу дофамином «легально».
    HrtSuggestions()

    Spacer(Modifier.height(24.dp))

    NoonoPrimaryButton(
        text = "Волна отступила",
        onClick = onWon,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(Modifier.height(12.dp))

    NoonoSecondaryButton(
        text = "Не удержался",
        onClick = onLost,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Конкурирующий ответ (HRT): три телесных действия, которые перебивают тягу.
 * Подсказка, не чек-лист — сработало любое одно.
 */
@Composable
private fun HrtSuggestions() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Перебей тягу телом",
            style = NoonoType.Headline,
            color = NoonoPalette.Ink,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "HRT: тяга живёт в привычке. Дай телу другое действие — волна спадёт быстрее.",
            style = NoonoType.Caption,
            color = NoonoPalette.SteelDim,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        HrtSuggestion(emoji = "🚶", title = "Прогулка", detail = "10 минут на воздухе, без телефона")
        Spacer(Modifier.height(8.dp))
        HrtSuggestion(emoji = "🚿", title = "Холодный душ", detail = "30 секунд — мгновенный сброс возбуждения")
        Spacer(Modifier.height(8.dp))
        HrtSuggestion(emoji = "💪", title = "20 отжиманий", detail = "до лёгкого жжения в мышцах")
    }
}

@Composable
private fun HrtSuggestion(emoji: String, title: String, detail: String) {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = emoji, fontSize = 20.sp)
            Spacer(Modifier.size(12.dp))
            Column {
                Text(
                    text = title,
                    style = NoonoType.Callout,
                    color = NoonoPalette.Ink,
                )
                Text(
                    text = detail,
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                )
            }
        }
    }
}

/** Круг дыхания: растёт на вдохе, держится на задержке, спадает на выдохе. */
@Composable
private fun BreathCircle(
    phase: SosViewModel.BreathPhase,
    secondsLeft: Int,
) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(180.dp)
                .scale(breathScale(phase, secondsLeft))
                .clip(CircleShape)
                .background(NoonoPalette.DeepBlue.copy(alpha = 0.35f))
                .border(
                    width = 1.dp,
                    color = NoonoPalette.Gold.copy(alpha = 0.5f),
                    shape = CircleShape,
                ),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = phase.label,
                style = NoonoType.Headline,
                color = NoonoPalette.Gold,
            )
            Text(
                text = "$secondsLeft",
                style = NoonoType.Display,
                color = NoonoPalette.Ink,
            )
        }
    }
}

/** Плавный рост на вдохе, статика на задержке, спад на выдохе. */
private fun breathScale(
    phase: SosViewModel.BreathPhase,
    secondsLeft: Int,
): Float = when (phase) {
    SosViewModel.BreathPhase.INHALE -> 1f + 0.15f * (1f - secondsLeft / phase.seconds.toFloat())
    SosViewModel.BreathPhase.HOLD -> 1.15f
    SosViewModel.BreathPhase.EXHALE -> 1.15f - 0.15f * (1f - secondsLeft / phase.seconds.toFloat())
}

@Composable
private fun ResultContent(
    title: String,
    text: String,
    buttonText: String,
    onDone: () -> Unit,
    secondaryButtonText: String? = null,
    onSecondary: (() -> Unit)? = null,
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

    if (secondaryButtonText != null && onSecondary != null) {
        Spacer(Modifier.height(12.dp))
        NoonoSecondaryButton(
            text = secondaryButtonText,
            onClick = onSecondary,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
