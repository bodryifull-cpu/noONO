package com.noono.app.ui.halloffame

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.noono.app.ui.components.NoonoCard
import com.noono.app.ui.components.NoonoLargeTitle
import com.noono.app.ui.components.NoonoSectionLabel
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType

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
    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            NoonoLargeTitle(
                text = "Зал Славы",
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Твои заслуги — вечны. Рыцарь, получивший ранение, не теряет доблестей.",
                style = NoonoType.Callout,
                color = NoonoPalette.SteelDim,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(24.dp))

            // Текущий ранг (заглушка)
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    NoonoSectionLabel(text = "Текущий ранг")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Новобранец",
                        style = NoonoType.Title,
                        color = NoonoPalette.Ink,
                    )
                    Text(
                        text = "«Initium viae» — Начало пути",
                        style = NoonoType.Caption2,
                        color = NoonoPalette.SteelDim,
                    )
                }
            }

            Spacer(Modifier.height(NoonoDimens.SectionSpacing))

            // Пустое состояние
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                ) {
                    Text(
                        text = "Подвиги и ордена появятся, когда начнёшь путь",
                        style = NoonoType.Body,
                        color = NoonoPalette.Steel,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
