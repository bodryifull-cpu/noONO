package com.noono.app.ui.halloffame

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
 * Экран Зала Славы — заглушка для MVP-1.
 *
 * В полной версии:
 *  1. Подвиги сегодня + Доблесть
 *  2. Коллекция орденов (бронза/серебро/золото/гранд)
 *  3. Лента вручений
 *  4. Ранг рыцаря (Новобранец → Оруженосец → Рыцарь → Командор → Гранд-мастер)
 *
 * Анти-стыд: срыв НЕ отбирает ордена/ранг/Доблесть.
 */
@Composable
fun HallOfFameScreen() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .background(NoonoPalette.Background)
            .padding(top = 16.dp),
    ) {
        // Заголовок
        Text(
            text = "⚔ Зал Славы",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = NoonoPalette.Gold,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Text(
            text = "Твои заслуги — вечны. Даже рыцарь, получивший ранение, не теряет своих доблестей.",
            fontSize = 13.sp,
            color = NoonoPalette.Steel.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        )

        // Текущий ранг (заглушка)
        Card(
            colors = CardDefaults.cardColors(containerColor = NoonoPalette.Surface),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp),
            ) {
                Text(
                    text = "🪶",
                    fontSize = 36.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "\"Initium viae\" — Начало пути",
                    fontSize = 12.sp,
                    color = NoonoPalette.Steel.copy(alpha = 0.6f),
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        // Пустое состояние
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
                    text = "🏅",
                    fontSize = 40.sp,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Подвиги и ордена появятся, когда начнёшь путь",
                    fontSize = 14.sp,
                    color = NoonoPalette.Steel,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
