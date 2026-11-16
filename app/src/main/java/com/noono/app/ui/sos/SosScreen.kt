package com.noono.app.ui.sos

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.ui.palette.NoonoPalette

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
                    emoji = "⚔",
                    title = "Натиск отражён",
                    text = "Волна пережита. Так тренируется сила воли — " +
                        "каждая отражённая тяга делает следующую слабее." +
                        if (state.valourAwarded > 0) "\n+${state.valourAwarded} Доблести" else "",
                    buttonText = "Вернуться на пост",
                    onDone = onDone,
                )
                SosViewModel.Result.LOST -> ResultContent(
                    emoji = "🩹",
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
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = NoonoPalette.Gold,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = "Тяга — как волна: набирает силу, достигает пика и спадает. Дыши.",
        fontSize = 13.sp,
        color = NoonoPalette.Steel,
        textAlign = TextAlign.Center,
    )
    // Признание тяги — первый шаг (КПТ): назвать волну, а не бороться вслепую.
    Text(
        text = "То, что ты здесь — уже признание тяги. Это половина победы.",
        fontSize = 12.sp,
        color = NoonoPalette.Steel.copy(alpha = 0.6f),
        textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(32.dp))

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
        fontSize = 40.sp,
        fontWeight = FontWeight.Bold,
        color = NoonoPalette.Steel,
        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
    )
    Text(
        text = "до спада волны",
        fontSize = 12.sp,
        color = NoonoPalette.Steel.copy(alpha = 0.6f),
    )

    Spacer(Modifier.height(24.dp))

    // HRT (Habit Reversal Training): конкурирующий ответ —
    // телесное действие, перебивающее тягу дофамином «легально».
    HrtSuggestions()

    Spacer(Modifier.height(24.dp))

    Button(
        onClick = onWon,
        colors = ButtonDefaults.buttonColors(
            containerColor = NoonoPalette.Gold,
            contentColor = Color(0xFF1A1A1A),
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        Text("Волна отступила", fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }

    Spacer(Modifier.height(12.dp))

    OutlinedButton(
        onClick = onLost,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = NoonoPalette.Steel),
        border = BorderStroke(1.dp, NoonoPalette.Steel.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Не удержался", fontSize = 14.sp)
    }
}

/**
 * Конкурирующий ответ (HRT): три телесных действия, которые перебивают тягу.
 * Подсказка, не чек-лист — сработало любое одно.
 */
@Composable
private fun HrtSuggestions() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Перебей тягу телом (HRT)",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = NoonoPalette.Steel,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "Тяга живёт в привычке. Дай телу другое действие — волна спадёт быстрее.",
            fontSize = 11.sp,
            color = NoonoPalette.Steel.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        HrtSuggestion(emoji = "🚶", title = "Прогулка", detail = "10 минут на воздухе, без телефона")
        Spacer(Modifier.height(6.dp))
        HrtSuggestion(emoji = "🚿", title = "Холодный душ", detail = "30 секунд — мгновенный сброс возбуждения")
        Spacer(Modifier.height(6.dp))
        HrtSuggestion(emoji = "💪", title = "20 отжиманий", detail = "до лёгкого жжения в мышцах")
    }
}

@Composable
private fun HrtSuggestion(emoji: String, title: String, detail: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(text = emoji, fontSize = 20.sp)
            Spacer(Modifier.size(12.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = NoonoPalette.Steel,
                )
                Text(
                    text = detail,
                    fontSize = 11.sp,
                    color = NoonoPalette.Steel.copy(alpha = 0.6f),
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
                    BorderStroke(2.dp, NoonoPalette.Gold.copy(alpha = 0.5f)),
                    CircleShape,
                ),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = phase.label,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Gold,
            )
            Text(
                text = "$secondsLeft",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Steel,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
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
    emoji: String,
    title: String,
    text: String,
    buttonText: String,
    onDone: () -> Unit,
    secondaryButtonText: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(28.dp),
        ) {
            Text(text = emoji, fontSize = 48.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Gold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = text,
                fontSize = 14.sp,
                color = NoonoPalette.Steel,
                textAlign = TextAlign.Center,
                fontStyle = FontStyle.Italic,
            )
        }
    }

    Spacer(Modifier.height(24.dp))

    Button(
        onClick = onDone,
        colors = ButtonDefaults.buttonColors(
            containerColor = NoonoPalette.Bronze,
            contentColor = Color.White,
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        Text(buttonText, fontSize = 15.sp)
    }

    if (secondaryButtonText != null && onSecondary != null) {
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSecondary,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = NoonoPalette.Steel),
            border = BorderStroke(1.dp, NoonoPalette.Steel.copy(alpha = 0.3f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(secondaryButtonText, fontSize = 14.sp)
        }
    }
}
