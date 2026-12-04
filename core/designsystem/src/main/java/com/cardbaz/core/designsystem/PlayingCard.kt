package com.cardbaz.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFFFFFFF), Color(0xFFF4F0E6), Color(0xFFE9E4D6)),
                    start = Offset(0f, 0f),
                    end = Offset(0f, 100f)
                ),
                RoundedCornerShape(10.dp)
            )
            .border(0.6.dp, Color(0x33000000), RoundedCornerShape(10.dp))
    ) {
        CornerIndex(card, color, Modifier.align(Alignment.TopStart).padding(5.dp, 4.dp))
        CornerIndex(
            card,
            color,
            Modifier.align(Alignment.BottomEnd).padding(5.dp, 4.dp).graphicsLayer { rotationZ = 180f }
        )
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 15.dp)) {
            when (card.rank) {
                CardRank.ACE -> SuitSymbol(
                    suit = card.suit,
                    color = color,
                    modifier = Modifier.align(Alignment.Center).fillMaxSize(0.52f)
                )
                CardRank.JACK, CardRank.QUEEN, CardRank.KING -> CourtPortrait(card)
                else -> PipField(card, color)
            }
        }
    }
}

@Composable
private fun PipField(card: CardUi, color: Color) {
    val layout = pipLayout(card.rank)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pipSize = maxWidth * 0.27f
        layout.forEach { pip ->
            val cx = 0.26f + pip.column * 0.24f
            val cy = 0.13f + pip.row * 0.185f
            SuitSymbol(
                suit = card.suit,
                color = color,
                modifier = Modifier
                    .size(pipSize)
                    .offset(
                        x = maxWidth * cx - pipSize / 2,
                        y = maxHeight * cy - pipSize / 2
                    )
                    .graphicsLayer { rotationZ = if (pip.flipped) 180f else 0f }
            )
        }
    }
}

private data class Pip(val column: Int, val row: Float, val flipped: Boolean = false)

private fun pipLayout(rank: CardRank): List<Pip> {
    val corners = listOf(Pip(0, 0f), Pip(2, 0f), Pip(0, 4f, true), Pip(2, 4f, true))
    val six = listOf(Pip(0, 0f), Pip(2, 0f), Pip(0, 2f), Pip(2, 2f), Pip(0, 4f, true), Pip(2, 4f, true))
    return when (rank) {
        CardRank.TWO -> listOf(Pip(1, 0f), Pip(1, 4f, true))
        CardRank.THREE -> listOf(Pip(1, 0f), Pip(1, 2f), Pip(1, 4f, true))
        CardRank.FOUR -> corners
        CardRank.FIVE -> corners + Pip(1, 2f)
        CardRank.SIX -> six
        CardRank.SEVEN -> six + Pip(1, 1f)
        CardRank.EIGHT -> six + Pip(1, 1f) + Pip(1, 3f, true)
        CardRank.NINE -> listOf(
            Pip(0, 0f), Pip(2, 0f), Pip(0, 1.35f), Pip(2, 1.35f), Pip(1, 2f),
            Pip(0, 2.65f, true), Pip(2, 2.65f, true), Pip(0, 4f, true), Pip(2, 4f, true)
        )
        CardRank.TEN -> listOf(
            Pip(0, 0f), Pip(2, 0f), Pip(0, 1.35f), Pip(2, 1.35f),
            Pip(1, 0.68f), Pip(1, 3.32f, true),
            Pip(0, 2.65f, true), Pip(2, 2.65f, true), Pip(0, 4f, true), Pip(2, 4f, true)
        )
        else -> emptyList()
    }
}

/** Smooth vector suit shapes; no text glyphs, no cartoon art. */
@Composable
fun SuitSymbol(suit: CardSuit, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val scale = size.minDimension / 100f
        fun px(x: Float) = x * scale + (size.width - 100f * scale) / 2f
        fun py(y: Float) = y * scale + (size.height - 100f * scale) / 2f
        fun pt(x: Float, y: Float) = Offset(px(x), py(y))
        when (suit) {
            CardSuit.HEARTS -> {
                val path = Path().apply {
                    moveTo(px(50f), py(30f))
                    cubicTo(px(50f), py(16f), px(38f), py(8f), px(27f), py(8f))
                    cubicTo(px(11f), py(8f), px(5f), py(21f), px(5f), py(32f))
                    cubicTo(px(5f), py(53f), px(30f), py(70f), px(50f), py(92f))
                    cubicTo(px(70f), py(70f), px(95f), py(53f), px(95f), py(32f))
                    cubicTo(px(95f), py(21f), px(89f), py(8f), px(73f), py(8f))
                    cubicTo(px(62f), py(8f), px(50f), py(16f), px(50f), py(30f))
                    close()
                }
                drawPath(path, color)
            }
            CardSuit.SPADES -> {
                val path = Path().apply {
                    moveTo(px(50f), py(8f))
                    cubicTo(px(30f), py(30f), px(6f), py(44f), px(6f), py(62f))
                    cubicTo(px(6f), py(75f), px(16f), py(83f), px(27f), py(83f))
                    cubicTo(px(36f), py(83f), px(44f), py(78f), px(47f), py(71f))
                    cubicTo(px(46f), py(80f), px(42f), py(87f), px(35f), py(92f))
                    lineTo(px(65f), py(92f))
                    cubicTo(px(58f), py(87f), px(54f), py(80f), px(53f), py(71f))
                    cubicTo(px(56f), py(78f), px(64f), py(83f), px(73f), py(83f))
                    cubicTo(px(84f), py(83f), px(94f), py(75f), px(94f), py(62f))
                    cubicTo(px(94f), py(44f), px(70f), py(30f), px(50f), py(8f))
                    close()
                }
                drawPath(path, color)
            }
            CardSuit.DIAMONDS -> {
                val path = Path().apply {
                    moveTo(px(50f), py(5f))
                    quadraticTo(px(60f), py(30f), px(89f), py(50f))
                    quadraticTo(px(60f), py(70f), px(50f), py(95f))
                    quadraticTo(px(40f), py(70f), px(11f), py(50f))
                    quadraticTo(px(40f), py(30f), px(50f), py(5f))
                    close()
                }
                drawPath(path, color)
            }
            CardSuit.CLUBS -> {
                drawCircle(color, radius = 21f * scale, center = pt(50f, 28f))
                drawCircle(color, radius = 21f * scale, center = pt(26f, 55f))
                drawCircle(color, radius = 21f * scale, center = pt(74f, 55f))
                val stem = Path().apply {
                    moveTo(px(50f), py(48f))
                    cubicTo(px(48f), py(68f), px(44f), py(80f), px(35f), py(92f))
                    lineTo(px(65f), py(92f))
                    cubicTo(px(56f), py(80f), px(52f), py(68f), px(50f), py(48f))
                    close()
                }
                drawPath(stem, color)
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
        SuitSymbol(
            suit = card.suit,
            color = color,
            modifier = Modifier.size(9.dp)
        )
    }
}

@Composable
private fun BoxScope.CourtPortrait(card: CardUi) {
    Image(
        painter = painterResource(id = courtArtRes(card.rank, card.suit)),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(9.dp))
    )
    IndexChip(card, Modifier.align(Alignment.TopStart).padding(2.5.dp))
    IndexChip(
        card,
        Modifier.align(Alignment.BottomEnd).padding(2.5.dp).graphicsLayer { rotationZ = 180f }
    )
}

/** Small white index tab so rank and suit stay readable at any card size. */
@Composable
private fun IndexChip(card: CardUi, modifier: Modifier = Modifier) {
    val color = if (card.suit.isRed) CardBazColors.CardRed else CardBazColors.CardBlack
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = Color.White.copy(alpha = 0.94f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = card.rank.label,
                color = color,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black
            )
            SuitSymbol(suit = card.suit, color = color, modifier = Modifier.size(8.dp))
        }
    }
}

/** Traditional engraved court portraits, one per rank and suit. */
private fun courtArtRes(rank: CardRank, suit: CardSuit): Int = when (rank) {
    CardRank.JACK -> when (suit) {
        CardSuit.SPADES -> R.drawable.court_j_spades
        CardSuit.HEARTS -> R.drawable.court_j_hearts
        CardSuit.DIAMONDS -> R.drawable.court_j_diamonds
        CardSuit.CLUBS -> R.drawable.court_j_clubs
    }
    CardRank.QUEEN -> when (suit) {
        CardSuit.SPADES -> R.drawable.court_q_spades
        CardSuit.HEARTS -> R.drawable.court_q_hearts
        CardSuit.DIAMONDS -> R.drawable.court_q_diamonds
        CardSuit.CLUBS -> R.drawable.court_q_clubs
    }
    CardRank.KING -> when (suit) {
        CardSuit.SPADES -> R.drawable.court_k_spades
        CardSuit.HEARTS -> R.drawable.court_k_hearts
        CardSuit.DIAMONDS -> R.drawable.court_k_diamonds
        CardSuit.CLUBS -> R.drawable.court_k_clubs
    }
    else -> R.drawable.court_j_spades
}
@Composable
private fun CardBackPattern() {
    Image(
        painter = painterResource(id = R.drawable.card_back_mandala),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = Modifier.fillMaxSize()
    )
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