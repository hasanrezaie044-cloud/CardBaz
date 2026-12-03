package com.cardbaz.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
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

/** Card faces use standard international notation; the UI stays Persian. */
enum class CardRank(val label: String) {
    TWO("2"), THREE("3"), FOUR("4"), FIVE("5"), SIX("6"),
    SEVEN("7"), EIGHT("8"), NINE("9"), TEN("10"),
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
    Box(modifier = Modifier.fillMaxSize()) {
        CornerIndex(card, color, Modifier.align(Alignment.TopStart).padding(6.dp))
        CornerIndex(
            card,
            color,
            Modifier.align(Alignment.BottomEnd).padding(6.dp).graphicsLayer { rotationZ = 180f }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 13.dp, vertical = 21.dp)
        ) {
            when (card.rank) {
                CardRank.ACE -> Text(
                    text = card.suit.symbol,
                    modifier = Modifier.align(Alignment.Center),
                    color = color,
                    style = MaterialTheme.typography.displayMedium
                )
                CardRank.JACK, CardRank.QUEEN, CardRank.KING -> CourtMedallion(card)
                else -> PipField(card, color)
            }
        }
    }
}

@Composable
private fun CornerIndex(card: CardUi, color: Color, modifier: Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = card.rank.label,
            color = color,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = card.suit.symbol,
            color = color,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun BoxScope.CourtMedallion(card: CardUi) {
    val color = if (card.suit.isRed) CardBazColors.CardRed else CardBazColors.CardBlack
    Surface(
        modifier = Modifier.align(Alignment.Center).fillMaxSize(0.62f),
        shape = RoundedCornerShape(50),
        color = CardBazColors.Gold500.copy(alpha = 0.16f),
        border = BorderStroke(1.2.dp, CardBazColors.Gold500.copy(alpha = 0.8f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = card.rank.label,
                color = CardBazColors.Gold300,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black
            )
            Text(
                text = card.suit.symbol,
                color = color,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

/** Classic pip arrangements; bottom-half pips are rotated like real cards. */
private val pipLayouts: Map<CardRank, List<Pair<Float, Float>>> = mapOf(
    CardRank.TWO to listOf(0.5f to 0.14f, 0.5f to 0.86f),
    CardRank.THREE to listOf(0.5f to 0.14f, 0.5f to 0.5f, 0.5f to 0.86f),
    CardRank.FOUR to listOf(
        0.24f to 0.14f, 0.76f to 0.14f, 0.24f to 0.86f, 0.76f to 0.86f
    ),
    CardRank.FIVE to listOf(
        0.24f to 0.14f, 0.76f to 0.14f, 0.5f to 0.5f, 0.24f to 0.86f, 0.76f to 0.86f
    ),
    CardRank.SIX to listOf(
        0.24f to 0.14f, 0.76f to 0.14f, 0.24f to 0.5f, 0.76f to 0.5f,
        0.24f to 0.86f, 0.76f to 0.86f
    ),
    CardRank.SEVEN to listOf(
        0.24f to 0.14f, 0.76f to 0.14f, 0.5f to 0.32f, 0.24f to 0.5f, 0.76f to 0.5f,
        0.24f to 0.86f, 0.76f to 0.86f
    ),
    CardRank.EIGHT to listOf(
        0.24f to 0.14f, 0.76f to 0.14f, 0.5f to 0.32f, 0.24f to 0.5f, 0.76f to 0.5f,
        0.5f to 0.68f, 0.24f to 0.86f, 0.76f to 0.86f
    ),
    CardRank.NINE to listOf(
        0.24f to 0.12f, 0.76f to 0.12f, 0.24f to 0.37f, 0.76f to 0.37f, 0.5f to 0.5f,
        0.24f to 0.63f, 0.76f to 0.63f, 0.24f to 0.88f, 0.76f to 0.88f
    ),
    CardRank.TEN to listOf(
        0.24f to 0.12f, 0.76f to 0.12f, 0.5f to 0.245f, 0.24f to 0.37f, 0.76f to 0.37f,
        0.24f to 0.63f, 0.76f to 0.63f, 0.5f to 0.755f, 0.24f to 0.88f, 0.76f to 0.88f
    )
)

@Composable
private fun BoxScope.PipField(card: CardUi, color: Color) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val pip = minOf(maxWidth, maxHeight) * 0.24f
        pipLayouts.getValue(card.rank).forEach { (fx, fy) ->
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (maxWidth - pip) * fx, y = (maxHeight - pip) * fy)
                    .size(pip)
                    .graphicsLayer { if (fy > 0.5f) rotationZ = 180f },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = card.suit.symbol,
                    color = color,
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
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