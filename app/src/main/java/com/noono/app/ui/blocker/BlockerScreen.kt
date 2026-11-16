package com.noono.app.ui.blocker

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.vpn.VpnController
import kotlinx.coroutines.launch

/**
 * Минимальный экран «Блокировщик» — proof-of-concept UI.
 *
 * Тон: рыцарский, анти-стыд, без морализаторства.
 * Цвета: тёмная тема по умолчанию + сталь + бронза.
 *
 * Полный набор экранов (онбординг, главный, календарь, дневник, зал славы,
 * настройки) реализуется отдельными Composable в v1.0. Здесь — только
 * стенд для проверки VPN-прототипа.
 */
@Composable
fun BlockerScreen(viewModel: BlockerViewModel = hiltViewModel()) {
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
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Заголовок («Стража», чтобы не путать с ежедневным подвигом
            // «Дозор разума» = разбор срыва по ABC)
            Text(
                text = "Стража",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Gold,
            )
            Text(
                text = "Локальный блокировщик. Без регистрации. Твои записи не покидают устройство.",
                fontSize = 14.sp,
                color = NoonoPalette.Steel,
            )

            Spacer(Modifier.height(8.dp))

            // Статус-карточка
            StatusCard(
                running = state.running,
                blockedCount = state.blockedCount,
            )

            // Чекбокс согласия (если ещё не дано)
            if (state.needsConsent) {
                ConsentCard()
            }

            // Сообщения об ошибках
            state.error?.let { ErrorCard(it) }

            // Кнопки
            if (!state.running) {
                Button(
                    onClick = onRaiseShield,
                    enabled = !state.isStarting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NoonoPalette.Bronze,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        when {
                            state.needsConsent -> "Я устанавливаю на своё устройство для самоконтроля"
                            state.isStarting  -> "Запрашиваю разрешение…"
                            else              -> "Поднять щит"
                        }
                    )
                }
            } else {
                Button(
                    onClick = { viewModel.stopBlocker() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NoonoPalette.Burgundy,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Опустить щит")
                }
            }
        }
    }
}

@Composable
private fun StatusCard(running: Boolean, blockedCount: Int) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = if (running) "Дозор активен" else "Дозор спит",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (running) NoonoPalette.Gold else NoonoPalette.Steel,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Заблокировано доменов: $blockedCount",
                fontSize = 14.sp,
                color = NoonoPalette.Steel,
            )
            // Честно: блокировка локальная, но остальные DNS-запросы
            // уходят выбранному резолверу — как у любого DNS-блокировщика.
            Text(
                text = "Блэклист на устройстве; заблокированные домены никуда не уходят. " +
                    "Остальные DNS-запросы получает резолвер 1.1.1.1 (Cloudflare).",
                fontSize = 12.sp,
                color = NoonoPalette.Steel,
            )
        }
    }
}

@Composable
private fun ConsentCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.SurfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = "Согласие на самоконтроль",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = NoonoPalette.Gold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Я устанавливаю это приложение на СВОЁ устройство для самоконтроля. " +
                        "Я понимаю, что блокировщик трафика — потенциально чувствительный " +
                        "функционал и используется мной добровольно.",
                fontSize = 13.sp,
                color = NoonoPalette.Steel,
            )
        }
    }
}

@Composable
private fun ErrorCard(reason: VpnController.Reason) {
    val msg = when (reason) {
        VpnController.Reason.CONSENT_MISSING   -> "Сначала подтвердите согласие на самоконтроль."
        VpnController.Reason.VPN_CONFLICT      -> "Другой VPN уже активен. Отключите его или дождитесь риск-окна."
        VpnController.Reason.PERMISSION_DENIED -> "Системное разрешение на VPN отклонено."
        VpnController.Reason.INTERNAL          -> "Внутренняя ошибка. Попробуйте ещё раз."
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = NoonoPalette.Burgundy),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = msg,
            color = Color.White,
            modifier = Modifier.padding(16.dp),
            fontSize = 13.sp,
        )
    }
}

// NoonoPalette импортируется из ui.palette.NoonoPalette
