package com.cardbaz.app.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cardbaz.app.components.fa
import com.cardbaz.app.data.SampleData
import com.cardbaz.core.designsystem.CardBazColors
import com.cardbaz.core.designsystem.CardBazLogo
import com.cardbaz.core.designsystem.CardBazPrimaryButton
import com.cardbaz.core.designsystem.CardBazSecondaryButton
import com.cardbaz.core.designsystem.CardFan
import com.cardbaz.core.designsystem.CardSuit
import com.cardbaz.core.designsystem.GlassPanel
import com.cardbaz.core.designsystem.GoldDivider
import com.cardbaz.core.designsystem.PlayingCard
import com.cardbaz.core.designsystem.StatusPill

@Composable
private fun FlowHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت", tint = CardBazColors.Gold300)
        }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun BiddingScreen(onBack: () -> Unit, onConfirm: () -> Unit, onPass: () -> Unit) {
    var bid by remember { mutableIntStateOf(90) }
    GameBackdrop(dimmed = true) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            FlowHeader("مزایده", onBack)
            Spacer(Modifier.weight(1f))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                color = CardBazColors.SurfaceGlass,
                border = BorderStroke(1.dp, CardBazColors.Gold700)
            ) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("پیشنهاد فعلی ${85.fa()}", color = CardBazColors.TextSecondary)
                        StatusPill("نوبت شما", color = CardBazColors.Gold300)
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BidButton("−") { if (bid > 50) bid -= 5 }
                        Text(
                            text = bid.fa(),
                            modifier = Modifier.width(120.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.displayMedium,
                            color = CardBazColors.Gold300
                        )
                        BidButton("+") { if (bid < 200) bid += 5 }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CardBazPrimaryButton("ثبت پیشنهاد", onConfirm, Modifier.weight(1f))
                        CardBazSecondaryButton("پاس", onPass, Modifier.weight(1f))
                    }
                    GoldDivider()
                    Text("گردش مزایده", style = MaterialTheme.typography.titleSmall, color = CardBazColors.Gold300)
                    BidHistory("حریف", "پاس")
                    BidHistory("هم‌تیمی", 70.fa())
                    BidHistory("حریف", 75.fa())
                }
            }
        }
    }
}

@Composable
private fun BidButton(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(58.dp),
        shape = RoundedCornerShape(18.dp),
        color = CardBazColors.Emerald800,
        border = BorderStroke(1.dp, CardBazColors.Gold700)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.headlineLarge, color = CardBazColors.Gold300)
        }
    }
}

@Composable
private fun BidHistory(player: String, bid: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(player, color = CardBazColors.TextSecondary)
        Text(bid, color = CardBazColors.TextPrimary)
    }
}

@Composable
fun TrumpScreen(onBack: () -> Unit, onConfirm: () -> Unit) {
    var selected by remember { mutableStateOf<CardSuit?>(null) }
    GameBackdrop(dimmed = true) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            FlowHeader("انتخاب خال حکم", onBack)
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text("خال حکم را انتخاب کنید", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "با توجه به کارت‌های دست خود انتخاب کنید",
                            color = CardBazColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 6.dp, bottom = 20.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SuitButton(CardSuit.HEARTS, 2, selected == CardSuit.HEARTS, Modifier.weight(1f)) { selected = CardSuit.HEARTS }
                            SuitButton(CardSuit.DIAMONDS, 3, selected == CardSuit.DIAMONDS, Modifier.weight(1f)) { selected = CardSuit.DIAMONDS }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SuitButton(CardSuit.CLUBS, 1, selected == CardSuit.CLUBS, Modifier.weight(1f)) { selected = CardSuit.CLUBS }
                            SuitButton(CardSuit.SPADES, 3, selected == CardSuit.SPADES, Modifier.weight(1f)) { selected = CardSuit.SPADES }
                        }
                        Spacer(Modifier.height(20.dp))
                        CardBazPrimaryButton("تأیید حکم", onConfirm, enabled = selected != null)
                    }
                }
            }
        }
    }
}

@Composable
private fun SuitButton(
    suit: CardSuit,
    count: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(112.dp),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) CardBazColors.Emerald700 else CardBazColors.SurfaceRaised,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) CardBazColors.Gold500 else CardBazColors.Gold900)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = suit.symbol,
                style = MaterialTheme.typography.displayLarge,
                color = if (suit.isRed) CardBazColors.Error else CardBazColors.TextPrimary
            )
            StatusPill(
                text = count.fa(),
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                color = CardBazColors.Gold300
            )
        }
    }
}

@Composable
fun KittyScreen(onBack: () -> Unit, onConfirm: () -> Unit) {
    var selected by remember { mutableStateOf(setOf<String>()) }
    GameBackdrop {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            FlowHeader("کیتی و تعویض کارت", onBack)
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("کارت‌های کیتی", style = MaterialTheme.typography.titleMedium, color = CardBazColors.Gold300)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SampleData.kitty.forEach { card ->
                        PlayingCard(card = card, width = 58.dp, height = 84.dp)
                    }
                }
                Text(
                    "چهار کارت برای کنار گذاشتن انتخاب کنید",
                    modifier = Modifier.padding(top = 18.dp),
                    style = MaterialTheme.typography.titleMedium
                )
                StatusPill("${selected.size.fa()} از ۴", modifier = Modifier.padding(top = 10.dp), color = CardBazColors.Gold300)
            }
            Spacer(Modifier.weight(1f))
            CardFan(
                cards = SampleData.hand,
                selectedIds = selected,
                onCardClick = { card ->
                    selected = when {
                        card.id in selected -> selected - card.id
                        selected.size < 4 -> selected + card.id
                        else -> selected
                    }
                }
            )
            CardBazPrimaryButton(
                text = "تأیید تعویض",
                onClick = onConfirm,
                enabled = selected.size == 4,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
fun ScoresScreen(onBack: () -> Unit, onContinue: () -> Unit) {
    GameBackdrop(dimmed = true) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            FlowHeader("امتیازات دور", onBack)
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                GlassPanel(modifier = Modifier.fillMaxWidth(), borderColor = CardBazColors.Gold500.copy(alpha = 0.6f)) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("امتیازات دور", style = MaterialTheme.typography.headlineSmall, color = CardBazColors.Gold300)
                        Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            ScoreTotal("ما", 120, CardBazColors.Emerald300)
                            ScoreTotal("آن‌ها", 80, CardBazColors.TextSecondary)
                        }
                        StatusPill("قرارداد ۸۵ — موفق")
                        Spacer(Modifier.height(16.dp))
                        ScoreRow("امتیاز کارت‌ها", 95)
                        ScoreRow("امتیاز کیتی", 15)
                        ScoreRow("نتیجهٔ قرارداد", 85)
                        GoldDivider(Modifier.padding(vertical = 10.dp))
                        ScoreRow("جمع این دور", 120, emphasized = true)
                        Spacer(Modifier.height(16.dp))
                        CardBazPrimaryButton("ادامه", onContinue)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreTotal(label: String, score: Int, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = CardBazColors.TextSecondary)
        Text(score.fa(), style = MaterialTheme.typography.displayMedium, color = color)
    }
}

@Composable
private fun ScoreRow(label: String, value: Int, emphasized: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = if (emphasized) CardBazColors.TextPrimary else CardBazColors.TextSecondary)
        Text(
            value.fa(),
            color = if (emphasized) CardBazColors.Gold300 else CardBazColors.TextPrimary,
            style = if (emphasized) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
fun ResultScreen(onHome: () -> Unit, onRematch: () -> Unit) {
    GameBackdrop {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CardBazLogo(size = 104.dp)
            Text(
                "پیروزی",
                style = MaterialTheme.typography.displayLarge,
                color = CardBazColors.Gold300,
                modifier = Modifier.padding(top = 8.dp)
            )
            GlassPanel(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ScoreTotal("ما", 210, CardBazColors.Gold300)
                    ScoreTotal("آن‌ها", 165, CardBazColors.TextSecondary)
                }
                GoldDivider(Modifier.padding(vertical = 16.dp))
                Text(
                    "تعداد دورها: ${12.fa()}",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = CardBazColors.TextSecondary
                )
            }
            CardBazPrimaryButton("بازی مجدد", onRematch)
            Spacer(Modifier.height(10.dp))
            CardBazSecondaryButton("بازگشت به خانه", onHome)
        }
    }
}