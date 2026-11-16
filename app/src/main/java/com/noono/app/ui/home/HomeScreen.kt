package com.noono.app.ui.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.data.app.enums.DailyDeedType
import com.noono.app.ui.palette.NoonoPalette

/**
 * Главный экран приложения — «Дом рыцаря».
 *
 * Все данные — реальные, из [HomeViewModel] (Room + VpnController).
 *
 * Контент:
 *  1. Счётчик чистых дней + фаза восстановления
 *  2. Большая SOS-кнопка → SosScreen (urge surfing)
 *  3. Доблесть за сегодня (прогресс + список подвигов, тап = выполнить)
 *  4. Статистика: лучший стрик / чистых дней / срывов
 *  5. Блокировщик: реальный статус + переход
 */
@Composable
fun HomeScreen(
    onNavigateToBlocker: () -> Unit,
    onNavigateToSos: () -> Unit,
    onNavigateToRelapse: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NoonoPalette.Background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item { DayCounterCard(cleanDays = state.cleanDays, phase = state.phase) }
        item { SosButton(onClick = onNavigateToSos) }
        item {
            ValourCard(
                valourToday = state.valourToday,
                valourTarget = state.valourTarget,
                deeds = state.deeds,
                nextDeed = state.nextDeed,
                onDeedClick = viewModel::completeDeed,
            )
        }
        item {
            StatisticsCard(
                bestStreak = state.bestStreak,
                totalCleanDays = state.totalCleanDays,
                totalRelapses = state.totalRelapses,
            )
        }
        // Честное признание без SOS: короткая КПТ-карточка ранения.
        item { HonestRelapseButton(onClick = onNavigateToRelapse) }
        item {
            BlockerCard(
                running = state.blockerRunning,
                onNavigateToBlocker = onNavigateToBlocker,
            )
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

// ──────────────────────────────────────────────────────────────────────
// 1. Счётчик дней
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun DayCounterCard(cleanDays: Int, phase: Int) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(0),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
        ) {
            Text(text = "🏰", fontSize = 32.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "День",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = NoonoPalette.Steel,
            )
            Text(
                text = "$cleanDays",
                fontSize = 56.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Gold,
            )
            Text(
                text = "чистых дней",
                fontSize = 14.sp,
                color = NoonoPalette.Steel,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Восстановление: Фаза $phase",
                fontSize = 13.sp,
                color = NoonoPalette.Steel.copy(alpha = 0.7f),
                fontStyle = FontStyle.Italic,
            )
            // Поддерживающее микрокопи — только на старте, дальше не нужно.
            if (phase == 1) {
                Text(
                    text = "«Первые 7 дней — самые сложные. Ты не один.»",
                    fontSize = 11.sp,
                    color = NoonoPalette.Steel.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// 1½. Честное признание ранения (без SOS) → КПТ-карточка срыва
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun HonestRelapseButton(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp),
    ) {
        OutlinedButton(
            onClick = onClick,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = NoonoPalette.Steel),
            border = BorderStroke(1.dp, NoonoPalette.Steel.copy(alpha = 0.3f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("🩹 Честно отметить ранение", fontSize = 14.sp)
        }
        Text(
            text = "Без стыда: ранение в бою — это данные, а не приговор",
            fontSize = 11.sp,
            color = NoonoPalette.Steel.copy(alpha = 0.5f),
            textAlign = TextAlign.Center,
        )
    }
}

// ──────────────────────────────────────────────────────────────────────
// 2. SOS-кнопка (пульсирующая) → экран urge surfing
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun SosButton(onClick: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "sos-pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 20.dp),
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(NoonoPalette.Burgundy.copy(alpha = 0.3f)),
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(NoonoPalette.Burgundy)
                .border(
                    border = BorderStroke(3.dp, NoonoPalette.Burgundy.copy(alpha = 0.6f)),
                    shape = CircleShape,
                )
                .semantics { role = Role.Button }
                .clickable(onClick = onClick),
        ) {
            Text(
                text = "🛡 SOS 🛡",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// 3. Доблесть за сегодня
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun ValourCard(
    valourToday: Int,
    valourTarget: Int,
    deeds: List<com.noono.app.data.app.entity.DailyDeedEntity>,
    nextDeed: DailyDeedType?,
    onDeedClick: (DailyDeedType) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "⚔ Доблесть сегодня",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = NoonoPalette.Gold,
                )
                Text(
                    // Цель — сумма ставок ВСЕХ подвигов (100), не константа.
                    text = "$valourToday / $valourTarget",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NoonoPalette.Steel,
                )
            }

            Spacer(Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { if (valourTarget > 0) valourToday / valourTarget.toFloat() else 0f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = NoonoPalette.Gold,
                trackColor = NoonoPalette.SurfaceVariant,
            )

            Spacer(Modifier.height(16.dp))

            // Все 5 подвигов из enum; выполненность — из БД.
            DailyDeedType.entries.forEach { type ->
                val completed = deeds.any { it.type == type && it.completed }
                DeedRow(
                    type = type,
                    completed = completed,
                    onClick = { if (!completed) onDeedClick(type) },
                )
            }

            nextDeed?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Ближайший подвиг: ${it.displayName} (+${it.valour})",
                    fontSize = 12.sp,
                    color = NoonoPalette.Steel.copy(alpha = 0.6f),
                    fontStyle = FontStyle.Italic,
                )
            }
        }
    }
}

@Composable
private fun DeedRow(
    type: DailyDeedType,
    completed: Boolean,
    onClick: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = type.displayName,
                fontSize = 13.sp,
                color = if (completed) NoonoPalette.Success else NoonoPalette.Steel.copy(alpha = 0.7f),
            )
            Text(
                text = "+${type.valour}",
                fontSize = 11.sp,
                color = NoonoPalette.Steel.copy(alpha = 0.5f),
            )
        }
        Text(
            text = if (completed) "✓" else "○",
            fontSize = 14.sp,
            color = if (completed) NoonoPalette.Success else NoonoPalette.Steel.copy(alpha = 0.4f),
        )
    }
}

// ──────────────────────────────────────────────────────────────────────
// 4. Статистика (реальная)
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun StatisticsCard(
    bestStreak: Int,
    totalCleanDays: Int,
    totalRelapses: Int,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            StatItem("Лучший стрик", "$bestStreak", "дней")
            StatItem("Чистых", "$totalCleanDays", "дней")
            StatItem("Срывов", "$totalRelapses", "")
        }
    }
}

@Composable
private fun StatItem(label: String, value: String, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = NoonoPalette.Gold,
        )
        Text(text = label, fontSize = 11.sp, color = NoonoPalette.Steel)
        if (unit.isNotBlank()) {
            Text(
                text = unit,
                fontSize = 10.sp,
                color = NoonoPalette.Steel.copy(alpha = 0.6f),
            )
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// 5. Блокировщик (реальный статус)
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun BlockerCard(running: Boolean, onNavigateToBlocker: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "🛡 Блокировщик",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = NoonoPalette.Steel,
                )
                Text(
                    text = if (running) "● АКТИВЕН" else "● СПИТ",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (running) NoonoPalette.Success else NoonoPalette.Steel.copy(alpha = 0.5f),
                )
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = onNavigateToBlocker,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NoonoPalette.Bronze,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (running) "К настройкам щита" else "Поднять щит")
            }
        }
    }
}
