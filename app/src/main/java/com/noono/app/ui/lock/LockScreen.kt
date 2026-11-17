package com.noono.app.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.noono.app.R
import com.noono.app.system.security.BiometricGate
import com.noono.app.ui.components.NoonoPrimaryButton
import com.noono.app.ui.components.NoonoSecondaryButton
import com.noono.app.ui.components.NoonoHeraldicDivider
import com.noono.app.ui.palette.NoonoPalette
import com.noono.app.ui.palette.NoonoType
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
    val context = LocalContext.current
    val biometricsEnabled by viewModel.biometricsEnabled.collectAsStateWithLifecycle()
    val showBiometricButton = biometricsEnabled && BiometricGate.canAuthenticate(context)

    // Биометрия включена — предлагаем её СРАЗУ, не дожидаясь тапа по кнопке.
    // rememberSaveable: один показ на «сессию блокировки» (переживает поворот).
    var biometricPrompted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showBiometricButton) {
        if (showBiometricButton && !biometricPrompted) {
            biometricPrompted = true
            val activity = context as? FragmentActivity ?: return@LaunchedEffect
            BiometricGate.show(
                activity = activity,
                title = "Крепость закрыта",
                subtitle = "Подтверди личность",
                onSuccess = { onUnlocked() },
            )
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = NoonoPalette.Background) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_shield),
                contentDescription = null,
                tint = NoonoPalette.Gold,
                modifier = Modifier.size(56.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Крепость закрыта",
                style = NoonoType.LargeTitle,
                color = NoonoPalette.Ink,
            )
            Text(
                text = "Введи PIN, чтобы войти",
                style = NoonoType.Callout,
                color = NoonoPalette.SteelDim,
            )
            Spacer(Modifier.height(14.dp))
            NoonoHeraldicDivider()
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
                textStyle = NoonoType.Headline.copy(textAlign = TextAlign.Center),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NoonoPalette.Gold,
                    unfocusedBorderColor = NoonoPalette.HairlineStrong,
                    focusedLabelColor = NoonoPalette.SteelDim,
                    unfocusedLabelColor = NoonoPalette.SteelDim,
                    cursorColor = NoonoPalette.Gold,
                    focusedTextColor = NoonoPalette.Ink,
                    unfocusedTextColor = NoonoPalette.Ink,
                    errorBorderColor = NoonoPalette.Burgundy,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            if (error) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Неверный PIN",
                    style = NoonoType.Caption,
                    color = NoonoPalette.Burgundy,
                )
            }

            Spacer(Modifier.height(24.dp))

            NoonoPrimaryButton(
                text = "Войти",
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
                modifier = Modifier.fillMaxWidth(),
            )

            if (showBiometricButton) {
                Spacer(Modifier.height(12.dp))
                NoonoSecondaryButton(
                    text = "Войти по биометрии",
                    onClick = {
                        val activity = context as? FragmentActivity ?: return@NoonoSecondaryButton
                        BiometricGate.show(
                            activity = activity,
                            title = "Крепость закрыта",
                            subtitle = "Подтверди личность",
                            onSuccess = { onUnlocked() },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "Данные никуда не отправляются — проверка локальная.",
                style = NoonoType.Caption2,
                color = NoonoPalette.SteelDim,
                textAlign = TextAlign.Center,
            )
        }
    }
}
