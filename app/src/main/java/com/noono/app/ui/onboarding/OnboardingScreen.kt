package com.noono.app.ui.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.noono.app.ui.palette.NoonoPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/**
 * Экран онбординга — 3 страницы.
 *
 * Страницы:
 *  0. 🧠 Наука — КПТ, urge surfing, HRT, дофамин, relapse prevention
 *  1. 🔒 Приватность — честно: что локально, что уходит (DNS-резолверу)
 *  2. 📅 Дата старта + напоминание + PIN + маскировка + обязательное согласие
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

    val pageGradients = listOf(
        Brush.verticalGradient(
            colors = listOf(NoonoPalette.Burgundy.copy(alpha = 0.4f), NoonoPalette.Background),
        ),
        Brush.verticalGradient(
            colors = listOf(NoonoPalette.DeepBlue.copy(alpha = 0.3f), NoonoPalette.Background),
        ),
        Brush.verticalGradient(
            colors = listOf(NoonoPalette.Bronze.copy(alpha = 0.2f), NoonoPalette.Background),
        ),
    )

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
                    0 -> OnboardingPageScience(gradient = pageGradients[0])
                    1 -> OnboardingPagePrivacy(gradient = pageGradients[1])
                    2 -> OnboardingPageStartDate(
                        gradient = pageGradients[2],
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
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                ) {
                    Button(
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
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NoonoPalette.Gold,
                            contentColor = Color(0xFF1A1A1A),
                            disabledContainerColor = NoonoPalette.Steel.copy(alpha = 0.2f),
                            disabledContentColor = NoonoPalette.Steel.copy(alpha = 0.5f),
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    ) {
                        Text("⚔ Начать путь", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    if (!consentGiven) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Чтобы начать, подтверди согласие выше",
                            fontSize = 12.sp,
                            color = NoonoPalette.Steel.copy(alpha = 0.6f),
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
        horizontalArrangement = Arrangement.Center, // было Start — точки уезжали влево
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        repeat(totalPages) { index ->
            Box(
                modifier = Modifier
                    .padding(6.dp) // тап-зона/визуальный отступ
                    .size(if (index == currentPage) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        color = if (index == currentPage) {
                            NoonoPalette.Gold
                        } else {
                            NoonoPalette.Steel.copy(alpha = 0.3f)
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
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        if (currentPage > 0) {
            OutlinedButton(
                onClick = onPrevious,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NoonoPalette.Steel),
                border = BorderStroke(1.dp, NoonoPalette.Steel.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("← Назад", fontSize = 13.sp)
            }
        } else {
            Spacer(modifier = Modifier.height(1.dp))
        }

        TextButton(onClick = onNext) {
            Text("Далее →", color = NoonoPalette.Gold, fontSize = 14.sp)
        }

        if (currentPage < 2) {
            // Тап-зона ≥48dp через TextButton
            TextButton(onClick = onSkip) {
                Text(
                    "Пропустить",
                    color = NoonoPalette.Steel.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                )
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// Страница 0: Наука 🧠
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun OnboardingPageScience(gradient: Brush) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().background(gradient))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp),
        ) {
            PulsingIcon(symbol = "🧠", size = 80.dp)
            Spacer(Modifier.height(24.dp))

            Text(
                text = "Твой щит — наука",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Gold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))

            SciencePoint("КПТ", "Карточка срыва по схеме ABC: триггер → мысль → действие")
            SciencePoint("Urge Surfing", "Тяга — это волна. Её можно переждать, не сдаваясь")
            SciencePoint("HRT", "Тягу перебивает конкурирующее действие: прогулка, холодный душ, 20 отжиманий")
            SciencePoint("Дофамин", "Восстановление системы вознаграждения — шаг за шагом")
            SciencePoint("Relapse Prevention", "Срыв — это ранение в бою, а не позор")

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Каждый рыцарь знает: враг — не ты, а ловушки мозга",
                fontSize = 13.sp,
                color = NoonoPalette.Steel,
                textAlign = TextAlign.Center,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            )
        }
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
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Steel,
            )
            Text(
                text = description,
                fontSize = 12.sp,
                color = NoonoPalette.Steel.copy(alpha = 0.7f),
            )
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// Страница 1: Приватность 🔒 (честная версия)
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun OnboardingPagePrivacy(gradient: Brush) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().background(gradient))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp),
        ) {
            PulsingIcon(symbol = "🔒", size = 80.dp)
            Spacer(Modifier.height(24.dp))

            Text(
                text = "Дневник не покидает устройство",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Gold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))

            // Честно: что защищено локально
            PrivacyPoint(icon = "✓", text = "Нет регистрации, аккаунтов, облаков", isPositive = true)
            PrivacyPoint(icon = "✓", text = "Дневник, срывы и статистика — только в локальной базе на устройстве", isPositive = true)
            PrivacyPoint(icon = "✓", text = "Нет аналитики, трекеров, сторонних SDK", isPositive = true)
            PrivacyPoint(icon = "✓", text = "Резервное копирование в облако запрещено", isPositive = true)
            PrivacyPoint(icon = "✓", text = "Вход по PIN (биометрия — в следующем обновлении)", isPositive = true)
            // Честно: единственное, что уходит наружу при активном блокировщике
            PrivacyPoint(
                icon = "•",
                text = "При включённом блокировщике DNS-запросы уходят выбранному резолверу (по умолчанию Cloudflare 1.1.1.1) — как у любого VPN-блокировщика. Твои записи — никогда.",
                isPositive = false,
            )

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Твои данные — как в крепости. Ключ только у тебя.",
                fontSize = 13.sp,
                color = NoonoPalette.Steel,
                textAlign = TextAlign.Center,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            )
        }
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
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (isPositive) NoonoPalette.Success else NoonoPalette.Steel.copy(alpha = 0.7f),
        )
        Text(
            text = text,
            fontSize = 13.sp,
            color = if (isPositive) NoonoPalette.Steel else NoonoPalette.Steel.copy(alpha = 0.7f),
        )
    }
}

// ──────────────────────────────────────────────────────────────────────
// Страница 2: Дата старта 📅
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun OnboardingPageStartDate(
    gradient: Brush,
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
    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().background(gradient))

        // verticalScroll: на маленьких экранах контент обязан скроллиться
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 16.dp),
        ) {
            PulsingIcon(symbol = "📅", size = 64.dp)
            Spacer(Modifier.height(16.dp))

            Text(
                text = "Выбери дату начала",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Gold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))

            DateSelector(selectedDate = selectedDate, onDateSelected = onDateSelected)
            Spacer(Modifier.height(16.dp))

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

            Spacer(Modifier.height(16.dp))

            SettingToggle(
                label = "Режим маскировки",
                description = "Иконка и название «Заметки» (в следующем обновлении)",
                checked = disguiseMode,
                onCheckedChanged = onDisguiseModeChanged,
            )

            Spacer(Modifier.height(16.dp))

            // PIN (опционально, 4–6 цифр)
            PinInput(pin = pin, onPinChanged = onPinChanged)

            Spacer(Modifier.height(20.dp))

            ConsentCheckbox(checked = consentGiven, onCheckedChanged = onConsentGivenChanged)

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Первый шаг — самый смелый.",
                fontSize = 13.sp,
                color = NoonoPalette.Steel,
                textAlign = TextAlign.Center,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateSelector(
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
) {
    var showDialog by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showDialog = true },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "Дата старта",
                fontSize = 12.sp,
                color = NoonoPalette.Steel,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = selectedDate.format(
                    DateTimeFormatter.ofPattern("dd MMMM yyyy", java.util.Locale.getDefault()),
                ),
                fontSize = 16.sp,
                color = NoonoPalette.Gold,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "нажми для выбора",
                fontSize = 11.sp,
                color = NoonoPalette.Steel.copy(alpha = 0.5f),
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

    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showDialog = true },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "Время напоминания",
                fontSize = 12.sp,
                color = NoonoPalette.Steel,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "%02d:%02d".format(time.first, time.second),
                fontSize = 16.sp,
                color = NoonoPalette.Gold,
                fontWeight = FontWeight.Bold,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            )
            Text(
                text = "нажми для выбора",
                fontSize = 11.sp,
                color = NoonoPalette.Steel.copy(alpha = 0.5f),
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
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "PIN для входа",
                fontSize = 14.sp,
                color = NoonoPalette.Steel,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "4–6 цифр. Необязательно, но надёжно закрывает дневник от чужих глаз.",
                fontSize = 11.sp,
                color = NoonoPalette.Steel.copy(alpha = 0.6f),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) onPinChanged(it) },
                placeholder = { Text("····") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NoonoPalette.Gold,
                    unfocusedBorderColor = NoonoPalette.Steel.copy(alpha = 0.4f),
                    cursorColor = NoonoPalette.Gold,
                    focusedTextColor = NoonoPalette.Gold,
                    unfocusedTextColor = NoonoPalette.Steel,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SettingToggle(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChanged: (Boolean) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    color = NoonoPalette.Steel,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = description,
                    fontSize = 11.sp,
                    color = NoonoPalette.Steel.copy(alpha = 0.6f),
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChanged,
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedTrackColor = NoonoPalette.Gold,
                    uncheckedTrackColor = NoonoPalette.Steel.copy(alpha = 0.3f),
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
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Burgundy.copy(alpha = 0.2f)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NoonoPalette.Burgundy.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChanged(!checked) } // тап по всей карточке
                .padding(16.dp),
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChanged,
                colors = androidx.compose.material3.CheckboxDefaults.colors(
                    checkedColor = NoonoPalette.Gold,
                    uncheckedColor = NoonoPalette.Steel,
                ),
            )
            Text(
                text = "Я устанавливаю на СВОЁ устройство для самоконтроля",
                fontSize = 13.sp,
                color = NoonoPalette.Steel,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// Утилитарные composables
// ──────────────────────────────────────────────────────────────────────

/** Пульсирующая иконка-эмодзи (scale 1.0 → 1.15 → 1.0). */
@Composable
private fun PulsingIcon(
    symbol: String,
    size: androidx.compose.ui.unit.Dp,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .scale(scale)
            .clip(CircleShape)
            .background(NoonoPalette.Surface.copy(alpha = 0.5f))
            .border(
                border = BorderStroke(2.dp, NoonoPalette.Gold.copy(alpha = 0.4f)),
                shape = CircleShape,
            ),
    ) {
        Text(text = symbol, fontSize = (size.value * 0.5).sp)
    }
}
