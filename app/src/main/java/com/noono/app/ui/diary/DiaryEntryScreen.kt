package com.noono.app.ui.diary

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

/**
 * Новая запись дневника: текст, настроение, теги.
 * Авто-теги (rule-based словарь) прикрепляются автоматически.
 */
@Composable
fun DiaryEntryScreen(
    onDone: () -> Unit,
    viewModel: DiaryEntryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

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
            NoonoLargeTitle(text = "Новая запись")
            Text(
                text = "Исповедь пером — тоже подвиг (+15 Доблести).",
                style = NoonoType.Callout,
                color = NoonoPalette.SteelDim,
            )
            Spacer(Modifier.height(10.dp))
            NoonoHeraldicDivider()
            Spacer(Modifier.height(16.dp))

            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = state.text,
                    onValueChange = viewModel::setText,
                    placeholder = {
                        Text("Что на душе? Без цензуры — здесь только ты.", style = NoonoType.Callout)
                    },
                    minLines = 5,
                    textStyle = NoonoType.Body,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.autoTags.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Авто-теги: ${state.autoTags.joinToString(" · ")}",
                        style = NoonoType.Caption2,
                        color = NoonoPalette.SteelDim,
                    )
                }
            }

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Настроение",
                    style = NoonoType.Headline,
                    color = NoonoPalette.Ink,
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
                        if (v < 5) Spacer(Modifier.padding(end = 6.dp))
                    }
                }
            }

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            TagsPicker(
                tags = state.tags,
                onToggle = viewModel::toggleTag,
            )

            Spacer(Modifier.height(20.dp))

            NoonoPrimaryButton(
                text = if (state.saving) "Сохраняем…" else "Сохранить запись",
                onClick = viewModel::save,
                enabled = state.canSave && !state.saving,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Запись хранится только на этом устройстве, в зашифрованной базе.",
                style = NoonoType.Caption2,
                color = NoonoPalette.SteelDim,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagsPicker(
    tags: Set<String>,
    onToggle: (String) -> Unit,
) {
    val preset = remember { com.noono.app.data.app.rules.TriggerDictionary.allTags.toList() }
    var customTag by remember { mutableStateOf("") }

    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Свои метки",
            style = NoonoType.Headline,
            color = NoonoPalette.Ink,
        )
        NoonoSectionLabel(text = "для будущего поиска", modifier = Modifier.padding(bottom = 10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            preset.forEach { tag ->
                NoonoChip(
                    label = tag,
                    selected = tag in tags,
                    onClick = { onToggle(tag) },
                )
            }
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
                placeholder = { Text("своя метка…", style = NoonoType.Callout) },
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
                    onToggle(customTag)
                    customTag = ""
                },
            )
        }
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
