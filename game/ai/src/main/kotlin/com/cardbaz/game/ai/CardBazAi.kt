package com.cardbaz.game.ai

import com.cardbaz.game.engine.Bid
import com.cardbaz.game.engine.Card
import com.cardbaz.game.engine.GameEngine
import com.cardbaz.game.engine.Phase
import com.cardbaz.game.engine.PlayerObservation
import com.cardbaz.game.engine.Rank
import com.cardbaz.game.engine.Seat
import com.cardbaz.game.engine.Suit
import com.cardbaz.game.engine.TrickPlay
import kotlin.math.max
import kotlin.random.Random

enum class AiDifficulty {
    BEGINNER,
    MEDIUM,
    PROFESSIONAL,
    MASTER
}

/**
 * Information-set AI: every public decision is derived from [PlayerObservation].
 * It never receives GameState, other hands, the deck, or buried cards.
 */
class CardBazAi(
    private val difficulty: AiDifficulty,
    private val seed: Long = 0L
) {
    private val random = Random(seed)

    fun chooseBid(observation: PlayerObservation): Int? {
        require(observation.phase == Phase.BIDDING)
        val profile = observation.profile
        val minimum = observation.currentBid?.let { it.amount + profile.bidStep } ?: profile.minimumBid
        if (minimum > profile.maximumBid) return null

        val partner = partnerOf(observation.seat)
        if (observation.currentBid?.seat == partner && difficulty != AiDifficulty.MASTER) return null

        val strength = handStrength(observation.hand)
        val noise = when (difficulty) {
            AiDifficulty.BEGINNER -> random.nextInt(-18, 19)
            AiDifficulty.MEDIUM -> random.nextInt(-9, 10)
            AiDifficulty.PROFESSIONAL -> random.nextInt(-4, 5)
            AiDifficulty.MASTER -> random.nextInt(-2, 3)
        }
        val partnerBonus = if (observation.currentBid?.seat == partner) 8 else 0
        val ceiling = (strength + noise + partnerBonus).coerceIn(profile.minimumBid, profile.maximumBid)
        if (ceiling < minimum) return null

        val openingThreshold = when (difficulty) {
            AiDifficulty.BEGINNER -> 46
            AiDifficulty.MEDIUM -> 52
            AiDifficulty.PROFESSIONAL -> 56
            AiDifficulty.MASTER -> 58
        }
        if (observation.currentBid == null && strength + noise < openingThreshold) return null
        return minimum
    }

    fun chooseTrump(observation: PlayerObservation): Suit {
        require(observation.phase == Phase.TRUMP_SELECTION)
        return Suit.entries.maxBy { trumpSuitScore(observation.hand, it) }
    }

    fun chooseDiscards(observation: PlayerObservation): Set<Card> {
        require(observation.phase == Phase.KITTY_EXCHANGE)
        val trump = observation.trump
        val counts = observation.hand.groupingBy { it.suit }.eachCount()
        val ranked = observation.hand.sortedBy { card ->
            discardValue(card, trump, counts[card.suit] ?: 0)
        }
        val noise = when (difficulty) {
            AiDifficulty.BEGINNER -> 2
            AiDifficulty.MEDIUM -> 1
            else -> 0
        }
        val selected = ranked.take(observation.profile.kittySize).toMutableSet()
        if (noise > 0 && selected.size == observation.profile.kittySize) {
            val alternatives = ranked.drop(observation.profile.kittySize).take(noise)
            alternatives.forEachIndexed { index, card ->
                if (random.nextBoolean()) {
                    selected.remove(selected.elementAt(index))
                    selected.add(card)
                }
            }
        }
        return selected
    }

    fun chooseCard(observation: PlayerObservation): Card {
        require(observation.phase == Phase.TRICK_PLAY)
        val legal = observation.legalCards
        require(legal.isNotEmpty()) { "The AI has no legal card." }
        if (legal.size == 1) return legal.first()
        if (difficulty == AiDifficulty.BEGINNER) return legal.elementAt(random.nextInt(legal.size))

        val plays = observation.currentPlays
        val partner = partnerOf(observation.seat)
        val currentWinner = if (plays.isEmpty()) null else GameEngine.trickWinner(plays, observation.trump)
        val partnerWinning = currentWinner == partner
        val pointsInTrick = plays.sumOf { observation.profile.cardPoints[it.card.rank] ?: 0 }
        val winning = legal.filter { wouldWin(observation, it) }

        if (plays.isNotEmpty() && partnerWinning) {
            return lowestCard(legal, observation)
        }
        if (plays.isNotEmpty() && winning.isNotEmpty()) {
            val shouldWin = pointsInTrick > 0 || difficulty != AiDifficulty.MEDIUM || random.nextFloat() < 0.65f
            if (shouldWin) {
                return if (difficulty == AiDifficulty.MASTER) {
                    winning.minBy { masterWinCost(observation, it) }
                } else {
                    winning.minBy { winCost(observation, it) }
                }
            }
        }
        if (plays.isEmpty()) {
            return chooseLead(observation, legal)
        }
        return lowestCard(legal, observation)
    }

    private fun chooseLead(observation: PlayerObservation, legal: Set<Card>): Card {
        val trump = observation.trump
        val trumpCards = legal.filter { it.suit == trump }
        val nonTrump = legal.filter { it.suit != trump }
        val bySuit = nonTrump.groupBy { it.suit }
        val longestSuit = bySuit.maxByOrNull { it.value.size }?.value.orEmpty()

        if (difficulty == AiDifficulty.PROFESSIONAL || difficulty == AiDifficulty.MASTER) {
            val strongTrump = trumpCards.count { it.rank.power >= Rank.QUEEN.power } >= 2
            if (strongTrump && trumpCards.size >= 4 && random.nextFloat() < 0.6f) {
                return trumpCards.maxBy { it.rank.power }
            }
            val masterLead = longestSuit.filter { card ->
                val played = playedCards(observation)
                Rank.entries.none { rank ->
                    rank.power > card.rank.power &&
                        Card(rank, card.suit) !in played &&
                        Card(rank, card.suit) !in observation.hand
                }
            }
            if (masterLead.isNotEmpty()) return masterLead.maxBy { it.rank.power }
        }
        if (longestSuit.isNotEmpty()) {
            return longestSuit.maxBy { it.rank.power + (observation.profile.cardPoints[it.rank] ?: 0) }
        }
        return lowestCard(legal, observation)
    }

    private fun wouldWin(observation: PlayerObservation, card: Card): Boolean {
        val candidate = observation.currentPlays + TrickPlay(observation.seat, card)
        return GameEngine.trickWinner(candidate, observation.trump) == observation.seat
    }

    private fun handStrength(hand: Set<Card>): Int {
        val highCardValue = hand.fold(0) { total, card ->
            total + when (card.rank) {
                Rank.ACE -> 9
                Rank.KING -> 7
                Rank.QUEEN -> 5
                Rank.JACK -> 4
                Rank.TEN -> 6
                Rank.NINE -> 2
                Rank.EIGHT -> 1
                else -> 0
            }
        }
        val longest = hand.groupingBy { it.suit }.eachCount().values.maxOrNull() ?: 0
        val aces = hand.count { it.rank == Rank.ACE }
        return highCardValue + max(0, longest - 2) * 3 + aces * 2
    }

    private fun trumpSuitScore(hand: Set<Card>, suit: Suit): Int {
        val cards = hand.filter { it.suit == suit }
        val high = cards.sumOf { it.rank.power * 2 + (if (it.rank == Rank.ACE) 8 else 0) }
        val length = cards.size * cards.size * 2
        val voids = Suit.entries.count { other -> other != suit && hand.none { it.suit == other } } * 4
        return high + length + voids
    }

    private fun discardValue(card: Card, trump: Suit?, suitCount: Int): Int {
        val points = when (card.rank) {
            Rank.ACE -> 12
            Rank.TEN -> 9
            Rank.FIVE -> 5
            else -> 0
        }
        return card.rank.power * 3 +
            (if (card.suit == trump) 30 else 0) +
            points +
            suitCount * 2 +
            if (difficulty == AiDifficulty.BEGINNER) random.nextInt(0, 8) else 0
    }

    private fun winCost(observation: PlayerObservation, card: Card): Int {
        val points = observation.profile.cardPoints[card.rank] ?: 0
        return card.rank.power * 3 + points + if (card.suit == observation.trump) 2 else 0
    }

    private fun masterWinCost(observation: PlayerObservation, card: Card): Int {
        val played = playedCards(observation)
        val higherRemaining = Rank.entries.count { rank ->
            rank.power > card.rank.power &&
                Card(rank, card.suit) !in played &&
                Card(rank, card.suit) !in observation.hand
        }
        return winCost(observation, card) - higherRemaining * 4
    }

    private fun lowestCard(cards: Set<Card>, observation: PlayerObservation): Card =
        cards.minBy {
            val points = observation.profile.cardPoints[it.rank] ?: 0
            points * 8 + it.rank.power * 2 + if (it.suit == observation.trump) 5 else 0
        }

    private fun playedCards(observation: PlayerObservation): Set<Card> =
        observation.completedTricks.flatMap { trick -> trick.plays.map { it.card } }.toSet() +
            observation.currentPlays.map { it.card }.toSet()

    private fun partnerOf(seat: Seat): Seat = seat.next().next()
}