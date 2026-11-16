package com.noono.app.ui.sos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
 * SOS-экран (urge surfing): таймер волны тяги + дыхание 4-7-8.
 *
 * Анти-стыд:
 *  - победа награждается («Отражённый натиск», +25 Доблести);
 *  - поражение = «ранение в бою»: заслуги не отбираются, без морали.
 */
@Composable
fun SosScreen(
    viewModel: SosViewModel = hiltViewModel(),
    onDone: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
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
                        "Когда будешь готов — разбери триггер в календаре: " +
                        "это работает лучше самокритики.",
                    buttonText = "Вернуться на пост",
                    onDone = onDone,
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

    Spacer(Modifier.height(32.dp))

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
}
