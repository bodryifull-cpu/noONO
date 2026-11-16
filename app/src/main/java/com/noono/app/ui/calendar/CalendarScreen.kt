package com.noono.app.ui.calendar

import androidx.compose.foundation.background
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
import com.noono.app.ui.palette.NoonoDimens
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType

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
    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoonoDimens.ScreenPadding, vertical = 16.dp),
        ) {
            NoonoLargeTitle(
                text = "Календарь воина",
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Твой путь в клетках времени",
                style = NoonoType.Callout,
                color = NoonoPalette.SteelDim,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(24.dp))

            // Заглушка
            NoonoCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                ) {
                    Text(
                        text = "Календарь появится вместе с твоим путём",
                        style = NoonoType.Body,
                        color = NoonoPalette.Steel,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
