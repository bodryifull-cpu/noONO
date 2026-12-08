package com.noono.app.ui.shield

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.noono.app.data.blocker.AccessAttemptEntity
import com.noono.app.data.blocker.BlockRuleEntity
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoChip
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

/**
 * Экран «Правила и попытки» (ФАЗА 3.1 + 3.2):
 *  - свои правила блокировки (домен или домен+поддомены), применяются сразу;
 *  - лог попыток пробить щит с временным обходом на 10 минут.
 */
@Composable
fun ShieldRulesScreen(
    viewModel: ShieldRulesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val addError by viewModel.addError.collectAsState()

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            NoonoLargeTitle(text = "Правила и попытки")
            Text(
                text = "Свои блокировки и журнал атак на щит. Всё локально.",
                style = NoonoType.Callout,
                color = NoonoPalette.SteelDim,
            )
            Spacer(Modifier.height(10.dp))
            NoonoHeraldicDivider()
            Spacer(Modifier.height(16.dp))

            // --- Сетевое обновление списка --------------------------------------
            NetworkUpdateCard(
                updating = state.updating,
                message = state.updateMessage,
                lastUpdateAt = state.lastUpdateAt,
                lastUpdateCount = state.lastUpdateCount,
                onConfirm = viewModel::updateFromNetwork,
            )

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // --- Добавить правило ------------------------------------------------
            AddRuleCard(
                error = addError,
                onAdd = viewModel::addRule,
            )

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // --- Мои правила -------------------------------------------------------
            SectionTitle("МОИ ПРАВИЛА")
            if (state.userRules.isEmpty()) {
                NoonoCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Своих правил пока нет. Встроенный список уже работает.",
                        style = NoonoType.Callout,
                        color = NoonoPalette.SteelDim,
                    )
                }
            } else {
                state.userRules.forEach { rule ->
                    RuleRow(rule = rule, onDelete = { viewModel.deleteRule(rule) })
                    Spacer(Modifier.height(6.dp))
                }
            }

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // --- Попытки пробить щит -------------------------------------------------
            SectionTitle("ПОПЫТКИ ПРОБИТЬ ЩИТ")
            if (state.attempts.isEmpty()) {
                NoonoCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Попыток пока нет. Подними щит — и дозор начнёт писать журнал.",
                        style = NoonoType.Callout,
                        color = NoonoPalette.SteelDim,
                    )
                }
            } else {
                state.attempts.forEach { attempt ->
                    AttemptRow(
                        attempt = attempt,
                        bypassed = viewModel.isBypassed(attempt.domain),
                        onBypass = { viewModel.bypassFor(attempt.domain) },
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = NoonoType.Caption,
        color = NoonoPalette.SteelDim,
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
    )
}

@Composable
private fun AddRuleCard(
    error: String?,
    onAdd: (domain: String, includeSubdomains: Boolean) -> Unit,
) {
    var domain by remember { mutableStateOf("") }
    var includeSubdomains by remember { mutableStateOf(true) }

    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        NoonoSectionLabel(text = "ДОБАВИТЬ ПРАВИЛО")
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = domain,
            onValueChange = { domain = it.take(100) },
            placeholder = { Text("example.com", style = NoonoType.Callout) },
            singleLine = true,
            isError = error != null,
            textStyle = NoonoType.Callout,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = NoonoPalette.Gold,
                unfocusedBorderColor = NoonoPalette.HairlineStrong,
                focusedTextColor = NoonoPalette.Ink,
                unfocusedTextColor = NoonoPalette.Ink,
                focusedPlaceholderColor = NoonoPalette.SteelDim,
                unfocusedPlaceholderColor = NoonoPalette.SteelDim,
                errorBorderColor = NoonoPalette.Burgundy,
                cursorColor = NoonoPalette.Gold,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let {
            Spacer(Modifier.height(4.dp))
            Text(text = it, style = NoonoType.Caption, color = NoonoPalette.Burgundy)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
                checked = includeSubdomains,
                onCheckedChange = { includeSubdomains = it },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = NoonoPalette.Gold,
                    uncheckedTrackColor = NoonoPalette.SurfaceVariant,
                    checkedThumbColor = NoonoPalette.Surface,
                    uncheckedThumbColor = NoonoPalette.Steel,
                ),
            )
            Spacer(Modifier.size(10.dp))
            Text(
                text = "Блокировать и поддомены (*.example.com)",
                style = NoonoType.Callout,
                color = NoonoPalette.Steel,
            )
        }
        Spacer(Modifier.height(10.dp))
        NoonoPrimaryButton(
            text = "Добавить в блокировку",
            onClick = {
                onAdd(domain, includeSubdomains)
                domain = ""
            },
            enabled = domain.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RuleRow(rule: BlockRuleEntity, onDelete: () -> Unit) {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.domain,
                    style = NoonoType.Callout,
                    color = NoonoPalette.Ink,
                )
                Text(
                    text = if (rule.kind == BlockRuleEntity.Kind.WILDCARD) {
                        "домен и все поддомены"
                    } else {
                        "точное совпадение"
                    },
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                )
            }
            NoonoChip(label = "✕", selected = false, onClick = onDelete)
        }
    }
}

@Composable
private fun AttemptRow(
    attempt: AccessAttemptEntity,
    bypassed: Boolean,
    onBypass: () -> Unit,
) {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attempt.domain,
                    style = NoonoType.Callout,
                    color = NoonoPalette.Ink,
                )
                Text(
                    text = formatAttemptTime(attempt.timestamp),
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                )
            }
            if (bypassed) {
                Text(
                    text = "обход активен",
                    style = NoonoType.Caption,
                    color = NoonoPalette.Success,
                )
            } else {
                NoonoChip(
                    label = "Обход 10 мин",
                    selected = false,
                    onClick = onBypass,
                )
            }
        }
    }
}

private fun formatAttemptTime(epochMillis: Long): String = runCatching {
    SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(epochMillis))
}.getOrDefault("")

/**
 * Карточка сетевого обновления блэклиста (one-shot, ФАЗА 3.1).
 *
 * Приватность: загрузка только по явному действию, один GET-запрос
 * на проверенный хост (StevenBlack/hosts, категория porn). Никаких
 * трекеров; нашим логам ничего не уходит.
 */
@Composable
private fun NetworkUpdateCard(
    updating: Boolean,
    message: String?,
    lastUpdateAt: Long,
    lastUpdateCount: Int,
    onConfirm: () -> Unit,
) {
    var showConfirm by remember { mutableStateOf(false) }

    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        NoonoSectionLabel(text = "ОБНОВЛЕНИЕ СПИСКА ИЗ СЕТИ")
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (lastUpdateAt > 0) {
                "Последнее обновление: ${formatAttemptTime(lastUpdateAt)} · ${lastUpdateCount} доменов"
            } else {
                "Полный список (≈76 000 доменов) от StevenBlack — по требованию, один запрос."
            },
            style = NoonoType.Caption2,
            color = NoonoPalette.SteelDim,
        )
        Spacer(Modifier.height(10.dp))
        NoonoSecondaryButton(
            text = if (updating) "Скачиваем…" else "Обновить список",
            onClick = { showConfirm = true },
            enabled = !updating,
            modifier = Modifier.fillMaxWidth(),
        )
        message?.let {
            Spacer(Modifier.height(6.dp))
            Text(text = it, style = NoonoType.Caption2, color = NoonoPalette.Gold)
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Скачать список из сети?", style = NoonoType.Title) },
            text = {
                Text(
                    "Приложение сделает один HTTPS-запрос к raw.githubusercontent.com " +
                        "(список доменов StevenBlack). Больше ничего никуда не уходит. " +
                        "Список сохранится на устройстве и применится сразу.",
                    style = NoonoType.Body,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    onConfirm()
                }) {
                    Text("Скачать", color = NoonoPalette.Gold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text("Отмена", color = NoonoPalette.Steel)
                }
            },
        )
    }
}
