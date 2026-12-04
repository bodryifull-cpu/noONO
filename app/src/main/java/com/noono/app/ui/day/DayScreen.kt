package com.noono.app.ui.day

import androidx.compose.foundation.background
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.data.app.enums.DayStatus
import com.noono.app.ui.calendar.statusColor
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoChip
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoSecondaryButton
import com.noono.app.ui.components.NoonoSectionLabel
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Карточка дня: статус, настроение, ранения, тяги, записи дневника.
 *
 * Дозаполнение прошлого: отметить чистым днём, записать ранение,
 * поставить настроение. Будущие дни — только просмотр (событий нет).
 */
@Composable
fun DayScreen(
    onNavigateBack: () -> Unit,
    onNavigateToNewRelapse: (String) -> Unit,
    onNavigateToEditRelapse: (Long) -> Unit,
    viewModel: DayViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        if (state.invalidDate) {
            InvalidDateContent(onBack = onNavigateBack)
            return@Surface
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            Header(date = state.date)
            Spacer(Modifier.height(16.dp))

            // Статус дня.
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusColor(state.status)),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = statusText(state),
                        style = NoonoType.Headline,
                        color = NoonoPalette.Ink,
                    )
                }
            }

            // Дозаполнение — только для прошедших дней.
            if (!state.isFuture) {
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))

                NoonoCard(modifier = Modifier.fillMaxWidth()) {
                    NoonoSectionLabel(text = "Дозаполнение")
                    Spacer(Modifier.height(10.dp))

                    if (state.status != DayStatus.CLEAN && state.status != DayStatus.RELAPSE) {
                        NoonoSecondaryButton(
                            text = "Отметить чистым днём",
                            onClick = viewModel::markClean,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    NoonoSecondaryButton(
                        text = "Записать ранение",
                        onClick = { onNavigateToNewRelapse(state.date) },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Настроение дня",
                        style = NoonoType.Callout,
                        color = NoonoPalette.Steel,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row {
                        repeat(5) { index ->
                            val v = index + 1
                            NoonoChip(
                                label = "$v",
                                selected = state.mood == v,
                                onClick = {
                                    viewModel.setMood(if (state.mood == v) null else v)
                                },
                                selectedColor = NoonoPalette.Steel,
                            )
                            if (v < 5) Spacer(Modifier.size(6.dp))
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))
                Text(
                    text = "Этот день ещё не наступил — заполнить его нельзя.",
                    style = NoonoType.Callout,
                    color = NoonoPalette.SteelDim,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Ранения.
            if (state.relapses.isNotEmpty()) {
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))
                Section("Ранения") {
                    state.relapses.forEach { relapse ->
                        NoonoCard(
                            onClick = { onNavigateToEditRelapse(relapse.id) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = formatTime(relapse.datetime),
                                    style = NoonoType.Mono,
                                    color = NoonoPalette.Gold,
                                )
                                Spacer(Modifier.size(10.dp))
                                relapse.urgeIntensity?.let {
                                    Text(
                                        text = "тяга $it/10",
                                        style = NoonoType.Caption2,
                                        color = NoonoPalette.SteelDim,
                                    )
                                }
                            }
                            if (relapse.tagsCsv.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = relapse.tagsCsv.split(',')
                                        .map { com.noono.app.data.app.rules.TriggerDictionary.displayName(it.trim()) }
                                        .joinToString(" · "),
                                    style = NoonoType.Caption,
                                    color = NoonoPalette.Steel,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            // Тяги.
            if (state.urges.isNotEmpty()) {
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))
                Section("Тяги") {
                    state.urges.forEach { urge ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .padding(vertical = 6.dp),
                        ) {
                            Text(
                                text = formatTime(urge.datetime),
                                style = NoonoType.Mono,
                                color = NoonoPalette.Steel,
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(
                                text = if (urge.coped) "отражена" else "сорвался",
                                style = NoonoType.Callout,
                                color = if (urge.coped) {
                                    NoonoPalette.Success
                                } else {
                                    NoonoPalette.Burgundy
                                },
                            )
                        }
                    }
                }
            }

            // Записи дневника.
            if (state.diary.isNotEmpty()) {
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))
                Section("Записи дневника") {
                    state.diary.forEach { entry ->
                        NoonoCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = formatTime(entry.datetime),
                                style = NoonoType.Mono,
                                color = NoonoPalette.SteelDim,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = entry.text,
                                style = NoonoType.Body,
                                color = NoonoPalette.Ink,
                                maxLines = 4,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            if (state.relapses.isEmpty() && state.urges.isEmpty() && state.diary.isEmpty()) {
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))
                Text(
                    text = if (state.status == DayStatus.CLEAN) {
                        "Чистый день. Ровно так и выглядит победа."
                    } else {
                        "Событий нет. День можно дозаполнить выше."
                    },
                    style = NoonoType.Callout,
                    color = NoonoPalette.SteelDim,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Заголовок с датой. */
@Composable
private fun Header(date: String) {
    val formatter = rememberDateFormatter()
    // java.time.LocalDate парсит YYYY-MM-DD без TZ-сдвигов (в отличие от
    // Instant.parse("…T00:00:00Z") + atZone, который уезжает на день назад).
    val formatted = remember(date) {
        runCatching { java.time.LocalDate.parse(date).format(formatter) }.getOrDefault(date)
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        NoonoLargeTitle(text = formatted)
        Spacer(Modifier.height(10.dp))
        NoonoHeraldicDivider()
    }
}

@Composable
private fun rememberDateFormatter() = remember {
    DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault())
}

/** Раздел с подписью. */
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = NoonoType.Caption,
            color = NoonoPalette.SteelDim,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        content()
    }
}

@Composable
private fun InvalidDateContent(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(NoonoDimens.ScreenPadding),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Некорректная дата",
            style = NoonoType.Title,
            color = NoonoPalette.Ink,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Эта ссылка повреждена. Вернись в календарь.",
            style = NoonoType.Callout,
            color = NoonoPalette.SteelDim,
        )
        Spacer(Modifier.height(16.dp))
        NoonoSecondaryButton(text = "Назад", onClick = onBack)
    }
}

private fun statusText(state: DayUiState): String = when (state.status) {
    DayStatus.CLEAN -> "Чистый день"
    DayStatus.RELAPSE -> "Ранение"
    DayStatus.URGE_WON -> "Тяга отражена"
    DayStatus.EMPTY -> if (state.isFuture) "День ещё не наступил" else "День не отмечен"
}

private fun formatTime(epochMillis: Long): String =
    DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
