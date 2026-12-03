package com.cardbaz.app.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.cardbaz.core.designsystem.CardBazBackground
import com.cardbaz.core.designsystem.CardBazColors
import com.cardbaz.core.designsystem.CardBazLogo
import com.cardbaz.core.designsystem.CardBazPrimaryButton
import com.cardbaz.core.designsystem.CardBazSecondaryButton
import com.cardbaz.core.designsystem.CardRank
import com.cardbaz.core.designsystem.CardSuit
import com.cardbaz.core.designsystem.CardUi
import com.cardbaz.core.designsystem.PlayingCard
import com.cardbaz.core.designsystem.StatusPill

@Composable
fun LoginScreen(onEnter: () -> Unit) {
    CardBazBackground {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
            PlayingCard(
                card = CardUi(CardRank.ACE, CardSuit.SPADES, "decor-ace"),
                width = 76.dp,
                height = 110.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 34.dp)
                    .graphicsLayer { rotationZ = -18f; alpha = 0.28f }
            )
            PlayingCard(
                card = CardUi(CardRank.KING, CardSuit.HEARTS, "decor-king"),
                width = 76.dp,
                height = 110.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 78.dp)
                    .graphicsLayer { rotationZ = 17f; alpha = 0.22f }
            )
            Column(
                modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CardBazLogo(size = 142.dp)
                Text(
                    text = "CardBaz",
                    style = MaterialTheme.typography.displayMedium,
                    color = CardBazColors.Gold300
                )
                Text(
                    text = "بازی دویست ایرانی",
                    style = MaterialTheme.typography.titleMedium,
                    color = CardBazColors.TextSecondary
                )
                StatusPill(text = "امکان بازی آفلاین", color = CardBazColors.Emerald300)
            }
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                CardBazPrimaryButton(text = "ورود", onClick = onEnter)
                CardBazSecondaryButton(text = "ثبت‌نام", onClick = onEnter)
                TextButton(onClick = onEnter, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "ورود مهمان",
                        style = MaterialTheme.typography.labelLarge,
                        color = CardBazColors.Gold300
                    )
                }
            }
        }
    }
}