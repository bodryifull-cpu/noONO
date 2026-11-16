package com.noono.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.noono.app.ui.blocker.BlockerScreen
import com.noono.app.ui.calendar.CalendarScreen
import com.noono.app.ui.halloffame.HallOfFameScreen
import com.noono.app.ui.home.HomeScreen
import com.noono.app.ui.onboarding.OnboardingScreen
import com.noono.app.ui.sos.SosScreen

/**
 * Навигационные маршруты приложения noONO.
 *
 * Структура:
 *  1. Onboarding — первый запуск (3 страницы)
 *  2. Home — главный экран (счётчик, SOS, подвиги, VPN)
 *  3. Sos — SOS-таймер (urge surfing)
 *  4. Blocker — экран блокировщика (VPN-детали)
 *  5. Calendar — календарь (заглушка для MVP-1)
 *  6. HallOfFame — зал славы (ордена, подвиги, ранг)
 */
object NavDestinations {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SOS = "sos"
    const val BLOCKER = "blocker"
    const val CALENDAR = "calendar"
    const val HALL_OF_FAME = "hall_of_fame"
}

/**
 * Навигационный граф приложения.
 *
 * Стартовая страница определяется состоянием онбординга:
 *  - если онбординг не пройден → NavDestinations.ONBOARDING
 *  - если пройден → NavDestinations.HOME
 *
 * Вызывается только когда состояние УЖЕ прочитано (см. NoonoApp):
 * startDestination не меняется «на ходу» из-за загрузки, а переход
 * онбординг → Home происходит пересозданием графа по факту записи флага.
 */
@Composable
fun NoonoNavHost(
    onboardingCompleted: Boolean,
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val startDestination = if (onboardingCompleted) {
        NavDestinations.HOME
    } else {
        NavDestinations.ONBOARDING
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable(NavDestinations.ONBOARDING) {
            // Навигация на Home не нужна: запись флага в DataStore
            // пересоздаст граф со startDestination = HOME.
            OnboardingScreen()
        }

        composable(NavDestinations.HOME) {
            HomeScreen(
                onNavigateToBlocker = { navController.navigate(NavDestinations.BLOCKER) },
                onNavigateToSos = { navController.navigate(NavDestinations.SOS) },
            )
        }

        composable(NavDestinations.SOS) {
            SosScreen(onDone = { navController.popBackStack() })
        }

        composable(NavDestinations.BLOCKER) {
            BlockerScreen()
        }

        composable(NavDestinations.CALENDAR) {
            CalendarScreen()
        }

        composable(NavDestinations.HALL_OF_FAME) {
            HallOfFameScreen()
        }
    }
}
