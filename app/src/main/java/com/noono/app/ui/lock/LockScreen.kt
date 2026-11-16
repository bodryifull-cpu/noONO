package com.noono.app.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.noono.app.ui.palette.NoonoPalette
import kotlinx.coroutines.launch

/**
 * Экран блокировки: PIN при входе в приложение.
 *
 * Биометрия (BiometricPrompt) — TODO v0.2: нужна FragmentActivity,
 * MainActivity сейчас наследует ComponentActivity.
 *
 * Анти-стыд: без «вы точно помните свой PIN?» — только нейтральная ошибка.
 */
@Composable
fun LockScreen(
    viewModel: LockViewModel = hiltViewModel(),
    onUnlocked: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
        ) {
            Text(text = "🛡", fontSize = 48.sp)
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Крепость закрыта",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = NoonoPalette.Gold,
            )
            Spacer(Modifier.height(24.dp))

            OutlinedTextField(
                value = pin,
                onValueChange = {
                    if (it.length <= 6 && it.all(Char::isDigit)) {
                        pin = it
                        error = false
                    }
                },
                label = { Text("PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                isError = error,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NoonoPalette.Gold,
                    unfocusedBorderColor = NoonoPalette.Steel.copy(alpha = 0.4f),
                    focusedLabelColor = NoonoPalette.Gold,
                    cursorColor = NoonoPalette.Gold,
                    focusedTextColor = NoonoPalette.Steel,
                    unfocusedTextColor = NoonoPalette.Steel,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            if (error) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Неверный PIN",
                    color = NoonoPalette.Burgundy,
                    fontSize = 13.sp,
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    scope.launch {
                        if (viewModel.verify(pin)) {
                            onUnlocked()
                        } else {
                            error = true
                            pin = ""
                        }
                    }
                },
                enabled = pin.length >= 4,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NoonoPalette.Gold,
                    contentColor = androidx.compose.ui.graphics.Color(0xFF1A1A1A),
                    disabledContainerColor = NoonoPalette.Steel.copy(alpha = 0.2f),
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Text("Войти", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "Данные никуда не отправляются —\nпроверка локальная.",
                fontSize = 12.sp,
                color = NoonoPalette.Steel.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
            )
        }
    }
}
