package com.noono.app.ui.blocker

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoPrimaryButton
import com.noono.app.ui.components.NoonoSecondaryButton
import com.noono.app.ui.components.NoonoSectionLabel
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType
import com.noono.app.vpn.VpnController
import kotlinx.coroutines.launch

/**
 * Экран «Стража» — локальный VPN-блокировщик.
 *
 * Тон: рыцарский, анти-стыд, без морализаторства.
 * Дизайн: кованое железо + гербовое золото (см. NoonoComponents).
 */
@Composable
fun BlockerScreen(
    onNavigateToChallenge: () -> Unit = {},
    onNavigateToRules: () -> Unit = {},
    viewModel: BlockerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Лаунчер для системного диалога VpnService.prepare().
    // На RESULT_OK стартует сервис; на RESULT_CANCELED — пользователь отказал.
    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        viewModel.markStarting(false)
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startBlocker()
        }
    }

    // Обёртка: «Поднять щит» — единая точка входа, которая сама разруливает
    // шаги consent → prepare → service start.
    val onRaiseShield: () -> Unit = onRaiseShield@{
        if (state.needsConsent) {
            viewModel.acceptConsent()
            return@onRaiseShield
        }
        scope.launch {
            val blocker = viewModel.checkPreconditions()
            if (blocker != null) return@launch

            val prepareIntent: Intent? = VpnService.prepare(context)
            if (prepareIntent != null) {
                viewModel.markStarting(true)
                vpnPermissionLauncher.launch(prepareIntent)
            } else {
                // Уже разрешено — стартуем сразу.
                viewModel.startBlocker()
            }
        }
    }

    // На холодном запуске (если сервис уже работает) — UI должен показать
    // его состояние. Контроллер уже отдаёт актуальное через state.
    LaunchedEffect(Unit) { /* no-op: подписка уже через stateIn */ }

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            // Заголовок («Стража», чтобы не путать с ежедневным подвигом
            // «Дозор разума» = разбор срыва по ABC)
            NoonoLargeTitle(text = "Стража")
            Text(
                text = "Локальный блокировщик. Без регистрации. Твои записи не покидают устройство.",
                style = NoonoType.Callout,
                color = NoonoPalette.SteelDim,
            )
            Spacer(Modifier.height(10.dp))
            NoonoHeraldicDivider()
            Spacer(Modifier.height(16.dp))

            // Статус-карточка
            StatusCard(
                running = state.running,
                blockedCount = state.blockedCount,
                pauseUntil = state.pauseUntil,
            )

            // Чекбокс согласия (если ещё не дано)
            if (state.needsConsent) {
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))
                ConsentCard()
            }

            // Сообщения об ошибках
            state.error?.let {
                Spacer(Modifier.height(NoonoDimens.SectionSpacing))
                ErrorCard(it)
            }

            Spacer(Modifier.height(20.dp))

            // Кнопки
            if (!state.running) {
                NoonoPrimaryButton(
                    text = when {
                        state.needsConsent -> "Я устанавливаю на своё устройство для самоконтроля"
                        state.isStarting -> "Запрашиваю разрешение…"
                        else -> "Поднять щит"
                    },
                    onClick = onRaiseShield,
                    enabled = !state.isStarting,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                // Hard Mode: отключение — через «Битву за щит» (математический
                // челлендж). Выключен в настройках — опускаем сразу.
                NoonoSecondaryButton(
                    text = if (state.hardModeEnabled) "Опустить щит (битва)" else "Опустить щит",
                    onClick = {
                        if (state.hardModeEnabled) {
                            onNavigateToChallenge()
                        } else {
                            viewModel.stopBlocker()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(12.dp))

            // Правила и журнал попыток — всегда доступны.
            NoonoSecondaryButton(
                text = "Правила и попытки",
                onClick = onNavigateToRules,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StatusCard(running: Boolean, blockedCount: Int, pauseUntil: Long) {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (running) "Дозор активен" else "Дозор спит",
                style = NoonoType.Title,
                color = if (running) NoonoPalette.Gold else NoonoPalette.Ink,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (running) NoonoPalette.Success else NoonoPalette.SteelDim,
                        ),
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = if (running) "щит поднят" else "щит опущен",
                    style = NoonoType.Caption2,
                    color = if (running) NoonoPalette.Success else NoonoPalette.SteelDim,
                )
            }
        }
        // Пауза после победы в «Битве за щит»: честно показываем, когда
        // дозор встанет обратно.
        if (!running && pauseUntil > System.currentTimeMillis()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Победа в битве: щит вернётся в ${formatPauseTime(pauseUntil)}",
                style = NoonoType.Caption,
                color = NoonoPalette.Gold,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            NoonoSectionLabel(text = "Заблокировано доменов")
            Spacer(Modifier.size(8.dp))
            Text(
                text = "$blockedCount",
                style = NoonoType.Mono,
                color = NoonoPalette.Gold,
            )
        }
        Spacer(Modifier.height(6.dp))
        // Честно: блокировка локальная, но остальные DNS-запросы
        // уходят выбранному резолверу — как у любого DNS-блокировщика.
        Text(
            text = "Блэклист на устройстве; заблокированные домены никуда не уходят. " +
                "Остальные DNS-запросы получает резолвер 1.1.1.1 (Cloudflare).",
            style = NoonoType.Caption2,
            color = NoonoPalette.SteelDim,
        )
    }
}

private fun formatPauseTime(epochMillis: Long): String =
    java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        .format(java.util.Date(epochMillis))

@Composable
private fun ConsentCard() {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Согласие на самоконтроль",
            style = NoonoType.Headline,
            color = NoonoPalette.Ink,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Я устанавливаю это приложение на СВОЁ устройство для самоконтроля. " +
                "Я понимаю, что блокировщик трафика — потенциально чувствительный " +
                "функционал и используется мной добровольно.",
            style = NoonoType.Callout,
            color = NoonoPalette.Steel,
        )
    }
}

@Composable
private fun ErrorCard(reason: VpnController.Reason) {
    val msg = when (reason) {
        VpnController.Reason.CONSENT_MISSING -> "Сначала подтвердите согласие на самоконтроль."
        VpnController.Reason.VPN_CONFLICT -> "Другой VPN уже активен. Отключите его или дождитесь риск-окна."
        VpnController.Reason.PERMISSION_DENIED -> "Системное разрешение на VPN отклонено."
        VpnController.Reason.INTERNAL -> "Внутренняя ошибка. Попробуйте ещё раз."
    }
    // Ошибка — не «карточка-окно», а высеченное предупреждение на клинке.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NoonoPalette.Burgundy.copy(alpha = 0.25f))
            .padding(14.dp),
    ) {
        Text(text = msg, style = NoonoType.Callout, color = NoonoPalette.Ink)
    }
}
