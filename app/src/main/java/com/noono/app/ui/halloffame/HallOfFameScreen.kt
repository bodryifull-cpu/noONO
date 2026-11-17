package com.noono.app.ui.halloffame

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.data.app.entity.OrderEntity
import com.noono.app.data.app.enums.OrderTier
import com.noono.app.data.app.rules.OrderProgress
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoProgress
import com.noono.app.ui.components.NoonoSectionLabel
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Зал Славы: ранг, коллекция орденов, лента вручений.
 *
 * Анти-стыд: срыв НЕ отбирает ордена, ранг и Доблесть — заслуженное остаётся.
 * Анимация вручения: пружинный выезд медальона при новом награждении.
 */
@Composable
fun HallOfFameScreen(
    viewModel: HallOfFameViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            NoonoLargeTitle(text = "Зал Славы")
            Text(
                text = "Твои заслуги — вечны. Ранение не отбирает доблестей.",
                style = NoonoType.Callout,
                color = NoonoPalette.SteelDim,
            )
            Spacer(Modifier.height(10.dp))
            NoonoHeraldicDivider()
            Spacer(Modifier.height(16.dp))

            // Ранг рыцаря.
            RankCard(state = state)
            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // Коллекция орденов.
            Text(
                text = "КОЛЛЕКЦИЯ ОРДЕНОВ",
                style = NoonoType.Caption,
                color = NoonoPalette.SteelDim,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
            state.orders.forEach { order ->
                OrderCard(order)
                Spacer(Modifier.height(8.dp))
            }

            // Лента вручений. Церемония вручения показывается глобально
            // (AwardCeremonyHost в MainActivity) — здесь только история.
            if (state.recentAwards.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "НЕДАВНИЕ ВРУЧЕНИЯ",
                    style = NoonoType.Caption,
                    color = NoonoPalette.SteelDim,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                )
                NoonoCard(modifier = Modifier.fillMaxWidth()) {
                    state.recentAwards.forEach { award ->
                        AwardRow(award)
                        if (award !== state.recentAwards.last()) {
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// Ранг
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun RankCard(state: HallUiState) {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        NoonoSectionLabel(text = "Текущий ранг")
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${state.rank.symbol} ${state.rank.displayName}",
            style = NoonoType.Title,
            color = NoonoPalette.Ink,
        )
        Text(
            text = "«${state.rank.motto}»",
            style = NoonoType.Caption2,
            color = NoonoPalette.SteelDim,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Доблесть",
                style = NoonoType.Callout,
                color = NoonoPalette.Steel,
            )
            Text(
                text = if (state.nextRankValour != null) {
                    "${state.totalValour} / ${state.nextRankValour}"
                } else {
                    "${state.totalValour} — высший ранг"
                },
                style = NoonoType.Mono,
                color = NoonoPalette.Gold,
            )
        }
        Spacer(Modifier.height(8.dp))
        NoonoProgress(value = state.rankFraction)
    }
}

// ──────────────────────────────────────────────────────────────────────
// Орден
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun OrderCard(order: OrderProgress) {
    NoonoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${order.type.symbol} ${order.type.displayName}",
                    style = NoonoType.Headline,
                    color = NoonoPalette.Ink,
                )
                Text(
                    text = "«${order.type.mottoRu}»",
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                )
            }
            // Медальоны по тирам: earned — геральдический цвет, иначе тень.
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OrderTier.entries.forEach { tier ->
                    TierMedallion(
                        tier = tier,
                        earned = tier in order.earned,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            NoonoProgress(
                value = order.fraction,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            )
            Text(
                text = if (order.target != null) {
                    "${order.progress} / ${order.target}"
                } else {
                    "полный комплект"
                },
                style = NoonoType.Mono,
                color = if (order.target != null) NoonoPalette.Steel else NoonoPalette.Gold,
            )
        }
    }
}

@Composable
private fun TierMedallion(tier: OrderTier, earned: Boolean) {
    val tint = Color(tier.heraldicColor)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (earned) tint.copy(alpha = 0.25f) else NoonoPalette.SurfaceVariant)
            .border(
                1.5.dp,
                if (earned) tint else NoonoPalette.SteelDim.copy(alpha = 0.5f),
                CircleShape,
            ),
    ) {
        if (earned) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
        }
    }
}

// ──────────────────────────────────────────────────────────────────────
// Лента вручений + церемония
// ──────────────────────────────────────────────────────────────────────

@Composable
private fun AwardRow(award: OrderEntity) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = award.type.symbol,
            fontSize = 18.sp,
        )
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${award.type.displayName} · ${award.tier.displayName}",
                style = NoonoType.Callout,
                color = NoonoPalette.Ink,
            )
        }
        Text(
            text = formatAwardDate(award.awardedAt),
            style = NoonoType.Caption2,
            color = NoonoPalette.SteelDim,
        )
    }
}

// Церемония вручения перенесена в ui/components/AwardCeremony.kt и показывается
// глобально (AwardCeremonyHost в MainActivity) — сразу по факту награждения.

private fun formatAwardDate(epochMillis: Long): String = runCatching {
    DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
}.getOrDefault("")
