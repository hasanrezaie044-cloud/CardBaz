package com.cardbaz.game.engine

enum class Suit { CLUBS, DIAMONDS, HEARTS, SPADES }

enum class Rank(val power: Int, val defaultPoints: Int) {
    FIVE(0, 5),
    SIX(1, 0),
    SEVEN(2, 0),
    EIGHT(3, 0),
    NINE(4, 0),
    TEN(5, 10),
    JACK(6, 0),
    QUEEN(7, 0),
    KING(8, 0),
    ACE(9, 10)
}

data class Card(val rank: Rank, val suit: Suit) {
    val id: String = "${rank.name}_${suit.name}"
}

enum class Seat {
    SOUTH, WEST, NORTH, EAST;

    fun next(): Seat = when (this) {
        SOUTH -> WEST
        WEST -> NORTH
        NORTH -> EAST
        EAST -> SOUTH
    }

    fun team(): Team = when (this) {
        SOUTH, NORTH -> Team.NORTH_SOUTH
        WEST, EAST -> Team.EAST_WEST
    }
}

enum class Team {
    NORTH_SOUTH,
    EAST_WEST;

    fun other(): Team = if (this == NORTH_SOUTH) EAST_WEST else NORTH_SOUTH

    fun seats(): List<Seat> = when (this) {
        NORTH_SOUTH -> listOf(Seat.SOUTH, Seat.NORTH)
        EAST_WEST -> listOf(Seat.WEST, Seat.EAST)
    }
}

enum class OpeningLead { BIDDER, DEALER_LEFT }

enum class ContractScoring { CARD_POINTS_OR_NEGATIVE_BID, BID_OR_NEGATIVE_BID }

enum class ContractSuccess { AT_LEAST_BID, MORE_THAN_BID }

/**
 * Versionable local-rule profile. The defaults are the proposed base profile,
 * not a claim that every regional Iranian variant uses identical rules.
 */
data class RulesProfile(
    val name: String = "200-base-kitty-4",
    val ranks: List<Rank> = Rank.entries,
    val kittySize: Int = 4,
    val minimumBid: Int = 50,
    val bidStep: Int = 5,
    val maximumBid: Int = 200,
    val targetScore: Int = 200,
    val eliminationScore: Int = -200,
    val cardPoints: Map<Rank, Int> = Rank.entries.associateWith { it.defaultPoints },
    /** Points in the final four-card kitty (the bidder's discards). */
    val finalKittyPointsToDefenders: Boolean = true,
    val openingBidderOffset: Int = 1,
    val openingLead: OpeningLead = OpeningLead.BIDDER,
    val allPassRedeal: Boolean = true,
    val contractScoring: ContractScoring = ContractScoring.CARD_POINTS_OR_NEGATIVE_BID,
    val contractSuccess: ContractSuccess = ContractSuccess.AT_LEAST_BID,
    val passesToEndBidding: Int = 3
) {
    val deckSize: Int = ranks.size * Suit.entries.size
    val handSize: Int = (deckSize - kittySize) / Seat.entries.size

    init {
        require(ranks.isNotEmpty() && ranks.distinct().size == ranks.size) { "Ranks must be unique." }
        require(kittySize >= 0) { "Kitty size cannot be negative." }
        require(deckSize > kittySize) { "Deck must be larger than kitty." }
        require((deckSize - kittySize) % Seat.entries.size == 0) {
            "Cards remaining after kitty must divide equally between four players."
        }
        require(minimumBid > 0 && bidStep > 0 && maximumBid >= minimumBid) { "Invalid bidding limits." }
        require(targetScore > 0 && eliminationScore < 0) { "Invalid match limits." }
        require(passesToEndBidding in 1..Seat.entries.size) { "Invalid pass limit." }
        require(ranks.all { it in cardPoints }) { "Card-point table must cover every rank in the deck." }
    }

    companion object {
        fun thirtySixCards(): RulesProfile = RulesProfile(
            name = "200-36-card",
            ranks = Rank.entries.filter { it.power >= Rank.SIX.power }
        )
    }
}

enum class Phase {
    BIDDING,
    TRUMP_SELECTION,
    KITTY_EXCHANGE,
    TRICK_PLAY,
    ROUND_SCORING,
    MATCH_FINISHED
}

data class Bid(val seat: Seat, val amount: Int)

data class TrickPlay(val seat: Seat, val card: Card)

data class CompletedTrick(
    val plays: List<TrickPlay>,
    val winner: Seat,
    val points: Int
) {
    val leadSuit: Suit = plays.first().card.suit
}

data class GameState(
    val profile: RulesProfile = RulesProfile(),
    val matchScore: Map<Team, Int> = Team.entries.associateWith { 0 },
    val dealer: Seat = Seat.SOUTH,
    val phase: Phase = Phase.ROUND_SCORING,
    val hands: Map<Seat, Set<Card>> = emptyMap(),
    val kitty: Set<Card> = emptySet(),
    val buried: Set<Card> = emptySet(),
    val roundSeed: Long = 0,
    val turn: Seat = Seat.SOUTH,
    val bids: List<Bid> = emptyList(),
    val passedSeats: Set<Seat> = emptySet(),
    val consecutivePasses: Int = 0,
    val currentBid: Bid? = null,
    val trump: Suit? = null,
    val trickLeader: Seat = Seat.SOUTH,
    val currentPlays: List<TrickPlay> = emptyList(),
    val completedTricks: List<CompletedTrick> = emptyList(),
    val roundCardPoints: Map<Team, Int> = emptyMap(),
    val roundScoreDelta: Map<Team, Int> = emptyMap(),
    val winner: Team? = null,
    val eventLog: List<GameEvent> = emptyList()
)

sealed interface GameCommand {
    data class StartRound(val seed: Long, val dealer: Seat? = null) : GameCommand
    data class PlaceBid(val seat: Seat, val amount: Int) : GameCommand
    data class Pass(val seat: Seat) : GameCommand
    data class SelectTrump(val seat: Seat, val suit: Suit) : GameCommand
    data class DiscardKitty(val seat: Seat, val cards: Set<Card>) : GameCommand
    data class PlayCard(val seat: Seat, val card: Card) : GameCommand
}

sealed interface GameEvent {
    data class RoundStarted(val dealer: Seat, val seed: Long) : GameEvent
    data class BidPlaced(val seat: Seat, val amount: Int) : GameEvent
    data class PlayerPassed(val seat: Seat) : GameEvent
    data class BiddingFinished(val seat: Seat, val amount: Int) : GameEvent
    data class AllPlayersPassed(val dealer: Seat) : GameEvent
    data class TrumpSelected(val seat: Seat, val suit: Suit) : GameEvent
    data class KittyExchanged(val seat: Seat, val count: Int) : GameEvent
    data class CardPlayed(val seat: Seat, val card: Card) : GameEvent
    data class TrickCompleted(val winner: Seat, val points: Int) : GameEvent
    data class RoundCompleted(
        val cardPoints: Map<Team, Int>,
        val scoreDelta: Map<Team, Int>,
        val matchScore: Map<Team, Int>
    ) : GameEvent
    data class MatchFinished(val winner: Team) : GameEvent
}

data class Transition(
    val state: GameState,
    val events: List<GameEvent>
)

/** Sanitized information available to one player or AI. */
data class PlayerObservation(
    val seat: Seat,
    val profile: RulesProfile,
    val hand: Set<Card>,
    val phase: Phase,
    val dealer: Seat,
    val turn: Seat,
    val matchScore: Map<Team, Int>,
    val bids: List<Bid>,
    val currentBid: Bid?,
    val trump: Suit?,
    val currentPlays: List<TrickPlay>,
    val completedTricks: List<CompletedTrick>,
    val legalCards: Set<Card>,
    val playerCardCounts: Map<Seat, Int>,
    val kittyCardsVisibleToPlayer: Set<Card>
)