package com.noono.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import com.noono.app.ui.palette.NoonoPalette

/**
 * Верхняя панель приложения.
 *
 * Стиль:
 *  - Тёмная поверхность с тонкой золотой линией-разделителем снизу
 *  - Золотой заголовок (геральдический стиль)
 *  - Опциональная кнопка «назад» (стрелка влево)
 *  - Опциональный правый слот для доп. элементов
 *
 * Используется на внутренних экранах (Home, Blocker, Calendar, HallOfFame).
 * На онбординге не отображается.
 */
@Composable
fun NoonoTopBar(
    title: String,
    subtitle: String? = null,
    showBack: Boolean = false,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
    titleFontSize: TextUnit = 20.sp,
    content: @Composable RowScope.() -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBack) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Назад",
                    tint = NoonoPalette.Gold,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .clickable { onBack() },
                )
            }

            Text(
                text = title,
                fontSize = titleFontSize,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Gold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // Правый слот для доп. элементов (настройки, меню и т.д.)
            Row(
                modifier = Modifier.padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                content()
            }
        }

        subtitle?.let { sub ->
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = sub,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = NoonoPalette.Steel,
                modifier = Modifier.padding(start = if (showBack) 32.dp else 0.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Золотая линия-разделитель
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(NoonoPalette.Gold.copy(alpha = 0.3f)),
        )
    }
}
