package com.noono.app.ui.relapse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.ui.palette.NoonoPalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Экран карточки срыва — КПТ ABC-дневник в формате «ранения в бою».
 *
 * Принцип ввода: ≤60 секунд, данные а не исповедь. Анти-стыд:
 * заслуженное (Доблесть, ордена, ранг) ничего не отнимает —
 * день помечается как ранение, стрик начинается заново, и это нормально.
 *
 * Поля (см. [com.noono.app.data.app.entity.RelapseEntity]):
 *  - дата/время — момент ранения (только отображение, правится не здесь);
 *  - теги-триггеры (A — activator): готовые чипы + свой вариант;
 *  - настроение до/после 1..5 (C — consequence);
 *  - сила тяги 1..10;
 *  - свободный текст (B — belief: «о чём думал»).
 */
@Composable
fun RelapseScreen(
    onDone: () -> Unit,
    viewModel: RelapseViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Секундомер «≤60 сек»: мягкий ориентир скорости, а не жёсткий дедлайн.
    var elapsedSeconds by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            elapsedSeconds++
        }
    }

    // Сохранение завершено — возвращаемся назад.
    LaunchedEffect(state.saved) {
        if (state.saved) onDone()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Header(elapsedSeconds = elapsedSeconds, editMode = viewModel.isEditMode)

            Spacer(Modifier.height(16.dp))
            DateTimeCard(datetime = state.datetime, editMode = viewModel.isEditMode)

            Spacer(Modifier.height(12.dp))
            TagsCard(
                tags = state.tags,
                onToggleTag = viewModel::toggleTag,
            )

            Spacer(Modifier.height(12.dp))
            MoodsCard(
                moodBefore = state.moodBefore,
                moodAfter = state.moodAfter,
                onMoodBefore = viewModel::setMoodBefore,
                onMoodAfter = viewModel::setMoodAfter,
            )

            Spacer(Modifier.height(12.dp))
            UrgeCard(
                intensity = state.urgeIntensity,
                onIntensity = viewModel::setUrgeIntensity,
            )

            Spacer(Modifier.height(12.dp))
            FreeTextCard(
                text = state.freeText,
                onText = viewModel::setFreeText,
            )

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = viewModel::save,
                enabled = state.canSave && !state.saving,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NoonoPalette.Burgundy,
                    contentColor = NoonoPalette.Gold,
                    disabledContainerColor = NoonoPalette.SurfaceVariant,
                    disabledContentColor = NoonoPalette.Steel.copy(alpha = 0.4f),
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Text(
                    text = if (state.saving) "Фиксируем…" else "⚔ Зафиксировать ранение",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Ничего не отнимется: Доблесть, ордена и ранг остаются при тебе. " +
                    "Стрик начнётся заново — как и у каждого рыцаря после раны.",
                fontSize = 11.sp,
                color = NoonoPalette.Steel.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Header(elapsedSeconds: Int, editMode: Boolean) {
    val mm = elapsedSeconds / 60
    val ss = elapsedSeconds % 60
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (editMode) "🩹 Карточка ранения" else "🩹 Новое ранение",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = NoonoPalette.Gold,
        )
        Text(
            text = "Разбери бой, пока память свежа. 60 секунд — достаточно.",
            fontSize = 13.sp,
            color = NoonoPalette.Steel,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "⏱ %d:%02d".format(mm, ss),
            fontSize = 12.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            color = if (elapsedSeconds > 60) {
                NoonoPalette.Steel.copy(alpha = 0.5f)
            } else {
                NoonoPalette.Steel
            },
        )
    }
}

@Composable
private fun DateTimeCard(datetime: Long, editMode: Boolean) {
    val formatter = remember {
        DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.getDefault())
    }
    val formatted = remember(datetime) {
        Instant.ofEpochMilli(datetime).atZone(ZoneId.systemDefault()).format(formatter)
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (editMode) "Когда было ранение" else "Когда",
                fontSize = 12.sp,
                color = NoonoPalette.Steel.copy(alpha = 0.7f),
            )
            Text(
                text = formatted,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Gold,
            )
        }
    }
}

/** Теги-триггеры (A): готовый словарь частых триггеров + свой вариант. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagsCard(
    tags: Set<String>,
    onToggleTag: (String) -> Unit,
) {
    // Стартовый словарь; в 2.7 пополнится rule-based авто-тегированием.
    val preset = remember {
        listOf(
            "одиночество", "скука", "стресс", "усталость", "ночь",
            "телефон в кровати", "соцсети", "конфликт", "алкоголь",
            "голод", "бессонница", "sos_overflow",
        )
    }
    var customTag by remember { mutableStateOf("") }

    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Что предшествовало? (A — триггеры)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Steel,
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                preset.forEach { tag ->
                    TagChip(
                        label = tag,
                        selected = tag in tags,
                        onClick = { onToggleTag(tag) },
                    )
                }
                // Свой тег сразу добавляется как выбранный.
                if (customTag.isNotBlank()) {
                    TagChip(
                        label = customTag.trim().lowercase(),
                        selected = true,
                        onClick = { customTag = "" },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = customTag,
                    onValueChange = { customTag = it.take(24) },
                    placeholder = { Text("свой триггер…", fontSize = 13.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NoonoPalette.Gold,
                        unfocusedBorderColor = NoonoPalette.Steel.copy(alpha = 0.4f),
                        focusedTextColor = NoonoPalette.Gold,
                        unfocusedTextColor = NoonoPalette.Steel,
                    ),
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        onToggleTag(customTag)
                        customTag = ""
                    },
                    enabled = customTag.isNotBlank(),
                ) {
                    Text("+", color = NoonoPalette.Gold, fontSize = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun TagChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = NoonoPalette.SurfaceVariant,
            labelColor = NoonoPalette.Steel,
            selectedContainerColor = NoonoPalette.Burgundy.copy(alpha = 0.5f),
            selectedLabelColor = NoonoPalette.Gold,
        ),
        border = BorderStroke(
            1.dp,
            if (selected) NoonoPalette.Burgundy else NoonoPalette.Steel.copy(alpha = 0.2f),
        ),
    )
}

/** Настроение до/после (C): две строки по 5 градаций. */
@Composable
private fun MoodsCard(
    moodBefore: Int?,
    moodAfter: Int?,
    onMoodBefore: (Int?) -> Unit,
    onMoodAfter: (Int?) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Настроение (C — последствия)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Steel,
            )
            Spacer(Modifier.height(8.dp))
            MoodRow(label = "До", value = moodBefore, onSelect = onMoodBefore)
            Spacer(Modifier.height(6.dp))
            MoodRow(label = "После", value = moodAfter, onSelect = onMoodAfter)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "«После» обычно ниже — это данные о мозге, а не о тебе.",
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                color = NoonoPalette.Steel.copy(alpha = 0.6f),
            )
        }
    }
}

@Composable
private fun MoodRow(
    label: String,
    value: Int?,
    onSelect: (Int?) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = NoonoPalette.Steel,
            modifier = Modifier.padding(end = 12.dp),
        )
        repeat(5) { index ->
            val v = index + 1
            val selected = value == v
            FilterChip(
                selected = selected,
                onClick = { onSelect(if (selected) null else v) },
                label = { Text("$v", fontSize = 13.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = NoonoPalette.SurfaceVariant,
                    labelColor = NoonoPalette.Steel,
                    selectedContainerColor = NoonoPalette.DeepBlue.copy(alpha = 0.6f),
                    selectedLabelColor = NoonoPalette.Gold,
                ),
            )
            if (v < 5) Spacer(Modifier.width(6.dp))
        }
    }
}

/** Сила тяги 1..10 — пик волны, которую не удалось переждать. */
@Composable
private fun UrgeCard(
    intensity: Int,
    onIntensity: (Int) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Сила тяги",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NoonoPalette.Steel,
                )
                Text(
                    text = "$intensity / 10",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NoonoPalette.Gold,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                )
            }
            Slider(
                value = intensity.toFloat(),
                onValueChange = { onIntensity(it.roundToInt()) },
                valueRange = 1f..10f,
                steps = 8,
            )
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("слабая", fontSize = 11.sp, color = NoonoPalette.Steel.copy(alpha = 0.6f))
                Text("пиковая", fontSize = 11.sp, color = NoonoPalette.Steel.copy(alpha = 0.6f))
            }
        }
    }
}

/** Свободный текст (B — убеждение): что пронеслось в голове. */
@Composable
private fun FreeTextCard(
    text: String,
    onText: (String) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "О чём думал? (B — мысль)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Steel,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { onText(it.take(500)) },
                placeholder = {
                    Text(
                        "«Работа достала, решил отключить голову…»",
                        fontSize = 13.sp,
                    )
                },
                minLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NoonoPalette.Gold,
                    unfocusedBorderColor = NoonoPalette.Steel.copy(alpha = 0.4f),
                    focusedTextColor = NoonoPalette.Gold,
                    unfocusedTextColor = NoonoPalette.Steel,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
