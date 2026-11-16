package com.noono.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noono.app.ui.palette.NoonoPalette

/**
 * Экран Календаря — заглушка для MVP-1.
 *
 * В MVP-1 показывает заглушку с сообщением.
 * В полной версии:
 *  - 🟢 Чистый день
 *  - 🔴 Срыв (ранение)
 *  - 🟡 Справился с тягой
 *  - ⚪ Запись в дневнике
 *
 * Тап по дню → карточка дня (дополнение данных).
 */
@Composable
fun CalendarScreen() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(NoonoPalette.Background)
            .padding(top = 16.dp),
    ) {
        // Заголовок
        Text(
            text = "📅 Календарь воина",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = NoonoPalette.Gold,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Text(
            text = "Твой путь в клетках времени",
            fontSize = 13.sp,
            color = NoonoPalette.Steel.copy(alpha = 0.7f),
            modifier = Modifier.padding(bottom = 24.dp),
        )

        // Заглушка
        Card(
            colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(32.dp),
            ) {
                Text(
                    text = "📅",
                    fontSize = 40.sp,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Календарь появится вместе с твоим путём",
                    fontSize = 14.sp,
                    color = NoonoPalette.Steel,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
