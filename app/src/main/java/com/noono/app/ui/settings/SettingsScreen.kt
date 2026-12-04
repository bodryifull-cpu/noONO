package com.noono.app.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoPrimaryButton
import com.noono.app.ui.components.NoonoSecondaryButton
import com.noono.app.ui.components.NoonoSectionLabel
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Настройки и безопасность: PIN, биометрия, маскировка, напоминание,
 * экспорт JSON, полное удаление прогресса.
 *
 * Анти-стыд и privacy: всё локально, экспорт — только по явному действию
 * в выбранное пользователем место.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var reminderDraft by remember { mutableStateOf(state.reminderTime ?: "20:00") }

    // SAF: пользователь сам выбирает, куда записать экспорт.
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = viewModel.exportJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Не удалось открыть файл")
                }
                Toast.makeText(context, "Экспорт сохранён", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Экспорт не удался: ${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            NoonoLargeTitle(text = "Настройки")
            Text(
                text = "Всё — на этом устройстве. Ничего не уходит наружу.",
                style = NoonoType.Callout,
                color = NoonoPalette.SteelDim,
            )
            Spacer(Modifier.height(10.dp))
            NoonoHeraldicDivider()
            Spacer(Modifier.height(16.dp))

            // --- Безопасность: PIN ------------------------------------------
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                NoonoSectionLabel(text = "БЕЗОПАСНОСТЬ")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        if (it.length <= 6 && it.all(Char::isDigit)) {
                            pinInput = it
                            pinError = null
                        }
                    },
                    label = { Text(if (state.pinSet) "Новый ПИН" else "ПИН (4–6 цифр)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    isError = pinError != null,
                    textStyle = NoonoType.Headline,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                pinError?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(text = it, style = NoonoType.Caption, color = NoonoPalette.Burgundy)
                }
                Spacer(Modifier.height(10.dp))
                NoonoPrimaryButton(
                    text = if (state.pinSet) "Сменить ПИН" else "Установить ПИН",
                    onClick = {
                        pinError = viewModel.changePin(pinInput)
                        if (pinError == null) pinInput = ""
                    },
                    enabled = pinInput.length >= 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.pinSet) {
                    Spacer(Modifier.height(8.dp))
                    NoonoSecondaryButton(
                        text = "Убрать ПИН",
                        onClick = viewModel::clearPin,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // --- Биометрия ------------------------------------------------------
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                NoonoToggleRow(
                    title = "Вход по биометрии",
                    subtitle = if (state.biometricsAvailable) {
                        "Отпечаток или лицо вместо ПИН-кода"
                    } else {
                        "На устройстве нет настроенной биометрии"
                    },
                    checked = state.biometricsEnabled,
                    enabled = state.biometricsAvailable,
                    onChange = viewModel::setBiometrics,
                )
            }

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // --- Тема -------------------------------------------------------------
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                NoonoToggleRow(
                    title = "Светлая тема",
                    subtitle = "Дневной вариант «боевой стали»",
                    checked = state.lightTheme,
                    enabled = true,
                    onChange = viewModel::setLightTheme,
                )
            }

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // --- Битва за щит (Hard Mode) -----------------------------------------
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                NoonoToggleRow(
                    title = "Битва за щит",
                    subtitle = "Чтобы опустить блокировщик — реши 3 примера. Победа даёт 15 минут паузы.",
                    checked = state.hardModeEnabled,
                    enabled = true,
                    onChange = viewModel::setHardMode,
                )
            }

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // --- Риск-окно (ФАЗА 3.4) --------------------------------------------
            RiskWindowCard(
                enabled = state.riskWindowEnabled,
                startHour = state.riskStartHour,
                endHour = state.riskEndHour,
                onChange = viewModel::setRiskWindow,
                onSuggest = viewModel::suggestRiskWindowFromAnalytics,
            )

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // --- Маскировка -----------------------------------------------------
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                NoonoToggleRow(
                    title = "Режим маскировки",
                    subtitle = "Иконка и название «Заметки» в лаунчере",
                    checked = state.disguiseOn,
                    enabled = true,
                    onChange = viewModel::setDisguise,
                )
            }

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // --- Напоминание ------------------------------------------------------
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                NoonoToggleRow(
                    title = "Ежедневный чек-ин",
                    subtitle = "Локальное уведомление вечером",
                    checked = state.reminderTime != null,
                    enabled = true,
                    onChange = { on ->
                        viewModel.setReminder(if (on) validReminderOrDefault(reminderDraft) else null)
                    },
                )
                if (state.reminderTime != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reminderDraft,
                        onValueChange = { reminderDraft = it.take(5) },
                        label = { Text("Время (HH:mm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = NoonoType.Mono,
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    NoonoSecondaryButton(
                        text = "Сохранить время",
                        onClick = { viewModel.setReminder(validReminderOrDefault(reminderDraft)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // --- Данные ----------------------------------------------------------
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                NoonoSectionLabel(text = "ДАННЫЕ")
                Spacer(Modifier.height(10.dp))
                NoonoSecondaryButton(
                    text = "Экспорт в JSON",
                    onClick = {
                        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        exportLauncher.launch("noono-export-$stamp.json")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                NoonoSecondaryButton(
                    text = "Стереть весь прогресс",
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Удалит дни, срывы, тяги, дневник, ордена и накопители. " +
                        "ПИН и настройки сохранятся. Действие необратимо.",
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Стереть весь прогресс?", style = NoonoType.Title) },
            text = {
                Text(
                    text = "Вся история пути будет удалена безвозвратно. " +
                        "Экспортируй данные заранее, если они нужны.",
                    style = NoonoType.Body,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.deleteAllProgress { removed ->
                        Toast.makeText(
                            context,
                            if (removed > 0) "Удалено дней: $removed. Начинаем сначала." else "История уже была пуста.",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }) {
                    Text("Стереть", color = NoonoPalette.Burgundy)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Отмена", color = NoonoPalette.Steel)
                }
            },
        )
    }
}

private val REMINDER_REGEX = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

/** Невалидный черновик времени заменяем дефолтом 20:00 — напоминание не ломается. */
private fun validReminderOrDefault(draft: String): String =
    if (REMINDER_REGEX.matches(draft)) draft else "20:00"

/**
 * Карточка риск-окна: авто-блок в опасные часы (ФАЗА 3.4).
 * Окно может идти через полночь (например, 22:00–02:00).
 */
@Composable
private fun RiskWindowCard(
    enabled: Boolean,
    startHour: Int?,
    endHour: Int?,
    onChange: (enabled: Boolean, startHour: Int?, endHour: Int?) -> Unit,
    onSuggest: (onResult: (String) -> Unit) -> Unit,
) {
    var hint by remember { mutableStateOf<String?>(null) }
    val start = startHour ?: 22
    val end = endHour ?: 2

    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        NoonoToggleRow(
            title = "Риск-окно",
            subtitle = "Щит поднимается сам в опасные часы",
            checked = enabled,
            enabled = true,
            onChange = { on ->
                onChange(on, if (on) start else null, if (on) end else null)
            },
        )

        if (enabled) {
            Spacer(Modifier.height(10.dp))
            HourStepper(
                label = "Начало",
                hour = start,
                onChange = { onChange(true, it, end) },
            )
            Spacer(Modifier.height(6.dp))
            HourStepper(
                label = "Конец",
                hour = end,
                onChange = { onChange(true, start, it) },
            )
            Spacer(Modifier.height(10.dp))
            NoonoSecondaryButton(
                text = "Подобрать по моей аналитике",
                onClick = { onSuggest { msg -> hint = msg } },
                modifier = Modifier.fillMaxWidth(),
            )
            hint?.let {
                Spacer(Modifier.height(6.dp))
                Text(text = it, style = NoonoType.Caption2, color = NoonoPalette.Gold)
            }
        }
    }
}

@Composable
private fun HourStepper(
    label: String,
    hour: Int,
    onChange: (Int) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = NoonoType.Callout,
            color = NoonoPalette.Steel,
            modifier = Modifier.weight(1f),
        )
        com.noono.app.ui.components.NoonoChip(
            label = "−",
            selected = false,
            onClick = { onChange((hour + 23) % 24) },
        )
        Text(
            text = "%02d:00".format(hour),
            style = NoonoType.Mono,
            color = NoonoPalette.Gold,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        com.noono.app.ui.components.NoonoChip(
            label = "+",
            selected = false,
            onClick = { onChange((hour + 1) % 24) },
        )
    }
}

@Composable
private fun NoonoToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = NoonoType.Headline, color = NoonoPalette.Ink)
            Text(text = subtitle, style = NoonoType.Caption2, color = NoonoPalette.SteelDim)
        }
        Spacer(Modifier.padding(start = 12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = NoonoPalette.Gold,
                uncheckedTrackColor = NoonoPalette.SurfaceVariant,
                checkedThumbColor = NoonoPalette.Surface,
                uncheckedThumbColor = NoonoPalette.Steel,
            ),
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NoonoPalette.Gold,
    unfocusedBorderColor = NoonoPalette.HairlineStrong,
    focusedTextColor = NoonoPalette.Ink,
    unfocusedTextColor = NoonoPalette.Ink,
    focusedLabelColor = NoonoPalette.SteelDim,
    unfocusedLabelColor = NoonoPalette.SteelDim,
    cursorColor = NoonoPalette.Gold,
    errorBorderColor = NoonoPalette.Burgundy,
)
