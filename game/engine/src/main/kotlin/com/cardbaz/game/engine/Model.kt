package com.cardbaz.game.engine

enum class Suit { CLUBS, DIAMONDS, HEARTS, SPADES }

enum class Rank(val points: Int, val order: Int) {
    TWO(5, 2),
    THREE(5, 3),
    FOUR(5, 4),
    FIVE(5, 5),
    SIX(5, 6),
    SEVEN(5, 7),
    EIGHT(5, 8),
    NINE(5, 9),
    TEN(5, 10),
    JACK(10, 11),
    QUEEN(10, 12),
    KING(10, 13),
    ACE(20, 14)
}

data class Card(val rank: Rank, val suit: Suit) {
    val id: String = "${rank.name}_${suit.name}"
}

/** Counter-clockwise seating order around the table. */
enum class Seat {
    SOUTH,
    EAST,
    NORTH,
    WEST;

    fun nextClockwise(): Seat = when (this) {
        SOUTH -> WEST
        WEST -> NORTH
        NORTH -> EAST
        EAST -> SOUTH
    }
}

enum class Team { A, B }

/**
 * Configurable local rules for Ghârat. Defaults are the approved baseline.
 */
data class GharatRules(
    val playerCount: Int = 4,
    val teamMode: Boolean = false,
    val targetScore: Int = 200,
    val handSize: Int = 4,
    val initialCenterCards: Int = 4,
    val playedCardOnTop: Boolean = true,
    val allowTeammateCapture: Boolean = false,
    val cardPoints: Map<Rank, Int> = Rank.entries.associateWith { it.points }
) {
    init {
        require(playerCount in 2..4) { "Ghârat supports two to four players." }
        require(!teamMode || playerCount == 4) { "Team mode requires four players." }
        require(targetScore > 0) { "Target score must be positive." }
        require(handSize > 0) { "Hand size must be positive." }
        require(initialCenterCards >= 0) { "Center cards cannot be negative." }
        val remaining = 52 - initialCenterCards
        require(remaining > 0 && remaining % (playerCount * handSize) == 0) {
            "The deck must divide into equal complete deals for all players."
        }
        require(Rank.entries.all { it in cardPoints }) { "Card-point table must cover every rank." }
    }

    val activeSeats: List<Seat> = when (playerCount) {
        2 -> listOf(Seat.SOUTH, Seat.NORTH)
        3 -> listOf(Seat.SOUTH, Seat.EAST, Seat.NORTH)
        else -> listOf(Seat.SOUTH, Seat.EAST, Seat.NORTH, Seat.WEST)
    }

    fun nextSeat(seat: Seat): Seat {
        val index = activeSeats.indexOf(seat)
        require(index >= 0) { "$seat is not active in this game." }
        return activeSeats[(index + 1) % activeSeats.size]
    }

    fun teamOf(seat: Seat): Team {
        val index = activeSeats.indexOf(seat)
        require(index >= 0) { "$seat is not active in this game." }
        return if (index % 2 == 0) Team.A else Team.B
    }

    fun areTeammates(first: Seat, second: Seat): Boolean =
        teamMode && first != second && teamOf(first) == teamOf(second)

    fun canCaptureCollection(capturer: Seat, owner: Seat): Boolean {
        if (capturer == owner) return false
        return allowTeammateCapture || !areTeammates(capturer, owner)
    }
}

/** Immutable pile; the last card is the visible top card. */
data class Pile(val cards: List<Card> = emptyList()) {
    val size: Int get() = cards.size
    val top: Card? get() = cards.lastOrNull()
    val isEmpty: Boolean get() = cards.isEmpty()

    fun topConsecutiveMatching(): List<Card> {
        val topRank = top?.rank ?: return emptyList()
        return cards.takeLastWhile { it.rank == topRank }
    }

    fun removeTopConsecutiveMatching(): Pile {
        val count = topConsecutiveMatching().size
        return Pile(cards.dropLast(count))
    }

    /**
     * A top group of four consecutive equal ranks is locked: it holds every
     * copy of that rank and can never be stolen or moved again.
     */
    val isTopGroupProtected: Boolean get() = topConsecutiveMatching().size >= 4
}

enum class Phase { PLAYER_TURN, ROUND_OVER, MATCH_OVER }

sealed interface CaptureSource {
    data object Center : CaptureSource
    data class Collection(val owner: Seat) : CaptureSource
}

data class CapturedCards(
    val source: CaptureSource,
    val cards: List<Card>
)

/** Ordered public log of everything that ever changed a collection pile. */
sealed interface PublicRecord

/** Public record of a capture; contains only cards that were face-up. */
data class CaptureRecord(val capture: PublicCapture) : PublicRecord

/** Public record of a pair placed into the player's own collection. */
data class PairRecord(val seat: Seat, val cards: List<Card>) : PublicRecord

data class PublicCapture(
    val capturer: Seat,
    val playedCard: Card,
    val captures: List<CapturedCards>,
    val collectedCards: List<Card>,
    /** True only when the first-hand Jack rule swept the complete center pile. */
    val jackSweep: Boolean = false
)

data class GharatState(
    val rules: GharatRules = GharatRules(),
    val phase: Phase = Phase.PLAYER_TURN,
    val round: Int = 1,
    val dealer: Seat = Seat.SOUTH,
    val firstPlayer: Seat = Seat.EAST,
    val turn: Seat = Seat.EAST,
    val stock: List<Card> = emptyList(),
    val center: Pile = Pile(),
    val hands: Map<Seat, List<Card>> = emptyMap(),
    val collections: Map<Seat, Pile> = emptyMap(),
    val roundPoints: Map<Seat, Int> = emptyMap(),
    val matchPoints: Map<Seat, Int> = emptyMap(),
    val winner: Set<Seat>? = null,
    val captureHistory: List<PublicRecord> = emptyList(),
    /** True only during the initial dealt hand of a match; expires at its redeal. */
    val firstHandJackAvailable: Boolean = true,
    /** True while the turn holder earned a continuation and may pass instead. */
    val extraTurn: Boolean = false
) {
    val activeSeats: List<Seat> get() = rules.activeSeats
    val stockCount: Int get() = stock.size
}

sealed interface GharatCommand {
    data class PlayCard(val seat: Seat, val card: Card) : GharatCommand

    /**
     * Places one to four equal-rank hand cards onto the player's own
     * collection. A single card may only extend a matching own top card.
     */
    data class PlaceGroup(val seat: Seat, val cards: List<Card>) : GharatCommand

    /** Gives up a continuation turn earned by scoring, handing play on. */
    data class EndTurn(val seat: Seat) : GharatCommand

    data class StartNextRound(val seed: Long) : GharatCommand
}

sealed interface GharatEvent {
    data class RoundStarted(
        val round: Int,
        val dealer: Seat,
        val firstPlayer: Seat,
        val centerTop: Card?
    ) : GharatEvent

    data class CardsDealt(val counts: Map<Seat, Int>) : GharatEvent
    data class CardPlayed(val seat: Seat, val card: Card) : GharatEvent
    data class CardsCaptured(val capture: PublicCapture) : GharatEvent
    data class CardPlacedOnTable(val seat: Seat, val card: Card) : GharatEvent
    data class PairPlaced(val seat: Seat, val cards: List<Card>) : GharatEvent
    data class TurnPassed(val seat: Seat) : GharatEvent
    data class GroupProtected(val seat: Seat, val rank: Rank) : GharatEvent
    data class RoundScored(
        val roundPoints: Map<Seat, Int>,
        val matchPoints: Map<Seat, Int>
    ) : GharatEvent

    data class MatchFinished(val winners: Set<Seat>) : GharatEvent
}

data class Transition(
    val state: GharatState,
    val events: List<GharatEvent>
)

/**
 * Sanitized information available to one player or AI.
 * Stock order and all face-down pile cards are deliberately absent.
 */
data class GharatObservation(
    val seat: Seat,
    val rules: GharatRules,
    val phase: Phase,
    val round: Int,
    val dealer: Seat,
    val firstPlayer: Seat,
    val turn: Seat,
    val hand: List<Card>,
    val handCounts: Map<Seat, Int>,
    val stockCount: Int,
    val centerTop: Card?,
    val centerCount: Int,
    val collectionTops: Map<Seat, Card?>,
    val collectionCounts: Map<Seat, Int>,
    val roundPoints: Map<Seat, Int>,
    val matchPoints: Map<Seat, Int>,
    val captureHistory: List<PublicRecord>,
    val collectionTopRuns: Map<Seat, Int>,
    val firstHandJackAvailable: Boolean = false
) {
    val isMyTurn: Boolean get() = phase == Phase.PLAYER_TURN && turn == seat
    val legalCards: List<Card> get() = if (isMyTurn) hand else emptyList()
}

fun standardDeck(): List<Card> = Suit.entries.flatMap { suit ->
    Rank.entries.map { rank -> Card(rank, suit) }
}