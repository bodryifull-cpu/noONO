package com.noono.app.ui.diary

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.data.app.entity.DiaryEntity
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoPrimaryButton
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Дневник: лента записей + локальный поиск. Всё — на устройстве.
 */
@Composable
fun DiaryScreen(
    onNavigateToNewEntry: () -> Unit,
    viewModel: DiaryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            NoonoLargeTitle(text = "Дневник")
            Text(
                text = "Мысли остаются здесь. Поиск — локальный.",
                style = NoonoType.Callout,
                color = NoonoPalette.SteelDim,
            )
            Spacer(Modifier.height(10.dp))
            NoonoHeraldicDivider()
            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                placeholder = { Text("Поиск по записям…", style = NoonoType.Callout) },
                singleLine = true,
                textStyle = NoonoType.Callout,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NoonoPalette.Gold,
                    unfocusedBorderColor = NoonoPalette.HairlineStrong,
                    focusedTextColor = NoonoPalette.Ink,
                    unfocusedTextColor = NoonoPalette.Ink,
                    focusedPlaceholderColor = NoonoPalette.SteelDim,
                    unfocusedPlaceholderColor = NoonoPalette.SteelDim,
                    cursorColor = NoonoPalette.Gold,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(14.dp))

            NoonoPrimaryButton(
                text = "Новая запись",
                onClick = onNavigateToNewEntry,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            if (state.entries.isEmpty()) {
                Text(
                    text = if (state.query.isBlank()) {
                        "Пока пусто. Первая запись — шаг к Хроникёру."
                    } else {
                        "Ничего не найдено по «${state.query}»."
                    },
                    style = NoonoType.Callout,
                    color = NoonoPalette.SteelDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                )
            } else {
                state.entries.forEach { entry ->
                    DiaryEntryRow(entry)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun DiaryEntryRow(entry: DiaryEntity) {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = formatDate(entry.datetime),
                style = NoonoType.Mono,
                color = NoonoPalette.Gold,
            )
            Spacer(Modifier.size(10.dp))
            entry.mood?.let { mood ->
                Text(
                    text = "настроение $mood/5",
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = entry.text,
            style = NoonoType.Body,
            color = NoonoPalette.Ink,
            maxLines = 5,
        )
        val tags = listOfNotNull(entry.autoTagsCsv, entry.userTagsCsv)
            .flatMap { it.split(',') }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { com.noono.app.data.app.rules.TriggerDictionary.displayName(it) }
        if (tags.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = tags.joinToString(" · "),
                style = NoonoType.Caption2,
                color = NoonoPalette.SteelDim,
            )
        }
    }
}

private fun formatDate(epochMillis: Long): String = runCatching {
    DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.getDefault())
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
}.getOrDefault("")
