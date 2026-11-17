package com.noono.app.ui.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.data.app.enums.DailyDeedType
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoPrimaryButton
import com.noono.app.ui.components.NoonoProgress
import com.noono.app.ui.components.NoonoSecondaryButton
import com.noono.app.ui.components.NoonoStatRow
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType

/**
 * Главный экран — «пост рыцаря».
 *
 * Все данные — реальные, из [HomeViewModel] (Room + VpnController).
 * Дизайн: крупный заголовок как large title у Apple, hero-карточка счётчика,
 * разделы с мелкими стальными подписями, золото — только акцентами.
 *
 * Контент:
 *  1. Счётчик чистых дней + фаза восстановления
 *  2. SOS-кнопка → SosScreen (urge surfing)
 *  3. Доблесть за сегодня (прогресс + список подвигов, тап = выполнить)
 *  4. Статистика: лучший стрик / чистых дней / срывов
 *  5. Блокировщик: реальный статус + переход
 *  6. Честное признание ранения → КПТ-карточка
 */
@Composable
fun HomeScreen(
    onNavigateToBlocker: () -> Unit,
    onNavigateToSos: () -> Unit,
    onNavigateToRelapse: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NoonoPalette.Background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            NoonoLargeTitle(
                text = "Главная",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NoonoDimens.ScreenPadding)
                    .padding(top = 16.dp, bottom = 10.dp),
            )
            NoonoHeraldicDivider(
                modifier = Modifier.padding(horizontal = NoonoDimens.ScreenPadding),
            )
        }
        item { DayCounterCard(cleanDays = state.cleanDays, phase = state.phase) }
        item { SosButton(onClick = onNavigateToSos) }
        // Утренняя клятва — единственный ручной подвиг: отдельный блок.
        item { OathBlock(oathGiven = state.oathGiven, onOath = viewModel::giveOath) }
        item {
            ValourCard(
                valourToday = state.valourToday,
                valourTarget = state.valourTarget,
                deeds = state.deeds,
                nextOrder = state.nextOrder,
            )
        }
        item {
            NoonoSection("Статистика пути") {
                NoonoStatRow(
                    stats = listOf(
                        Triple("Лучший стрик", "${state.bestStreak}", "дн"),
                        Triple("Чистых дней", "${state.totalCleanDays}", "дн"),
                        Triple("Срывов", "${state.totalRelapses}", ""),
                    ),
                )
            }
        }
        item { BlockerCard(running = state.blockerRunning, onNavigateToBlocker = onNavigateToBlocker) }
        // Аналитика и настройки — компактные вторичные входы.
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 6.dp),
            ) {
                NoonoSecondaryButton(
                    text = "Аналитика",
                    onClick = onNavigateToAnalytics,
                    modifier = Modifier.weight(1f),
                )
                NoonoSecondaryButton(
                    text = "Настройки",
                    onClick = onNavigateToSettings,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item { HonestRelapseButton(onClick = onNavigateToRelapse) }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** Заголовок раздела + карточка-обёртка — единый ритм экрана. */
@Composable
private fun NoonoSection(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 6.dp),
    ) {
        Text(
            text = title,
            style = NoonoType.Caption,
            color = NoonoPalette.SteelDim,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        NoonoCard { content() }
    }
}

// ──────────────────────────────────────────────────────────────────────
// 1. Счётчик дней (hero)
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun DayCounterCard(cleanDays: Int, phase: Int) {
    NoonoCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 6.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        ) {
            Text(
                text = "ЧИСТЫХ ДНЕЙ",
                style = NoonoType.Caption,
                color = NoonoPalette.SteelDim,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$cleanDays",
                style = NoonoType.Display,
                color = NoonoPalette.Ink,
            )
            Spacer(Modifier.height(10.dp))
            NoonoHeraldicDivider(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Фаза восстановления · $phase",
                style = NoonoType.Callout,
                color = NoonoPalette.Gold,
            )
            // Поддерживающее микрокопи — только на старте, дальше не нужно.
            if (phase == 1) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Первые семь дней — самые сложные. Ты не один.",
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// 2. SOS-кнопка → экран urge surfing
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun SosButton(onClick: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "sos-pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale",
    )

    // Щит-баклер: стальное кольцо, диск с углями в центре (радиальный градиент).
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 20.dp),
    ) {
        // Внешнее кольцо-пульс
        Box(
            modifier = Modifier
                .size(124.dp)
                .scale(scale)
                .clip(CircleShape)
                .border(1.dp, NoonoPalette.SteelDim.copy(alpha = 0.6f), CircleShape),
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(100.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(NoonoPalette.Burgundy, NoonoPalette.DeepBlue),
                    ),
                )
                // Гравированный обод: двойная тонкая кромка.
                .border(1.dp, NoonoPalette.EdgeHighlight, CircleShape)
                .padding(5.dp)
                .border(1.dp, NoonoPalette.HairlineStrong, CircleShape)
                .semantics { role = Role.Button }
                .clickable(onClick = onClick),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize(),
            ) {
                Text(
                    text = "SOS",
                    style = NoonoType.Title,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "переждать волну",
                    style = NoonoType.Caption2,
                    color = Color.White.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// 3. Утренняя клятва — единственный ручной подвиг (чек-ин дня)
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun OathBlock(oathGiven: Boolean, onOath: () -> Unit) {
    NoonoSection("Утренняя клятва") {
        if (!oathGiven) {
            NoonoPrimaryButton(
                text = "Дать клятву",
                onClick = onOath,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Ручной чек-ин дня: отметь, что ты в строю. +10 Доблести.",
                style = NoonoType.Caption2,
                color = NoonoPalette.SteelDim,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(NoonoPalette.Success.copy(alpha = 0.2f))
                        .border(1.5.dp, NoonoPalette.Success, CircleShape),
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(NoonoPalette.Success),
                    )
                }
                Spacer(Modifier.size(12.dp))
                Text(
                    text = "Клятва дана · +10 Доблести",
                    style = NoonoType.Body,
                    color = NoonoPalette.Steel,
                )
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// 4. Доблесть за сегодня: прогресс + автоматические подвиги (только просмотр)
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun ValourCard(
    valourToday: Int,
    valourTarget: Int,
    deeds: List<com.noono.app.data.app.entity.DailyDeedEntity>,
    nextOrder: String?,
) {
    NoonoSection("Доблесть сегодня") {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Набрано",
                style = NoonoType.Callout,
                color = NoonoPalette.Steel,
            )
            Text(
                // Цель — сумма ставок ВСЕХ подвигов (100), не константа.
                text = "$valourToday / $valourTarget",
                style = NoonoType.Mono,
                color = NoonoPalette.Gold,
            )
        }

        Spacer(Modifier.height(10.dp))
        NoonoProgress(value = if (valourTarget > 0) valourToday / valourTarget.toFloat() else 0f)

        Spacer(Modifier.height(12.dp))

        // Автоматические подвиги: начисляются сами (SOS, дневник, разбор
        // срыва, ночь без срыва) — здесь только статус, без тапов.
        DailyDeedType.entries
            .filter { it != DailyDeedType.MORNING_OATH }
            .forEach { type ->
                val completed = deeds.any { it.type == type && it.completed }
                AutoDeedRow(type = type, completed = completed)
            }

        nextOrder?.let {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Ближайший орден: $it",
                style = NoonoType.Caption2,
                color = NoonoPalette.Gold,
            )
        }
    }
}

@Composable
private fun AutoDeedRow(
    type: DailyDeedType,
    completed: Boolean,
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Отметка — нарисованный кружок, а не символ: чище, элегантнее.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        if (completed) NoonoPalette.Success.copy(alpha = 0.2f) else Color.Transparent,
                    )
                    .border(
                        1.5.dp,
                        if (completed) NoonoPalette.Success else NoonoPalette.SteelDim,
                        CircleShape,
                    ),
            ) {
                if (completed) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(NoonoPalette.Success),
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Column {
                Text(
                    text = type.displayName,
                    style = NoonoType.Body,
                    color = if (completed) NoonoPalette.Steel else NoonoPalette.Ink,
                )
                Text(
                    text = if (completed) "+${type.valour} · выполнен" else "${type.description} · авто",
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                )
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// 4. Блокировщик (реальный статус)
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun BlockerCard(running: Boolean, onNavigateToBlocker: () -> Unit) {
    NoonoSection("Щит") {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Блокировщик",
                style = NoonoType.Headline,
                color = NoonoPalette.Ink,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (running) NoonoPalette.Success else NoonoPalette.SteelDim,
                        ),
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = if (running) "активен" else "спит",
                    style = NoonoType.Callout,
                    color = if (running) NoonoPalette.Success else NoonoPalette.SteelDim,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        NoonoSecondaryButton(
            text = if (running) "К настройкам щита" else "Поднять щит",
            onClick = onNavigateToBlocker,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ──────────────────────────────────────────────────────────────────────
// 5. Честное признание ранения → КПТ-карточка срыва
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun HonestRelapseButton(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 6.dp),
    ) {
        NoonoSecondaryButton(
            text = "Отметить ранение",
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Без стыда: ранение в бою — это данные, а не приговор",
            style = NoonoType.Caption2,
            color = NoonoPalette.SteelDim,
            textAlign = TextAlign.Center,
        )
    }
}
