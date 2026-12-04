package com.noono.app.ui.relapse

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoChip
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoPrimaryButton
import com.noono.app.ui.components.NoonoSectionLabel
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType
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
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            Header(elapsedSeconds = elapsedSeconds, editMode = viewModel.isEditMode)

            Spacer(Modifier.height(16.dp))
            DateTimeCard(datetime = state.datetime, editMode = viewModel.isEditMode)

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))
            TagsCard(
                tags = state.tags,
                onToggleTag = viewModel::toggleTag,
            )

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))
            MoodsCard(
                moodBefore = state.moodBefore,
                moodAfter = state.moodAfter,
                onMoodBefore = viewModel::setMoodBefore,
                onMoodAfter = viewModel::setMoodAfter,
            )

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))
            UrgeCard(
                intensity = state.urgeIntensity,
                onIntensity = viewModel::setUrgeIntensity,
            )

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))
            FreeTextCard(
                text = state.freeText,
                onText = viewModel::setFreeText,
            )

            Spacer(Modifier.height(20.dp))

            NoonoPrimaryButton(
                text = if (state.saving) "Фиксируем…" else "Зафиксировать ранение",
                onClick = viewModel::save,
                enabled = state.canSave && !state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Ничего не отнимется: Доблесть, ордена и ранг остаются при тебе. " +
                    "Стрик начнётся заново — как и у каждого рыцаря после раны.",
                style = NoonoType.Caption2,
                color = NoonoPalette.SteelDim,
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
    Column(modifier = Modifier.fillMaxWidth()) {
        NoonoLargeTitle(text = if (editMode) "Карточка ранения" else "Новое ранение")
        Text(
            text = "Разбери бой, пока память свежа. 60 секунд — достаточно.",
            style = NoonoType.Callout,
            color = NoonoPalette.SteelDim,
        )
        Spacer(Modifier.height(10.dp))
        NoonoHeraldicDivider()
        Spacer(Modifier.height(6.dp))
        Text(
            text = "%d:%02d".format(mm, ss),
            style = NoonoType.Mono,
            color = if (elapsedSeconds > 60) NoonoPalette.SteelDim else NoonoPalette.Steel,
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
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        NoonoSectionLabel(text = if (editMode) "Когда было ранение" else "Когда")
        Text(
            text = formatted,
            style = NoonoType.Title,
            color = NoonoPalette.Ink,
        )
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

    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Что предшествовало?",
            style = NoonoType.Headline,
            color = NoonoPalette.Ink,
        )
        NoonoSectionLabel(text = "A — триггеры", modifier = Modifier.padding(bottom = 10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            preset.forEach { tag ->
                NoonoChip(
                    label = com.noono.app.data.app.rules.TriggerDictionary.displayName(tag),
                    selected = tag in tags,
                    onClick = { onToggleTag(tag) },
                )
            }
            // Свой тег сразу добавляется как выбранный.
            if (customTag.isNotBlank()) {
                NoonoChip(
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
                placeholder = { Text("свой триггер…", style = NoonoType.Callout) },
                singleLine = true,
                textStyle = NoonoType.Callout,
                colors = fieldColors(),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.padding(start = 8.dp))
            NoonoChip(
                label = "+",
                selected = false,
                onClick = {
                    onToggleTag(customTag)
                    customTag = ""
                },
            )
        }
    }
}

@Composable
private fun MoodsCard(
    moodBefore: Int?,
    moodAfter: Int?,
    onMoodBefore: (Int?) -> Unit,
    onMoodAfter: (Int?) -> Unit,
) {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Настроение",
            style = NoonoType.Headline,
            color = NoonoPalette.Ink,
        )
        NoonoSectionLabel(text = "C — последствия", modifier = Modifier.padding(bottom = 10.dp))
        MoodRow(label = "До", value = moodBefore, onSelect = onMoodBefore)
        Spacer(Modifier.height(6.dp))
        MoodRow(label = "После", value = moodAfter, onSelect = onMoodAfter)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "«После» обычно ниже — это данные о мозге, а не о тебе.",
            style = NoonoType.Caption2,
            color = NoonoPalette.SteelDim,
        )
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
            style = NoonoType.Callout,
            color = NoonoPalette.Steel,
            modifier = Modifier.padding(end = 12.dp),
        )
        repeat(5) { index ->
            val v = index + 1
            NoonoChip(
                label = "$v",
                selected = value == v,
                onClick = { onSelect(if (value == v) null else v) },
                selectedColor = NoonoPalette.Steel,
            )
            if (v < 5) Spacer(Modifier.padding(end = 6.dp))
        }
    }
}

/** Сила тяги 1..10 — пик волны, которую не удалось переждать. */
@Composable
private fun UrgeCard(
    intensity: Int,
    onIntensity: (Int) -> Unit,
) {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Сила тяги",
                style = NoonoType.Headline,
                color = NoonoPalette.Ink,
            )
            Text(
                text = "$intensity / 10",
                style = NoonoType.Mono,
                color = NoonoPalette.Gold,
            )
        }
        Slider(
            value = intensity.toFloat(),
            onValueChange = { onIntensity(it.roundToInt()) },
            valueRange = 1f..10f,
            steps = 8,
            colors = SliderDefaults.colors(
                thumbColor = NoonoPalette.Gold,
                activeTrackColor = NoonoPalette.Gold,
                inactiveTrackColor = NoonoPalette.SurfaceVariant,
            ),
        )
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("слабая", style = NoonoType.Caption2, color = NoonoPalette.SteelDim)
            Text("пиковая", style = NoonoType.Caption2, color = NoonoPalette.SteelDim)
        }
    }
}

/** Свободный текст (B — убеждение): что пронеслось в голове. */
@Composable
private fun FreeTextCard(
    text: String,
    onText: (String) -> Unit,
) {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "О чём думал?",
            style = NoonoType.Headline,
            color = NoonoPalette.Ink,
        )
        NoonoSectionLabel(text = "B — мысль", modifier = Modifier.padding(bottom = 10.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { onText(it.take(500)) },
            placeholder = {
                Text(
                    "«Работа достала, решил отключить голову…»",
                    style = NoonoType.Callout,
                )
            },
            minLines = 3,
            textStyle = NoonoType.Body,
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NoonoPalette.Gold,
    unfocusedBorderColor = NoonoPalette.HairlineStrong,
    focusedTextColor = NoonoPalette.Ink,
    unfocusedTextColor = NoonoPalette.Ink,
    focusedPlaceholderColor = NoonoPalette.SteelDim,
    unfocusedPlaceholderColor = NoonoPalette.SteelDim,
    cursorColor = NoonoPalette.Gold,
)
