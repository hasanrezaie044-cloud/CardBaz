package com.cardbaz.app.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import com.cardbaz.core.designsystem.CardBazBackground
import com.cardbaz.core.designsystem.CardBazColors
import com.cardbaz.core.designsystem.CardBazTopBar

@Composable
fun CardBazScreen(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    CardBazBackground {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                CardBazTopBar(
                    title = title,
                    subtitle = subtitle,
                    onBack = onBack,
                    actions = actions
                )
            },
            bottomBar = bottomBar
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                content()
            }
        }
    }
}

enum class HomeTab(val label: String, val icon: ImageVector) {
    HOME("خانه", Icons.Default.Home),
    HISTORY("تاریخچه", Icons.Default.History),
    LEADERBOARD("رتبه‌بندی", Icons.Default.Leaderboard),
    PROFILE("پروفایل", Icons.Default.Person)
}

@Composable
fun CardBazBottomBar(
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit
) {
    NavigationBar(containerColor = CardBazColors.Surface.copy(alpha = 0.97f)) {
        HomeTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = CardBazColors.Gold300,
                    selectedTextColor = CardBazColors.Gold300,
                    indicatorColor = CardBazColors.Emerald800,
                    unselectedIconColor = CardBazColors.TextMuted,
                    unselectedTextColor = CardBazColors.TextMuted
                )
            )
        }
    }
}