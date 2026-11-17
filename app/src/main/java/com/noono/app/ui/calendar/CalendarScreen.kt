package com.noono.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.data.app.enums.DayStatus
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoPlainButton
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Экран «Календарь воина» — месячная сетка пути.
 *
 * Маркеры: 🟢 чистый день · 🔴 ранение · 🟡 отражённая тяга · ⚪ запись дневника.
 * Тап по дню → карточка дня (дозаполнение прошлого). Будущие дни неактивны.
 */
@Composable
fun CalendarScreen(
    onNavigateToDay: (String) -> Unit,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            NoonoLargeTitle(text = "Календарь воина")
            Text(
                text = "Твой путь в клетках времени",
                style = NoonoType.Callout,
                color = NoonoPalette.SteelDim,
            )
            Spacer(Modifier.height(10.dp))
            NoonoHeraldicDivider()
            Spacer(Modifier.height(12.dp))

            // Навигация по месяцам.
            MonthSwitcher(
                month = state.month,
                canGoNext = state.canGoNext,
                onPrev = viewModel::prevMonth,
                onNext = viewModel::nextMonth,
            )

            Spacer(Modifier.height(12.dp))

            // Шапка недели (понедельник — первый).
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { label ->
                    Text(
                        text = label,
                        style = NoonoType.Caption2,
                        color = NoonoPalette.SteelDim,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Сетка: строки по 7 ячеек, всего ≤ 6 строк.
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                state.cells.chunked(7).forEach { week ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        week.forEach { cell ->
                            DayCellView(
                                cell = cell,
                                onClick = { onNavigateToDay(cell.date) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        // Последняя строка может быть короче 7 — добиваем такими же ячейками.
                        repeat(7 - week.size) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(0.9f),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }

            Spacer(Modifier.height(12.dp))

            // Легенда маркеров.
            Legend()
        }
    }
}

@Composable
private fun MonthSwitcher(
    month: YearMonth,
    canGoNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val formatter = rememberMonthFormatter()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        NoonoPlainButton(text = "‹", onClick = onPrev, style = NoonoType.Title)
        Text(
            text = formatter.format(month),
            style = NoonoType.Title,
            color = NoonoPalette.Ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        NoonoPlainButton(
            text = "›",
            onClick = onNext,
            enabled = canGoNext,
            style = NoonoType.Title,
        )
    }
}

@Composable
private fun rememberMonthFormatter() = remember {
    DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault())
}

@Composable
private fun DayCellView(
    cell: DayCell,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dayNumber = cell.dayOfMonth
    val clickable = !cell.isFuture

    // Пустая ячейка ОБЯЗАНА занимать место: иначе в строке остаётся один
    // ребёнок и aspectRatio растягивает его на всю ширину недели.
    if (dayNumber == null) {
        Box(
            modifier = modifier
                .aspectRatio(0.9f)
                .padding(vertical = 6.dp),
        )
        return
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .aspectRatio(0.9f)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (clickable) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = 6.dp),
    ) {
        Text(
            text = "$dayNumber",
            style = NoonoType.Callout,
            color = when {
                cell.isToday -> NoonoPalette.Gold
                cell.isFuture -> NoonoPalette.SteelDim.copy(alpha = 0.5f)
                else -> NoonoPalette.Ink
            },
        )
        Spacer(Modifier.height(4.dp))
        // Маркеры: точки вместо эмодзи — элегантнее и не зависит от шрифта ОС.
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            cell.status?.let { MarkerDot(color = statusColor(it)) }
            if (cell.hasUrge) MarkerDot(color = NoonoPalette.Gold)
            if (cell.hasDiary) MarkerDot(color = NoonoPalette.Steel)
        }
    }
}

@Composable
private fun MarkerDot(color: androidx.compose.ui.graphics.Color) {
    Box(
        Modifier
            .size(5.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun Legend() {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            LegendItem(color = NoonoPalette.Success, label = "чистый")
            LegendItem(color = NoonoPalette.Burgundy, label = "ранение")
            LegendItem(color = NoonoPalette.Gold, label = "тяга отражена")
            LegendItem(color = NoonoPalette.Steel, label = "запись")
        }
    }
}

@Composable
private fun LegendItem(
    color: androidx.compose.ui.graphics.Color,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MarkerDot(color = color)
        Spacer(Modifier.size(6.dp))
        Text(text = label, style = NoonoType.Caption2, color = NoonoPalette.SteelDim)
    }
}

/** Цвет статуса дня — единая точка правды для сетки и карточки дня. */
fun statusColor(status: DayStatus): androidx.compose.ui.graphics.Color = when (status) {
    DayStatus.CLEAN -> NoonoPalette.Success
    DayStatus.RELAPSE -> NoonoPalette.Burgundy
    DayStatus.URGE_WON -> NoonoPalette.Gold
    DayStatus.EMPTY -> NoonoPalette.SteelDim
}
