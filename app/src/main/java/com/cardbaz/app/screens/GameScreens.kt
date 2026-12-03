package com.cardbaz.app.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cardbaz.app.components.fa
import com.cardbaz.app.data.SampleData
import com.cardbaz.core.designsystem.CardBazBackground
import com.cardbaz.core.designsystem.CardBazColors
import com.cardbaz.core.designsystem.CardBazPrimaryButton
import com.cardbaz.core.designsystem.CardBazSecondaryButton
import com.cardbaz.core.designsystem.CardFan
import com.cardbaz.core.designsystem.CardSuit
import com.cardbaz.core.designsystem.GlassPanel
import com.cardbaz.core.designsystem.PlayerAvatar
import com.cardbaz.core.designsystem.PlayingCard
import com.cardbaz.core.designsystem.StatusPill
import kotlinx.coroutines.delay

@Composable
fun GameBackdrop(
    dimmed: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    CardBazBackground {
        Box(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.92f)
                    .height(440.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(CardBazColors.Emerald700, CardBazColors.Emerald900, CardBazColors.Emerald950)
                        ),
                        RoundedCornerShape(46)
                    )
                    .border(2.dp, CardBazColors.Gold900.copy(alpha = 0.8f), RoundedCornerShape(46))
            )
            if (dimmed) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.58f)))
            }
            content()
        }
    }
}

@Composable
fun GameTopBar(
    onBack: () -> Unit,
    onReconnect: () -> Unit,
    onScores: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت", tint = CardBazColors.Gold300)
        }
        ScoreBadge("ما", 120, onScores)
        Spacer(Modifier.width(7.dp))
        ScoreBadge("آن‌ها", 80, onScores)
        Spacer(Modifier.weight(1f))
        StatusPill("حکم ♦", color = CardBazColors.Gold300)
        IconButton(onClick = onReconnect) {
            Icon(Icons.Default.WifiOff, "وضعیت اتصال", tint = CardBazColors.TextSecondary)
        }
    }
}

@Composable
private fun ScoreBadge(label: String, score: Int, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = CardBazColors.SurfaceGlass,
        border = BorderStroke(1.dp, CardBazColors.Gold900)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = CardBazColors.TextSecondary)
            Text(score.fa(), style = MaterialTheme.typography.titleMedium, color = CardBazColors.Gold300)
        }
    }
}

@Composable
fun TableSeat(
    name: String,
    symbol: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    subtitle: String? = null
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        PlayerAvatar(label = symbol, active = active, size = 52.dp)
        Text(name, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = CardBazColors.Gold300)
        }
    }
}

@Composable
fun TrickPile(modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(184.dp, 132.dp), contentAlignment = Alignment.Center) {
        SampleData.trick.forEachIndexed { index, card ->
            val offsets = listOf(
                Alignment.TopCenter,
                Alignment.CenterStart,
                Alignment.CenterEnd,
                Alignment.BottomCenter
            )
            PlayingCard(
                card = card,
                width = 48.dp,
                height = 70.dp,
                modifier = Modifier.align(offsets[index])
            )
        }
    }
}

@Composable
fun KittyPile(modifier: Modifier = Modifier, count: Int = 4) {
    Box(modifier = modifier.size(94.dp, 76.dp), contentAlignment = Alignment.Center) {
        repeat(count) {
            PlayingCard(
                card = SampleData.kitty[it],
                faceUp = false,
                width = 44.dp,
                height = 64.dp,
                modifier = Modifier.padding(start = (it * 5).dp, top = (it * 2).dp)
            )
        }
    }
}

@Composable
fun GameTableScreen(
    onBack: () -> Unit,
    onHand: () -> Unit,
    onReconnect: () -> Unit,
    onScores: () -> Unit
) {
    GameBackdrop {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            GameTopBar(onBack = onBack, onReconnect = onReconnect, onScores = onScores)
            Box(Modifier.fillMaxWidth().weight(1f)) {
                TableSeat("هم‌تیمی", "هـ", Modifier.align(Alignment.TopCenter).padding(top = 12.dp), subtitle = "۹ کارت")
                TableSeat("حریف", "چ", Modifier.align(Alignment.CenterStart).padding(start = 18.dp), active = true)
                TableSeat("حریف", "ر", Modifier.align(Alignment.CenterEnd).padding(end = 18.dp))
                Column(
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StatusPill("قرارداد ۸۵", color = CardBazColors.Gold300)
                    Spacer(Modifier.height(8.dp))
                    TrickPile()
                    KittyPile()
                }
            }
            Text(
                text = "برای دیدن دست و انتخاب کارت، روی کارت‌ها بزنید",
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                color = CardBazColors.TextSecondary
            )
            CardFan(cards = SampleData.hand, onCardClick = { onHand() })
        }
    }
}

@Composable
fun HandScreen(onBack: () -> Unit) {
    var selected by remember { mutableStateOf(setOf<String>()) }
    var sortBySuit by remember { mutableStateOf(true) }
    val cards = remember(sortBySuit) {
        if (sortBySuit) {
            SampleData.hand.sortedWith(compareBy({ it.suit.ordinal }, { it.rank.ordinal }))
        } else {
            SampleData.hand.sortedByDescending { it.rank.ordinal }
        }
    }
    val legal = SampleData.hand.filter { it.suit == CardSuit.HEARTS }.map { it.id }.toSet()
    GameBackdrop(dimmed = true) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت", tint = CardBazColors.Gold300)
                }
                Text("کارت خود را انتخاب کنید", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.weight(1f))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                color = CardBazColors.SurfaceGlass,
                border = BorderStroke(1.dp, CardBazColors.Gold900)
            ) {
                Column(Modifier.padding(top = 18.dp, bottom = 20.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("خال شروع: دل", color = CardBazColors.Error, style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CardBazSecondaryButton(
                                text = if (sortBySuit) "مرتب‌سازی: خال" else "مرتب‌سازی: رتبه",
                                onClick = { sortBySuit = !sortBySuit },
                                modifier = Modifier.width(178.dp)
                            )
                        }
                    }
                    CardFan(
                        cards = cards,
                        selectedIds = selected,
                        legalIds = legal,
                        onCardClick = { card ->
                            selected = if (card.id in selected) selected - card.id else setOf(card.id)
                        }
                    )
                    Text(
                        text = "کارت‌های روشن از نظر قوانین نمایشی مجاز هستند.",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = CardBazColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
fun ReconnectScreen(onBack: () -> Unit, onHome: () -> Unit) {
    var retrying by remember { mutableStateOf(false) }
    LaunchedEffect(retrying) {
        if (retrying) {
            delay(1400)
            onBack()
        }
    }
    GameBackdrop(dimmed = true) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
            GlassPanel(modifier = Modifier.fillMaxWidth(), borderColor = CardBazColors.Gold500.copy(alpha = 0.65f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.WifiOff, null, tint = CardBazColors.Gold300, modifier = Modifier.size(48.dp))
                    Text(
                        "اتصال قطع شد",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                    Text(
                        if (retrying) "در حال برقراری اتصال…" else "در حال تلاش برای اتصال مجدد…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CardBazColors.TextSecondary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    StatusPill("بازی شما محفوظ است", modifier = Modifier.padding(vertical = 20.dp))
                    CardBazPrimaryButton(
                        text = if (retrying) "در حال تلاش…" else "تلاش دوباره",
                        onClick = { retrying = true },
                        enabled = !retrying
                    )
                    Spacer(Modifier.height(10.dp))
                    CardBazSecondaryButton("بازگشت به داشبورد", onHome)
                }
            }
        }
    }
}