package com.cardbaz.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cardbaz.app.components.HomeTab
import com.cardbaz.app.game.OfflineGameScreen
import com.cardbaz.app.screens.AiLevelScreen
import com.cardbaz.app.screens.BiddingScreen
import com.cardbaz.app.screens.CreateRoomScreen
import com.cardbaz.app.screens.DashboardScreen
import com.cardbaz.app.screens.GameTableScreen
import com.cardbaz.app.screens.HandScreen
import com.cardbaz.app.screens.HistoryScreen
import com.cardbaz.app.screens.InviteCodeScreen
import com.cardbaz.app.screens.KittyScreen
import com.cardbaz.app.screens.LeaderboardScreen
import com.cardbaz.app.screens.LoginScreen
import com.cardbaz.app.screens.MatchmakingScreen
import com.cardbaz.app.screens.ModeSelectScreen
import com.cardbaz.app.screens.ProfileScreen
import com.cardbaz.app.screens.ReconnectScreen
import com.cardbaz.app.screens.ResultScreen
import com.cardbaz.app.screens.ScoresScreen
import com.cardbaz.app.screens.SettingsScreen
import com.cardbaz.app.screens.TrumpScreen
import com.cardbaz.app.screens.TutorialScreen
import com.cardbaz.game.ai.AiDifficulty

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
                onStart = { open(Routes.MODE) },
                onOffline = { open(Routes.AI_LEVEL) },
                onOnline = { open(Routes.CREATE_ROOM) },
                onTab = ::homeTab,
                onSettings = { open(Routes.SETTINGS) },
                onTutorial = { open(Routes.TUTORIAL) }
            )
        }
        composable(Routes.MODE) {
            ModeSelectScreen(
                onBack = { nav.popBackStack() },
                onOffline = { open(Routes.AI_LEVEL) },
                onOnline = { open(Routes.CREATE_ROOM) }
            )
        }
        composable(Routes.AI_LEVEL) {
            AiLevelScreen(
                onBack = { nav.popBackStack() },
                onStart = { level -> open(Routes.offlineGame(level)) }
            )
        }
        composable(
            route = Routes.OFFLINE_GAME,
            arguments = listOf(navArgument("level") { type = NavType.IntType })
        ) { entry ->
            val level = (entry.arguments?.getInt("level") ?: 2).coerceIn(0, AiDifficulty.entries.lastIndex)
            OfflineGameScreen(
                difficulty = AiDifficulty.entries[level],
                onExit = { nav.popBackStack() }
            )
        }
        composable(Routes.CREATE_ROOM) {
            CreateRoomScreen(
                onBack = { nav.popBackStack() },
                onCreate = { open(Routes.GAME_TABLE) },
                onInvite = { open(Routes.INVITE_CODE) },
                onMatchmaking = { open(Routes.MATCHMAKING) }
            )
        }
        composable(Routes.INVITE_CODE) {
            InviteCodeScreen(onBack = { nav.popBackStack() }, onJoin = { open(Routes.GAME_TABLE) })
        }
        composable(Routes.MATCHMAKING) {
            MatchmakingScreen(onBack = { nav.popBackStack() }, onOpenTable = { open(Routes.GAME_TABLE) })
        }
        composable(Routes.GAME_TABLE) {
            GameTableScreen(
                onBack = { nav.popBackStack() },
                onHand = { open(Routes.HAND) },
                onReconnect = { open(Routes.RECONNECT) },
                onScores = { open(Routes.SCORES) }
            )
        }
        composable(Routes.HAND) {
            HandScreen(onBack = { nav.popBackStack() })
        }
        composable(Routes.BIDDING) {
            BiddingScreen(
                onBack = { nav.popBackStack() },
                onConfirm = { open(Routes.TRUMP) },
                onPass = { nav.popBackStack() }
            )
        }
        composable(Routes.TRUMP) {
            TrumpScreen(onBack = { nav.popBackStack() }, onConfirm = { open(Routes.KITTY) })
        }
        composable(Routes.KITTY) {
            KittyScreen(onBack = { nav.popBackStack() }, onConfirm = { open(Routes.SCORES) })
        }
        composable(Routes.SCORES) {
            ScoresScreen(onBack = { nav.popBackStack() }, onContinue = { open(Routes.RESULT) })
        }
        composable(Routes.RESULT) {
            ResultScreen(onHome = ::goHome, onRematch = { open(Routes.GAME_TABLE) })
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
        composable(Routes.RECONNECT) {
            ReconnectScreen(onBack = { nav.popBackStack() }, onHome = ::goHome)
        }
    }
}
