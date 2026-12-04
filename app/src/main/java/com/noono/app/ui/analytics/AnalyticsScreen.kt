package com.noono.app.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.data.app.rules.AnalyticsEngine
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoProgress
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType
import java.util.Locale

/**
 * Аналитика пути (rule-based, БЕЗ ИИ):
 * топ-триггеры, тепловая карта «день × время», динамика недель,
 * ассоциативные правила и частотный анализ текста. Всё — локально.
 */
@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            NoonoLargeTitle(text = "Аналитика пути")
            Text(
                text = "Считается на устройстве из твоих записей. Никакого ИИ.",
                style = NoonoType.Callout,
                color = NoonoPalette.SteelDim,
            )
            Spacer(Modifier.height(10.dp))
            NoonoHeraldicDivider()
            Spacer(Modifier.height(16.dp))

            if (!state.hasData) {
                Text(
                    text = "Пока недостаточно данных. Отмечай дни, фиксируй тяги и срывы — " +
                        "аналитика появится сама.",
                    style = NoonoType.Callout,
                    color = NoonoPalette.SteelDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                )
                return@Column
            }

            if (state.topTriggers.isNotEmpty()) {
                SectionLabel("ТОП-ТРИГГЕРОВ")
                NoonoCard(modifier = Modifier.fillMaxWidth()) {
                    val max = state.topTriggers.maxOf { it.count }.coerceAtLeast(1)
                    state.topTriggers.forEach { trigger ->
                        BarRow(
                            label = trigger.tag,
                            fraction = trigger.count / max.toFloat(),
                            value = "${trigger.count}",
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))
            }

            state.heatmap?.let { heatmap ->
                SectionLabel("ТЕПЛОВАЯ КАРТА · ДЕНЬ × ВРЕМЯ (90 ДНЕЙ)")
                NoonoCard(modifier = Modifier.fillMaxWidth()) {
                    HeatmapGrid(heatmap)
                }
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))
            }

            if (state.weekBars.isNotEmpty()) {
                SectionLabel("ДИНАМИКА НЕДЕЛЬ · ЧИСТЫЕ ДНИ")
                NoonoCard(modifier = Modifier.fillMaxWidth()) {
                    // Фиксированная высота: weight внутри Column требует
                    // ограниченных констрейнтов (иначе — infinity crash).
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(96.dp),
                    ) {
                        state.weekBars.forEach { week ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    contentAlignment = Alignment.BottomCenter,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.7f)
                                            .height(
                                                (56f * week.cleanFraction).coerceAtLeast(3f).dp,
                                            )
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (week.cleanFraction >= 0.999f) {
                                                    NoonoPalette.Success
                                                } else {
                                                    NoonoPalette.Gold
                                                },
                                            ),
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = week.label,
                                    style = NoonoType.Caption2,
                                    color = NoonoPalette.SteelDim,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Последние ${state.weekBars.size} недель. Золото — частично чистая, зелень — полностью.",
                        style = NoonoType.Caption2,
                        color = NoonoPalette.SteelDim,
                    )
                }
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))
            }

            if (state.rules.isNotEmpty()) {
                SectionLabel("СВЯЗКИ ТРИГГЕРОВ (≥3 СОБЫТИЯ, ≥60%)")
                state.rules.take(5).forEach { rule ->
                    NoonoCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "«${rule.antecedent}» ведёт к «${rule.consequent}»",
                            style = NoonoType.Callout,
                            color = NoonoPalette.Ink,
                        )
                        Text(
                            text = "в ${(rule.confidence * 100).toInt()}% случаев · ${rule.support} срывов",
                            style = NoonoType.Caption2,
                            color = NoonoPalette.SteelDim,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))
            }

            if (state.topBlockedDomains.isNotEmpty()) {
                SectionLabel("ЩИТ ДЕРЖИТ УДАР · ЖУРНАЛ БЛОКИРОВОК")
                NoonoCard(modifier = Modifier.fillMaxWidth()) {
                    val max = state.topBlockedDomains.maxOf { it.second }.coerceAtLeast(1)
                    state.topBlockedDomains.forEach { (domain, count) ->
                        BarRow(
                            label = domain,
                            fraction = count / max.toFloat(),
                            value = "$count",
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        text = "Всего отбито попыток: ${state.shieldAttempts}. " +
                            "Каждая — волна, которую ты не заметил.",
                        style = NoonoType.Caption2,
                        color = NoonoPalette.SteelDim,
                    )
                }
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))
            }

            if (state.topWords.isNotEmpty()) {
                SectionLabel("ЧАСТОТНЫЕ СЛОВА В ТЕКСТАХ")
                NoonoCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = state.topWords.joinToString("  ") { (word, count) -> "$word ×$count" },
                        style = NoonoType.Callout,
                        color = NoonoPalette.Steel,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = NoonoType.Caption,
        color = NoonoPalette.SteelDim,
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
    )
}

@Composable
private fun BarRow(label: String, fraction: Float, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = NoonoType.Callout,
            color = NoonoPalette.Steel,
            modifier = Modifier.width(110.dp),
        )
        NoonoProgress(
            value = fraction,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            color = NoonoPalette.Burgundy,
        )
        Text(
            text = value,
            style = NoonoType.Mono,
            color = NoonoPalette.SteelDim,
        )
    }
}

/** Сетка 7×12: строки — дни недели, столбцы — 2-часовые окна. */
@Composable
private fun HeatmapGrid(heatmap: AnalyticsEngine.Heatmap) {
    val dayNames = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    val max = heatmap.max().coerceAtLeast(1)
    Column {
        // Шапка часов.
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(26.dp))
            repeat(12) { bucket ->
                Text(
                    text = "%02d".format(bucket * 2),
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        dayNames.forEachIndexed { index, name ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp),
            ) {
                Text(
                    text = name,
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                    modifier = Modifier.width(22.dp),
                )
                val row = heatmap.cells[index]
                repeat(12) { bucket ->
                    val count = row[bucket * 2] + row[bucket * 2 + 1]
                    val intensity = (count.toFloat() / max).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 1.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (count == 0) {
                                    NoonoPalette.SurfaceVariant
                                } else {
                                    NoonoPalette.Burgundy.copy(
                                        alpha = 0.25f + 0.75f * intensity,
                                    )
                                },
                            ),
                    )
                }
            }
        }
    }
}
