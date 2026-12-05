package com.cardbaz.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cardbaz.app.components.HomeTab
import com.cardbaz.app.game.GharatSetupScreen
import com.cardbaz.app.game.GharatTableScreen
import com.cardbaz.app.screens.DashboardScreen
import com.cardbaz.app.screens.HistoryScreen
import com.cardbaz.app.screens.LeaderboardScreen
import com.cardbaz.app.screens.LoginScreen
import com.cardbaz.app.screens.OnlineSoonScreen
import com.cardbaz.app.screens.ProfileScreen
import com.cardbaz.app.screens.SettingsScreen
import com.cardbaz.app.screens.TutorialScreen
import com.cardbaz.game.ai.AiDifficulty
import com.cardbaz.game.engine.GharatRules
import com.cardbaz.game.engine.Seat

@Composable
fun CardBazApp(startRoute: String = Routes.LOGIN) {
    val navController = rememberNavController()
    AppNavHost(navController, startRoute)
}

@Composable
private fun AppNavHost(nav: NavHostController, startRoute: String) {
    val firstRoute = if (startRoute in Routes.debugDestinations.map { it.first }) {
        startRoute
    } else {
        Routes.LOGIN
    }

    fun open(route: String) {
        nav.navigate(route) { launchSingleTop = true }
    }

    fun homeTab(tab: HomeTab) {
        val route = when (tab) {
            HomeTab.HOME -> Routes.DASHBOARD
            HomeTab.HISTORY -> Routes.HISTORY
            HomeTab.LEADERBOARD -> Routes.LEADERBOARD
            HomeTab.PROFILE -> Routes.PROFILE
        }
        nav.navigate(route) {
            popUpTo(Routes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun goHome() {
        nav.navigate(Routes.DASHBOARD) {
            popUpTo(Routes.DASHBOARD) { inclusive = true }
        }
    }

    NavHost(navController = nav, startDestination = firstRoute) {
        composable(Routes.LOGIN) {
            LoginScreen(onEnter = {
                nav.navigate(Routes.DASHBOARD) {
                    popUpTo(Routes.LOGIN) { inclusive = true }
                }
            })
        }
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                onStart = { open(Routes.SETUP) },
                onOffline = { open(Routes.SETUP) },
                onOnline = { open(Routes.ONLINE) },
                onTab = ::homeTab,
                onSettings = { open(Routes.SETTINGS) },
                onTutorial = { open(Routes.TUTORIAL) }
            )
        }
        composable(Routes.SETUP) {
            GharatSetupScreen(
                onBack = { nav.popBackStack() },
                onStart = { rules, difficulty, resume, humanSeats ->
                    nav.navigate(Routes.gharatGame(rules, difficulty, resume, humanSeats)) {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(
            route = Routes.GHARAT_GAME,
            arguments = listOf(
                navArgument("players") { type = NavType.IntType },
                navArgument("team") { type = NavType.BoolType },
                navArgument("target") { type = NavType.IntType },
                navArgument("difficulty") { type = NavType.IntType },
                navArgument("resume") { type = NavType.BoolType },
                navArgument("humans") { type = NavType.IntType }
            )
        ) { entry ->
            val args = entry.arguments
            val players = (args?.getInt("players") ?: 4).coerceIn(2, 4)
            val team = (args?.getBoolean("team") ?: false) && players == 4
            val target = (args?.getInt("target") ?: 200).coerceIn(50, 5000)
            val difficultyIndex = (args?.getInt("difficulty") ?: AiDifficulty.MEDIUM.ordinal)
                .coerceIn(0, AiDifficulty.entries.lastIndex)
            val resume = args?.getBoolean("resume") ?: false
            val humansMask = args?.getInt("humans") ?: 1
            val humanSeats = Routes.humanSeatsFrom(humansMask).ifEmpty { setOf(Seat.SOUTH) }
            GharatTableScreen(
                rules = GharatRules(
                    playerCount = players,
                    teamMode = team,
                    targetScore = target
                ),
                difficulty = AiDifficulty.entries[difficultyIndex],
                resume = resume,
                humanSeats = humanSeats,
                onExit = ::goHome
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(onBack = { nav.popBackStack() }, onTab = ::homeTab)
        }
        composable(Routes.PROFILE) {
            ProfileScreen(
                onBack = { nav.popBackStack() },
                onTab = ::homeTab,
                onEdit = { open(Routes.SETTINGS) }
            )
        }
        composable(Routes.LEADERBOARD) {
            LeaderboardScreen(onBack = { nav.popBackStack() }, onTab = ::homeTab)
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { nav.popBackStack() },
                onLogout = {
                    nav.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.TUTORIAL) {
            TutorialScreen(onBack = { nav.popBackStack() })
        }
        composable(Routes.ONLINE) {
            OnlineSoonScreen(onBack = { nav.popBackStack() })
        }
    }
}