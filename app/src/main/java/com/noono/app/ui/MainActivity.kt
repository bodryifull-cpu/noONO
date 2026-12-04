package com.noono.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import com.noono.app.R
import com.noono.app.ui.lock.LockScreen
import com.noono.app.ui.lock.LockViewModel
import com.noono.app.ui.navigation.NoonoNavHost
import com.noono.app.ui.onboarding.OnboardingViewModel
import com.noono.app.ui.palette.NoonoPalette
import dagger.hilt.android.AndroidEntryPoint

/**
 * Главная (и единственная) Activity приложения.
 *
 * Поток запуска:
 *  1. Пока DataStore/Room не отдали состояние (null) — сплэш (без NavHost,
 *     чтобы не было мигания онбординга у вернувшегося пользователя).
 *  2. Если задан PIN и сессия не разблокирована — LockScreen поверх всего.
 *  3. Иначе — NavHost; BottomBar скрыта на онбординге.
 *
 * Переход онбординг → Home происходит по факту записи onboarding_completed
 * в DataStore (эмит пересоздаёт NavHost с новым startDestination) — гонки
 * «уже ушли, ещё не записали» нет.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NoonoApp()
        }
    }
}

@Composable
fun NoonoApp(
    onboardingViewModel: OnboardingViewModel = hiltViewModel(),
    lockViewModel: LockViewModel = hiltViewModel(),
    mainViewModel: MainViewModel = hiltViewModel(),
) {
    val onboardingCompleted by onboardingViewModel.onboardingCompleted
        .collectAsStateWithLifecycle()
    val pinSet by lockViewModel.pinSet.collectAsStateWithLifecycle()

    // Автоподъём щита, если победная пауза «Битвы за щит» истекла,
    // и авто-подъём внутри риск-окна.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        mainViewModel.resumeShieldIfPauseExpired()
        mainViewModel.enforceRiskWindowOnOpen()
    }

    // Разблокировка живёт на время процесса; rememberSaveable переживает поворот.
    var unlocked by rememberSaveable { mutableStateOf(false) }

    when {
        // Состояние ещё не прочитано — сплэш, NavHost не создаём.
        onboardingCompleted == null || pinSet == null -> SplashScreen()

        // PIN задан, сессия не разблокирована — сначала LockScreen.
        pinSet == true && !unlocked -> LockScreen(onUnlocked = { unlocked = true })

        else -> {
            val completed = onboardingCompleted == true
            val navController = rememberNavController()
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                    ) {
                        NoonoNavHost(
                            onboardingCompleted = completed,
                            navController = navController,
                        )
                    }
                    if (completed) {
                        NoonoBottomBar(navController = navController)
                    }
                }
                // Церемония вручения ордена — поверх любого экрана,
                // сразу по факту награждения (см. OrderRuleEngine.newAwards).
                com.noono.app.ui.components.AwardCeremonyHost()
            }
        }
    }
}

/** Сплэш: тёмный экран с гербовым щитом, пока читается локальное состояние. */
@Composable
private fun SplashScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NoonoPalette.Background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_shield),
            contentDescription = null,
            tint = NoonoPalette.Gold,
            modifier = Modifier.size(64.dp),
        )
    }
}
