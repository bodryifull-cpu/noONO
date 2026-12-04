package com.noono.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.noono.app.ui.blocker.BlockerScreen
import com.noono.app.ui.calendar.CalendarScreen
import com.noono.app.ui.analytics.AnalyticsScreen
import com.noono.app.ui.challenge.ChallengeScreen
import com.noono.app.ui.day.DayScreen
import com.noono.app.ui.diary.DiaryEntryScreen
import com.noono.app.ui.diary.DiaryScreen
import com.noono.app.ui.halloffame.HallOfFameScreen
import com.noono.app.ui.home.HomeScreen
import com.noono.app.ui.onboarding.OnboardingScreen
import com.noono.app.ui.relapse.RelapseScreen
import com.noono.app.ui.settings.SettingsScreen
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

    /** Карточка срыва (КПТ). Без аргумента — новый срыв, с relapseId — дозаполнение. */
    const val RELAPSE = "relapse"
    fun relapseRoute(relapseId: Long? = null, date: String? = null): String {
        val params = buildList {
            relapseId?.let { add("relapseId=$it") }
            date?.let { add("date=$it") }
        }
        return if (params.isEmpty()) RELAPSE else "$RELAPSE?${params.joinToString("&")}"
    }

    /** Карточка дня календаря. */
    const val DAY = "day"
    fun dayRoute(date: String): String = "$DAY/$date"

    /** Дневник. */
    const val DIARY = "diary"
    const val DIARY_ENTRY = "diary_entry"

    /** Аналитика пути. */
    const val ANALYTICS = "analytics"

    /** Настройки и безопасность. */
    const val SETTINGS = "settings"

    /** Битва за щит (Hard Mode): математический челлендж на отключение. */
    const val CHALLENGE = "challenge"

    /** Правила блокировки и журнал попыток. */
    const val SHIELD_RULES = "shield_rules"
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
                onNavigateToRelapse = { navController.navigate(NavDestinations.relapseRoute()) },
                onNavigateToAnalytics = { navController.navigate(NavDestinations.ANALYTICS) },
                onNavigateToSettings = { navController.navigate(NavDestinations.SETTINGS) },
            )
        }

        composable(NavDestinations.SOS) {
            SosScreen(
                onDone = { navController.popBackStack() },
                onNavigateToRelapse = { relapseId ->
                    navController.navigate(NavDestinations.relapseRoute(relapseId))
                },
            )
        }

        composable(
            route = "${NavDestinations.RELAPSE}?relapseId={relapseId}&date={date}",
            arguments = listOf(
                navArgument("relapseId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument("date") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) {
            RelapseScreen(onDone = { navController.popBackStack() })
        }

        composable(NavDestinations.BLOCKER) {
            BlockerScreen(
                onNavigateToChallenge = { navController.navigate(NavDestinations.CHALLENGE) },
                onNavigateToRules = { navController.navigate(NavDestinations.SHIELD_RULES) },
            )
        }

        composable(NavDestinations.SHIELD_RULES) {
            com.noono.app.ui.shield.ShieldRulesScreen()
        }

        composable(NavDestinations.CALENDAR) {
            CalendarScreen(
                onNavigateToDay = { date -> navController.navigate(NavDestinations.dayRoute(date)) },
            )
        }

        composable(
            route = "${NavDestinations.DAY}/{date}",
            arguments = listOf(navArgument("date") { type = NavType.StringType }),
        ) {
            DayScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToNewRelapse = { date ->
                    navController.navigate(NavDestinations.relapseRoute(date = date))
                },
                onNavigateToEditRelapse = { relapseId ->
                    navController.navigate(NavDestinations.relapseRoute(relapseId = relapseId))
                },
            )
        }

        composable(NavDestinations.HALL_OF_FAME) {
            HallOfFameScreen()
        }

        composable(NavDestinations.DIARY) {
            DiaryScreen(
                onNavigateToNewEntry = { navController.navigate(NavDestinations.DIARY_ENTRY) },
            )
        }

        composable(NavDestinations.DIARY_ENTRY) {
            DiaryEntryScreen(onDone = { navController.popBackStack() })
        }

        composable(NavDestinations.ANALYTICS) {
            AnalyticsScreen()
        }

        composable(NavDestinations.SETTINGS) {
            SettingsScreen()
        }

        composable(NavDestinations.CHALLENGE) {
            ChallengeScreen(onDone = { navController.popBackStack() })
        }
    }
}
