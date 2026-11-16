package com.noono.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType

/**
 * Компонент-кит noONO: рыцарская эстетика + сдержанность Apple.
 *
 * Физика взаимодействия (Designing Fluid Interfaces, WWDC 2018):
 *  - фидбек на нажатие — мгновенный, пружинный scale 0.96 (damping medium bouncy);
 *  - без ripple-«плесков» — вместо них материальное сжатие кнопки;
 *  - границы карточек — hairline, поверхность почти плоская.
 */

// Фидбек нажатия: пружина, а не tween — движение можно «поймать» на полпути.
private val pressSpring = spring<Float>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessHigh,
)

/** Карточка: графитовая поверхность + hairline-граница + мягкое сжатие при тапе. */
@Composable
fun NoonoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = pressSpring,
        label = "cardPress",
    )
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(NoonoDimens.CardRadius))
            .background(NoonoPalette.Surface)
            .border(1.dp, NoonoPalette.Hairline, RoundedCornerShape(NoonoDimens.CardRadius))
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(NoonoDimens.CardPadding),
        content = content,
    )
}

/** Заголовок-раздел: мелкий полужирный стальной текст (как section header у Apple). */
@Composable
fun NoonoSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = NoonoPalette.Steel,
) {
    Text(text = text, style = NoonoType.Caption, color = color, modifier = modifier)
}

/** Крупный заголовок экрана (large title). */
@Composable
fun NoonoLargeTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(text = text, style = NoonoType.LargeTitle, color = NoonoPalette.Ink, modifier = modifier)
}

@Composable
private fun NoonoButtonSurface(
    onClick: () -> Unit,
    enabled: Boolean,
    container: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = pressSpring,
        label = "btnPress",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(NoonoDimens.ButtonHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.4f
            }
            .clip(RoundedCornerShape(NoonoDimens.ControlRadius))
            .background(container)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/** Главное действие экрана: золото на тёмном. */
@Composable
fun NoonoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    NoonoButtonSurface(
        onClick = onClick,
        enabled = enabled,
        container = NoonoPalette.Gold,
        contentColor = NoonoPalette.Background,
        modifier = modifier,
    ) {
        Text(text = text, style = NoonoType.Headline)
    }
}

/** Вторичное действие: тональная кнопка. */
@Composable
fun NoonoSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    NoonoButtonSurface(
        onClick = onClick,
        enabled = enabled,
        container = NoonoPalette.SurfaceVariant,
        contentColor = NoonoPalette.Steel,
        modifier = modifier
            .border(1.dp, NoonoPalette.Hairline, RoundedCornerShape(NoonoDimens.ControlRadius)),
    ) {
        Text(text = text, style = NoonoType.Headline)
    }
}

/** Текстовая кнопка (plain) — третичное действие. */
@Composable
fun NoonoPlainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = NoonoPalette.Gold,
    style: TextStyle = NoonoType.Callout,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        targetValue = when {
            !enabled -> 0.4f
            pressed -> 0.6f
            else -> 1f
        },
        label = "plainAlpha",
    )
    Text(
        text = text,
        style = style,
        color = color,
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

/** Выбираемый чип (теги, градации настроения). */
@Composable
fun NoonoChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = NoonoPalette.Gold,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = pressSpring,
        label = "chipPress",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(NoonoDimens.ChipRadius))
            .background(
                if (selected) NoonoPalette.SurfaceVariant else Color.Transparent,
            )
            .border(
                1.dp,
                if (selected) selectedColor.copy(alpha = 0.6f) else NoonoPalette.HairlineStrong,
                RoundedCornerShape(NoonoDimens.ChipRadius),
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = NoonoType.Callout,
            color = if (selected) selectedColor else NoonoPalette.Steel,
        )
    }
}

/** Тонкий прогресс-бар: 4dp, скруглённый, золото на треке-графите. */
@Composable
fun NoonoProgress(
    value: Float,
    modifier: Modifier = Modifier,
    color: Color = NoonoPalette.Gold,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(NoonoPalette.SurfaceVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(value.coerceIn(0f, 1f))
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color),
        )
    }
}

/** Горизонтальный ряд статистики с hairline-разделителями. */
@Composable
fun NoonoStatRow(
    stats: List<Triple<String, String, String>>, // label, value, unit
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        stats.forEachIndexed { index, (label, value, unit) ->
            if (index > 0) {
                Spacer(
                    Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(NoonoPalette.HairlineStrong),
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = value,
                    style = NoonoType.Title,
                    color = NoonoPalette.Ink,
                )
                Text(
                    text = if (unit.isBlank()) label else "$label, $unit",
                    style = NoonoType.Caption2,
                    color = NoonoPalette.SteelDim,
                )
            }
        }
    }
}
