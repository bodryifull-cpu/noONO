package com.noono.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.noono.app.ui.navigation.NavDestinations
import com.noono.app.ui.palette.NoonoPalette

/**
 * Нижняя навигационная панель (4 таба).
 *
 * Стиль:
 *  - Активный таб — золотая иконка
 *  - Неактивный таб — стальная иконка
 *  - Фон — графитовая поверхность
 *
 * Табы:
 *  1. 🏠 Главная
 *  2. 🛡 Блокировщик
 *  3. 📅 Календарь
 *  4. ⚔ Зал славы
 */
@Composable
fun NoonoBottomBar(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Surface(
        color = NoonoPalette.Surface,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .drawBehind {
                // Hairline-разделитель сверху — как у Apple, а не тяжёлая тень.
                drawLine(
                    color = NoonoPalette.HairlineStrong,
                    start = androidx.compose.ui.geometry.Offset(0f, 0f),
                    end = androidx.compose.ui.geometry.Offset(size.width, 0f),
                    strokeWidth = 1f,
                )
            },
    ) {
        NavigationBar(
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val items = listOf(
                BottomNavItem.Home,
                BottomNavItem.Diary,
                BottomNavItem.Blocker,
                BottomNavItem.Calendar,
                BottomNavItem.HallOfFame,
            )

            items.forEach { item ->
                val isSelected = currentRoute == item.route
                NavigationBarItem(
                    icon = {
                        // Стандартная раскладка таба: иконка над подписью —
                        // подписи не режутся и не переносятся.
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = if (isSelected) NoonoPalette.Gold else NoonoPalette.SteelDim,
                            )
                            Text(
                                text = item.label,
                                style = com.noono.app.ui.palette.NoonoType.Caption,
                                fontWeight = if (isSelected) {
                                    androidx.compose.ui.text.font.FontWeight.Bold
                                } else {
                                    androidx.compose.ui.text.font.FontWeight.Medium
                                },
                                maxLines = 1,
                                softWrap = false,
                                color = if (isSelected) NoonoPalette.Gold else NoonoPalette.SteelDim,
                            )
                        }
                    },
                    selected = isSelected,
                    onClick = {
                        navController.navigate(item.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.Transparent,
                        unselectedIconColor = Color.Transparent,
                        indicatorColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}

/**
 * Элемент нижней навигации.
 */
private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    companion object {
        val Home = BottomNavItem(
            route = NavDestinations.HOME,
            label = "Главная",
            icon = Icons.Default.Home,
        )
        val Diary = BottomNavItem(
            route = NavDestinations.DIARY,
            label = "Дневник",
            icon = Icons.Default.Edit,
        )
        val Blocker = BottomNavItem(
            route = NavDestinations.BLOCKER,
            // Коротко: в ряд с иконкой длинное слово не влезает. «Щит» = тот же смысл.
            label = "Щит",
            icon = Icons.Default.Lock,
        )
        val Calendar = BottomNavItem(
            route = NavDestinations.CALENDAR,
            label = "Календарь",
            icon = Icons.Default.DateRange,
        )
        val HallOfFame = BottomNavItem(
            route = NavDestinations.HALL_OF_FAME,
            label = "Зал славы",
            icon = Icons.Default.Star,
        )
    }
}
