package com.noono.app.ui.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.noono.app.R
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoPrimaryButton
import com.noono.app.ui.components.NoonoSecondaryButton
import com.noono.app.ui.components.NoonoSectionLabel
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Экран онбординга — 3 страницы, стиль «боевая сталь».
 *
 * Страницы:
 *  0. Наука — КПТ, urge surfing, HRT, дофамин, relapse prevention
 *  1. Приватность — честно: что локально, что уходит (DNS-резолверу)
 *  2. Дата старта + напоминание + PIN + маскировка + обязательное согласие
 *
 * Навигация на Home происходит НЕ здесь: completeOnboarding()/skipOnboarding()
 * пишут флаг в DataStore, и NoonoApp пересоздаёт NavHost со стартом на Home.
 */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })

    // Состояние страницы 2
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var reminderEnabled by remember { mutableStateOf(true) }
    var reminderTime by remember { mutableStateOf(20 to 0) } // hour to minute
    var disguiseMode by remember { mutableStateOf(false) }
    var consentGiven by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(Modifier.fillMaxSize()) {
            PageIndicators(
                currentPage = pagerState.currentPage,
                totalPages = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp, bottom = 24.dp),
            )

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                when (page) {
                    0 -> OnboardingPageScience()
                    1 -> OnboardingPagePrivacy()
                    2 -> OnboardingPageStartDate(
                        selectedDate = selectedDate,
                        onDateSelected = { selectedDate = it },
                        reminderEnabled = reminderEnabled,
                        onReminderEnabledChanged = { reminderEnabled = it },
                        reminderTime = reminderTime,
                        onReminderTimeChanged = { reminderTime = it },
                        disguiseMode = disguiseMode,
                        onDisguiseModeChanged = { disguiseMode = it },
                        consentGiven = consentGiven,
                        onConsentGivenChanged = { consentGiven = it },
                        pin = pin,
                        onPinChanged = { pin = it },
                    )
                }
            }

            val scope = rememberCoroutineScope()

            // Кнопки навигации (страницы 0–1)
            AnimatedVisibility(
                visible = pagerState.currentPage < 2,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                NavigationButtons(
                    currentPage = pagerState.currentPage,
                    onNext = {
                        if (pagerState.currentPage < 2) {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    onPrevious = {
                        if (pagerState.currentPage > 0) {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        }
                    },
                    onSkip = { viewModel.skipOnboarding() },
                )
            }

            // Кнопка «Начать путь» (страница 2) — заблокирована без согласия.
            AnimatedVisibility(
                visible = pagerState.currentPage == 2,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 24.dp),
                ) {
                    NoonoPrimaryButton(
                        text = "Начать путь",
                        onClick = {
                            viewModel.completeOnboarding(
                                startDate = selectedDate.format(DateTimeFormatter.ISO_LOCAL_DATE),
                                reminderTime = if (reminderEnabled) {
                                    "%02d:%02d".format(reminderTime.first, reminderTime.second)
                                } else {
                                    null
                                },
                                disguiseMode = disguiseMode,
                                consentGiven = consentGiven,
                                pin = pin,
                            )
                        },
                        enabled = consentGiven, // согласие — обязательное условие
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!consentGiven) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Чтобы начать, подтверди согласие выше",
                            style = NoonoType.Caption2,
                            color = NoonoPalette.SteelDim,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// Индикатор страниц (3 точки, по центру)
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun PageIndicators(
    currentPage: Int,
    totalPages: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        repeat(totalPages) { index ->
            Box(
                modifier = Modifier
                    .padding(6.dp)
                    .size(if (index == currentPage) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        color = if (index == currentPage) {
                            NoonoPalette.Gold
                        } else {
                            NoonoPalette.SteelDim.copy(alpha = 0.4f)
                        },
                    ),
            )
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// Кнопки навигации (предыдущая / далее + пропустить)
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun NavigationButtons(
    currentPage: Int,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSkip: () -> Unit,
) {
    // Три слота равной ширины — кнопки одного размера независимо
    // от видимости («Назад» нет на 0-й странице, «Пропустить» — на 2-й).
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 20.dp),
    ) {
        if (currentPage > 0) {
            NoonoSecondaryButton(text = "Назад", onClick = onPrevious, modifier = Modifier.weight(1f))
        } else {
            Spacer(Modifier.weight(1f))
        }

        NoonoPrimaryButton(text = "Далее", onClick = onNext, modifier = Modifier.weight(1f))

        if (currentPage < 2) {
            NoonoSecondaryButton(text = "Пропустить", onClick = onSkip, modifier = Modifier.weight(1f))
        } else {
            Spacer(Modifier.weight(1f))
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// Страница 0: Наука
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun OnboardingPageScience() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = NoonoDimens.ScreenPadding),
    ) {
        PageEmblem()
        Spacer(Modifier.height(20.dp))

        NoonoLargeTitle(text = "Твой щит — наука")
        Text(
            text = "Пять инструментов, которые работают, пока сила воли отдыхает.",
            style = NoonoType.Callout,
            color = NoonoPalette.SteelDim,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        NoonoHeraldicDivider(
            modifier = Modifier.padding(horizontal = 48.dp),
        )
        Spacer(Modifier.height(18.dp))

        NoonoCard(modifier = Modifier.fillMaxWidth()) {
            SciencePoint("КПТ", "Карточка срыва по схеме ABC: триггер → мысль → действие")
            SciencePoint("Сёрфинг тяги", "Тяга — это волна. Её можно переждать, не сдаваясь")
            SciencePoint("Конкурирующий ответ", "Тягу перебивает другое действие: прогулка, холодный душ, 20 отжиманий")
            SciencePoint("Дофамин", "Восстановление системы вознаграждения — шаг за шагом")
            SciencePoint("Профилактика срывов", "Срыв — это ранение в бою, а не позор")
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = "Каждый рыцарь знает: враг — не ты, а ловушки мозга",
            style = NoonoType.Caption,
            color = NoonoPalette.SteelDim,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SciencePoint(title: String, description: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(NoonoPalette.Gold),
        )
        Column {
            Text(
                text = title,
                style = NoonoType.Callout,
                color = NoonoPalette.Ink,
            )
            Text(
                text = description,
                style = NoonoType.Caption2,
                color = NoonoPalette.SteelDim,
            )
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// Страница 1: Приватность (честная версия)
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun OnboardingPagePrivacy() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = NoonoDimens.ScreenPadding),
    ) {
        PageEmblem()
        Spacer(Modifier.height(20.dp))

        NoonoLargeTitle(text = "Дневник не покидает устройство")
        Spacer(Modifier.height(14.dp))
        NoonoHeraldicDivider(
            modifier = Modifier.padding(horizontal = 48.dp),
        )
        Spacer(Modifier.height(18.dp))

        NoonoCard(modifier = Modifier.fillMaxWidth()) {
            // Честно: что защищено локально
            PrivacyPoint(icon = "✓", text = "Нет регистрации, аккаунтов, облаков", isPositive = true)
            PrivacyPoint(icon = "✓", text = "Дневник, срывы и статистика — только в локальной базе на устройстве", isPositive = true)
            PrivacyPoint(icon = "✓", text = "База зашифрована, ключ хранится в защищённом хранилище устройства", isPositive = true)
            PrivacyPoint(icon = "✓", text = "Нет аналитики, трекеров, сторонних SDK", isPositive = true)
            PrivacyPoint(icon = "✓", text = "Резервное копирование в облако запрещено", isPositive = true)
            PrivacyPoint(icon = "✓", text = "Вход по ПИН-коду или биометрии", isPositive = true)
            // Честно: единственное, что уходит наружу при активном блокировщике
            PrivacyPoint(
                icon = "•",
                text = "При включённом блокировщике DNS-запросы уходят выбранному резолверу (по умолчанию Cloudflare 1.1.1.1) — как у любого VPN-блокировщика. Твои записи — никогда.",
                isPositive = false,
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            text = "Твои данные — как в крепости. Ключ только у тебя.",
            style = NoonoType.Caption,
            color = NoonoPalette.SteelDim,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PrivacyPoint(icon: String, text: String, isPositive: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
    ) {
        // Иконка, а не только цвет — для доступности (дальтоники)
        Text(
            text = icon,
            style = NoonoType.Callout,
            color = if (isPositive) NoonoPalette.Success else NoonoPalette.Steel,
        )
        Text(
            text = text,
            style = NoonoType.Callout,
            color = if (isPositive) NoonoPalette.Steel else NoonoPalette.SteelDim,
        )
    }
}

// ──────────────────────────────────────────────────────────────────────
// Страница 2: Дата старта
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun OnboardingPageStartDate(
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    reminderEnabled: Boolean,
    onReminderEnabledChanged: (Boolean) -> Unit,
    reminderTime: Pair<Int, Int>,
    onReminderTimeChanged: (Pair<Int, Int>) -> Unit,
    disguiseMode: Boolean,
    onDisguiseModeChanged: (Boolean) -> Unit,
    consentGiven: Boolean,
    onConsentGivenChanged: (Boolean) -> Unit,
    pin: String,
    onPinChanged: (String) -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 8.dp),
    ) {
        NoonoLargeTitle(text = "Выбери дату начала")
        Spacer(Modifier.height(14.dp))

        DateSelector(selectedDate = selectedDate, onDateSelected = onDateSelected)
        Spacer(Modifier.height(NoonoDimens.SectionSpacing))

        SettingToggle(
            label = "Напоминание",
            description = "Локальное уведомление в выбранное время",
            checked = reminderEnabled,
            onCheckedChanged = onReminderEnabledChanged,
        )

        if (reminderEnabled) {
            Spacer(Modifier.height(8.dp))
            TimeSelector(time = reminderTime, onTimeChanged = onReminderTimeChanged)
        }

        Spacer(Modifier.height(NoonoDimens.SectionSpacing))

        SettingToggle(
            label = "Режим маскировки",
            description = "Иконка и название «Заметки» в лаунчере",
            checked = disguiseMode,
            onCheckedChanged = onDisguiseModeChanged,
        )

        Spacer(Modifier.height(NoonoDimens.SectionSpacing))

        // PIN (опционально, 4–6 цифр)
        PinInput(pin = pin, onPinChanged = onPinChanged)

        Spacer(Modifier.height(NoonoDimens.SectionSpacing))

        ConsentCheckbox(checked = consentGiven, onCheckedChanged = onConsentGivenChanged)

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Первый шаг — самый смелый.",
            style = NoonoType.Caption,
            color = NoonoPalette.SteelDim,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateSelector(
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }

    NoonoCard(
        onClick = { showDialog = true },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            NoonoSectionLabel(text = "Дата старта")
            Spacer(Modifier.height(4.dp))
            Text(
                text = selectedDate.format(
                    DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()),
                ),
                style = NoonoType.Title,
                color = NoonoPalette.Gold,
            )
            Text(
                text = "нажми для выбора",
                style = NoonoType.Caption2,
                color = NoonoPalette.SteelDim,
            )
        }
    }

    if (showDialog) {
        // DatePicker работает с UTC-полуночью — конвертируем явно.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
            selectableDates = object : SelectableDates {
                // Дата старта — не в будущем.
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis <= System.currentTimeMillis()
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            onDateSelected(
                                Instant.ofEpochMilli(millis)
                                    .atZone(ZoneOffset.UTC)
                                    .toLocalDate(),
                            )
                        }
                        showDialog = false
                    },
                ) { Text("Выбрать", color = NoonoPalette.Gold) }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Отмена", color = NoonoPalette.Steel)
                }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeSelector(
    time: Pair<Int, Int>,
    onTimeChanged: (Pair<Int, Int>) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }

    NoonoCard(
        onClick = { showDialog = true },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            NoonoSectionLabel(text = "Время напоминания")
            Spacer(Modifier.height(4.dp))
            Text(
                text = "%02d:%02d".format(time.first, time.second),
                style = NoonoType.Title,
                color = NoonoPalette.Gold,
            )
            Text(
                text = "нажми для выбора",
                style = NoonoType.Caption2,
                color = NoonoPalette.SteelDim,
            )
        }
    }

    if (showDialog) {
        val state = rememberTimePickerState(
            initialHour = time.first,
            initialMinute = time.second,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        onTimeChanged(state.hour to state.minute)
                        showDialog = false
                    },
                ) { Text("Выбрать", color = NoonoPalette.Gold) }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Отмена", color = NoonoPalette.Steel)
                }
            },
            text = { TimePicker(state = state) },
        )
    }
}

@Composable
private fun PinInput(
    pin: String,
    onPinChanged: (String) -> Unit,
) {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "ПИН для входа",
            style = NoonoType.Headline,
            color = NoonoPalette.Ink,
        )
        Text(
            text = "4–6 цифр. Необязательно, но надёжно закрывает дневник от чужих глаз.",
            style = NoonoType.Caption2,
            color = NoonoPalette.SteelDim,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) onPinChanged(it) },
            placeholder = { Text("····") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            textStyle = NoonoType.Headline,
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SettingToggle(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChanged: (Boolean) -> Unit,
) {
    NoonoCard(
        onClick = { onCheckedChanged(!checked) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = NoonoType.Callout,
                    color = NoonoPalette.Ink,
                )
                Text(
                    text = description,
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChanged,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = NoonoPalette.Gold,
                    uncheckedTrackColor = NoonoPalette.SurfaceVariant,
                    checkedThumbColor = NoonoPalette.Surface,
                    uncheckedThumbColor = NoonoPalette.Steel,
                ),
            )
        }
    }
}

@Composable
private fun ConsentCheckbox(
    checked: Boolean,
    onCheckedChanged: (Boolean) -> Unit,
) {
    // Согласие — в боевой раме бордо: это единственное «опасное» действие онбординга.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NoonoDimens.CardRadius))
            .background(NoonoPalette.Burgundy.copy(alpha = 0.15f))
            .border(1.dp, NoonoPalette.Burgundy.copy(alpha = 0.5f), RoundedCornerShape(NoonoDimens.CardRadius))
            .clickable { onCheckedChanged(!checked) } // тап по всей карточке
            .padding(NoonoDimens.CardPadding),
    ) {
        Row(
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Отметка — нарисованный квадрат со вставкой, без эмодзи.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                        if (checked) NoonoPalette.Gold else Color.Transparent,
                    )
                    .border(
                        1.5.dp,
                        if (checked) NoonoPalette.Gold else NoonoPalette.Steel,
                        RoundedCornerShape(5.dp),
                    ),
            ) {
                if (checked) {
                    Text(
                        text = "✓",
                        style = NoonoType.Callout,
                        color = NoonoPalette.Background,
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Text(
                text = "Я устанавливаю на СВОЁ устройство для самоконтроля",
                style = NoonoType.Callout,
                color = NoonoPalette.Ink,
            )
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// Утилитарные composables
// ──────────────────────────────────────────────────────────────────────

/** Геральдическая эмблема страницы: стальной щит в золотом ободе. */
@Composable
private fun PageEmblem() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(NoonoPalette.Surface)
            .border(1.dp, NoonoPalette.Gold.copy(alpha = 0.5f), CircleShape),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_shield),
            contentDescription = null,
            tint = NoonoPalette.Gold,
            modifier = Modifier.size(44.dp),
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
