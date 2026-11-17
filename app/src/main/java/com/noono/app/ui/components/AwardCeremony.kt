package com.noono.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.noono.app.data.app.entity.OrderEntity
import com.noono.app.data.app.rules.OrderRuleEngine
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay

/**
 * Вьюмодель-прослойка: отдаёт глобальный поток вручений орденов.
 */
@HiltViewModel
class AwardCeremonyViewModel @Inject constructor(
    orderRuleEngine: OrderRuleEngine,
) : ViewModel() {
    val newAwards = orderRuleEngine.newAwards
}

/**
 * Глобальная церемония вручения: слушает [OrderRuleEngine.newAwards] и показывает
 * оверлей поверх ЛЮБОГО экрана сразу, как только орден вручён — не дожидаясь
 * входа в Зал Славы. Ставится один раз в корень композиции (MainActivity).
 */
@Composable
fun AwardCeremonyHost(
    viewModel: AwardCeremonyViewModel = hiltViewModel(),
) {
    var current by remember { mutableStateOf<OrderEntity?>(null) }
    LaunchedEffect(Unit) {
        viewModel.newAwards.collect { current = it }
    }
    current?.let { award ->
        LaunchedEffect(award.id, award.awardedAt) {
            delay(2_800)
            current = null
        }
        AwardCeremonyOverlay(award = award)
    }
}

/** Полноэкранная церемония вручения: скрим + медальон с пружинным выездом. */
@Composable
fun AwardCeremonyOverlay(award: OrderEntity) {
    val tint = Color(award.tier.heraldicColor)
    // Вход — через флаг: первая композиция рисует стартовое значение,
    // следующая кадр запускает пружину к 1f (animateFloatAsState в Compose 1.6
    // не принимает initialValue — анимация идёт от текущего значения).
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealed = true }

    // Пружина с лёгким overshoot — награда «выстреливает», как положено
    // momentum-событию (damping medium bouncy по гайду Designing Fluid Interfaces).
    val scale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.6f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "awardScale",
    )
    val scrimAlpha by animateFloatAsState(
        targetValue = if (revealed) 0.85f else 0f,
        label = "scrimAlpha",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = scrimAlpha }
            .background(Color.Black),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(scale)
                .alpha(scrimAlpha)
                .padding(32.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.2f))
                    .border(2.dp, tint, CircleShape),
            ) {
                Text(text = award.type.symbol, fontSize = 44.sp)
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Новый орден",
                style = NoonoType.Caption,
                color = NoonoPalette.Steel,
            )
            Text(
                text = award.type.displayName,
                style = NoonoType.Title,
                color = NoonoPalette.Gold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "${award.tier.displayName} · «${award.type.motto}»",
                style = NoonoType.Callout,
                color = NoonoPalette.Steel,
                textAlign = TextAlign.Center,
            )
        }
    }
}
