package com.cardbaz.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.cardbaz.app.navigation.CardBazApp
import com.cardbaz.core.designsystem.CardBazColors
import com.cardbaz.core.designsystem.CardBazTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val debugRoute = if (BuildConfig.DEBUG) {
            intent?.getStringExtra("cardbaz_route").orEmpty()
        } else {
            ""
        }
        setContent {
            CardBazTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = CardBazColors.Obsidian
                ) {
                    CardBazApp(startRoute = debugRoute)
                }
            }
        }
    }
}