package com.cardbaz.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.abs

enum class CardSuit(val symbol: String, val isRed: Boolean) {
    HEARTS("♥", true),
    DIAMONDS("♦", true),
    CLUBS("♣", false),
    SPADES("♠", false)
}

enum class CardRank(val label: String) {
    TWO("۲"), THREE("۳"), FOUR("۴"), FIVE("۵"), SIX("۶"),
    SEVEN("۷"), EIGHT("۸"), NINE("۹"), TEN("۱۰"),
    JACK("J"), QUEEN("Q"), KING("K"), ACE("A")
}

data class CardUi(
    val rank: CardRank,
    val suit: CardSuit,
    val id: String = "${rank.name}-${suit.name}"
)

@Composable
fun PlayingCard(
    card: CardUi,
    modifier: Modifier = Modifier,
    width: Dp = 72.dp,
    height: Dp = 104.dp,
    faceUp: Boolean = true,
    selected: Boolean = false,
    dimmed: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(width * 0.11f)
    Surface(
        modifier = modifier
            .size(width, height)
            .graphicsLayer {
                alpha = if (dimmed) 0.46f else 1f
                shadowElevation = if (selected) 22f else 10f
            }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = if (faceUp) CardBazColors.CardIvory else CardBazColors.Emerald800,
        border = BorderStroke(
            width = if (selected) 2.dp else 0.8.dp,
            color = if (selected) CardBazColors.Gold500 else CardBazColors.Gold900.copy(alpha = 0.7f)
        ),
        shadowElevation = if (selected) 14.dp else 5.dp
    ) {
        if (faceUp) {
            FaceUpCard(card)
        } else {
            CardBackPattern()
        }
    }
}

@Composable
private fun FaceUpCard(card: CardUi) {
    val color = if (card.suit.isRed) CardBazColors.CardRed else CardBazColors.CardBlack
    Box(modifier = Modifier.fillMaxSize().padding(7.dp)) {
        Text(
            text = card.rank.label,
            modifier = Modifier.align(Alignment.TopStart),
            color = color,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = card.suit.symbol,
            modifier = Modifier.align(Alignment.TopEnd),
            color = color,
            style = MaterialTheme.typography.labelLarge
        )
        Text(
            text = card.suit.symbol,
            modifier = Modifier.align(Alignment.Center),
            color = color,
            style = MaterialTheme.typography.displayMedium
        )
        Text(
            text = card.rank.label,
            modifier = Modifier.align(Alignment.BottomEnd).graphicsLayer { rotationZ = 180f },
            color = color,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CardBackPattern() {
    Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
        drawRoundRect(color = CardBazColors.Emerald950, cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f))
        val step = size.width / 6f
        var x = -size.height
        while (x < size.width + size.height) {
            drawLine(
                color = CardBazColors.Gold500.copy(alpha = 0.18f),
                start = Offset(x, 0f),
                end = Offset(x + size.height, size.height),
                strokeWidth = 2f
            )
            x += step
        }
        drawCircle(
            color = CardBazColors.Gold500.copy(alpha = 0.34f),
            radius = size.minDimension * 0.22f,
            center = center
        )
        drawCircle(
            color = CardBazColors.Emerald700,
            radius = size.minDimension * 0.15f,
            center = center
        )
    }
}

@Composable
fun CardFan(
    cards: List<CardUi>,
    modifier: Modifier = Modifier,
    selectedIds: Set<String> = emptySet(),
    legalIds: Set<String> = cards.map { it.id }.toSet(),
    onCardClick: ((CardUi) -> Unit)? = null
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().height(176.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        val spread = maxWidth * 0.76f
        cards.forEachIndexed { index, card ->
            val fraction = if (cards.size == 1) 0.5f else index / (cards.lastIndex.toFloat())
            val x = if (cards.size == 1) 0.dp else -spread / 2f + spread * fraction
            val arch = (abs(fraction - 0.5f) * 34f).dp
            val selected = card.id in selectedIds
            PlayingCard(
                card = card,
                width = 64.dp,
                height = 94.dp,
                selected = selected,
                dimmed = card.id !in legalIds,
                onClick = if (onCardClick != null && card.id in legalIds) {
                    { onCardClick(card) }
                } else null,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(index.toFloat())
                    .offset(x = x, y = arch - if (selected) 24.dp else 0.dp)
                    .graphicsLayer { rotationZ = -11f + 22f * fraction }
            )
        }
    }
}