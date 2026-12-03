package com.cardbaz.game.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameEngineTest {

    private fun bidToKitty(seed: Long = 42L): GameState {
        var state = GameEngine.newMatch(seed = seed).state
        state = GameEngine.reduce(state, GameCommand.PlaceBid(Seat.WEST, 50)).state
        state = GameEngine.reduce(state, GameCommand.Pass(Seat.NORTH)).state
        state = GameEngine.reduce(state, GameCommand.Pass(Seat.EAST)).state
        state = GameEngine.reduce(state, GameCommand.Pass(Seat.SOUTH)).state
        return state
    }

    private fun stateAtTrickPlay(seed: Long = 42L): GameState {
        var state = bidToKitty(seed)
        val bidder = requireNotNull(state.currentBid).seat
        val trump = state.hands.getValue(bidder)
            .groupingBy { it.suit }
            .eachCount()
            .maxBy { it.value }
            .key
        state = GameEngine.reduce(state, GameCommand.SelectTrump(bidder, trump)).state
        val discards = state.hands.getValue(bidder).take(4).toSet()
        return GameEngine.reduce(state, GameCommand.DiscardKitty(bidder, discards)).state
    }

    private fun playRound(state: GameState): GameState {
        var current = state
        while (current.phase == Phase.TRICK_PLAY) {
            val seat = current.turn
            val legal = GameEngine.legalCards(current, seat)
            val card = legal.maxWith(compareBy({ it.rank.power }, { it.suit.ordinal }))
            current = GameEngine.reduce(current, GameCommand.PlayCard(seat, card)).state
        }
        return current
    }

    @Test
    fun `new match deals forty unique cards and four card kitty`() {
        val state = GameEngine.newMatch(seed = 1234).state
        assertEquals(40, state.profile.deckSize)
        assertEquals(9, state.profile.handSize)
        assertEquals(4, state.kitty.size)
        assertTrue(state.hands.values.all { it.size == 9 })
        val allCards = state.hands.values.flatten() + state.kitty
        assertEquals(40, allCards.toSet().size)
        assertEquals(Seat.WEST, state.turn)
        assertEquals(Phase.BIDDING, state.phase)
    }

    @Test
    fun `thirty six card profile removes fives and adjusts hand size`() {
        val profile = RulesProfile.thirtySixCards()
        val state = GameEngine.newMatch(profile = profile, seed = 9).state
        assertEquals(36, state.profile.deckSize)
        assertEquals(8, state.profile.handSize)
        assertEquals(4, state.kitty.size)
        assertTrue(state.hands.values.flatten().none { it.rank == Rank.FIVE })
        assertEquals(36, (state.hands.values.flatten() + state.kitty).toSet().size)
    }

    @Test
    fun `bidding enforces turn minimum and five point steps`() {
        var state = GameEngine.newMatch(seed = 7).state
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GameCommand.PlaceBid(Seat.SOUTH, 50))
        }
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GameCommand.PlaceBid(Seat.WEST, 45))
        }
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GameCommand.PlaceBid(Seat.WEST, 52))
        }
        state = GameEngine.reduce(state, GameCommand.PlaceBid(Seat.WEST, 50)).state
        state = GameEngine.reduce(state, GameCommand.PlaceBid(Seat.NORTH, 55)).state
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GameCommand.PlaceBid(Seat.EAST, 55))
        }
        assertEquals(Bid(Seat.NORTH, 55), state.currentBid)
    }

    @Test
    fun `configurable pass limit ends bidding`() {
        val profile = RulesProfile(passesToEndBidding = 2)
        var state = GameEngine.newMatch(profile = profile, seed = 11).state
        state = GameEngine.reduce(state, GameCommand.PlaceBid(state.turn, 50)).state
        state = GameEngine.reduce(state, GameCommand.Pass(state.turn)).state
        state = GameEngine.reduce(state, GameCommand.Pass(state.turn)).state
        assertEquals(Phase.TRUMP_SELECTION, state.phase)
    }

    @Test
    fun `three passes after a bid finish bidding`() {
        val state = bidToKitty()
        assertEquals(Phase.TRUMP_SELECTION, state.phase)
        assertEquals(Bid(Seat.WEST, 50), state.currentBid)
        assertEquals(Seat.WEST, state.turn)
    }

    @Test
    fun `four opening passes redeal with next dealer`() {
        var state = GameEngine.newMatch(seed = 99).state
        val firstSeed = state.roundSeed
        state = GameEngine.reduce(state, GameCommand.Pass(Seat.WEST)).state
        state = GameEngine.reduce(state, GameCommand.Pass(Seat.NORTH)).state
        state = GameEngine.reduce(state, GameCommand.Pass(Seat.EAST)).state
        val transition = GameEngine.reduce(state, GameCommand.Pass(Seat.SOUTH))
        state = transition.state
        assertEquals(Phase.BIDDING, state.phase)
        assertEquals(Seat.WEST, state.dealer)
        assertEquals(firstSeed + 1, state.roundSeed)
        assertTrue(transition.events.any { it is GameEvent.AllPlayersPassed })
        assertTrue(transition.events.any { it is GameEvent.RoundStarted })
    }

    @Test
    fun `trump selection gives kitty to bidder and discard restores hand`() {
        var state = bidToKitty()
        val bidder = requireNotNull(state.currentBid).seat
        state = GameEngine.reduce(state, GameCommand.SelectTrump(bidder, Suit.HEARTS)).state
        assertEquals(Phase.KITTY_EXCHANGE, state.phase)
        assertEquals(13, state.hands.getValue(bidder).size)
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GameCommand.DiscardKitty(bidder, state.hands.getValue(bidder).take(3).toSet()))
        }
        val discards = state.hands.getValue(bidder).take(4).toSet()
        state = GameEngine.reduce(state, GameCommand.DiscardKitty(bidder, discards)).state
        assertEquals(Phase.TRICK_PLAY, state.phase)
        assertEquals(9, state.hands.getValue(bidder).size)
        assertEquals(discards, state.buried)
        assertEquals(bidder, state.turn)
    }

    @Test
    fun `follow suit is mandatory when player has lead suit`() {
        val base = stateAtTrickPlay()
        val leadCard = Card(Rank.FIVE, Suit.HEARTS)
        val heartKing = Card(Rank.KING, Suit.HEARTS)
        val spadeAce = Card(Rank.ACE, Suit.SPADES)
        val state = base.copy(
            turn = Seat.NORTH,
            currentPlays = listOf(TrickPlay(Seat.WEST, leadCard)),
            hands = base.hands + (Seat.NORTH to setOf(heartKing, spadeAce))
        )
        assertEquals(setOf(heartKing), GameEngine.legalCards(state, Seat.NORTH))
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GameCommand.PlayCard(Seat.NORTH, spadeAce))
        }
        val next = GameEngine.reduce(state, GameCommand.PlayCard(Seat.NORTH, heartKing)).state
        assertEquals(2, next.currentPlays.size)
    }

    @Test
    fun `trick winner uses highest lead card or highest trump`() {
        val noTrump = listOf(
            TrickPlay(Seat.SOUTH, Card(Rank.TEN, Suit.HEARTS)),
            TrickPlay(Seat.WEST, Card(Rank.ACE, Suit.SPADES)),
            TrickPlay(Seat.NORTH, Card(Rank.KING, Suit.HEARTS)),
            TrickPlay(Seat.EAST, Card(Rank.NINE, Suit.HEARTS))
        )
        assertEquals(Seat.NORTH, GameEngine.trickWinner(noTrump, trump = null))
        val withTrump = noTrump.toMutableList().also {
            it[1] = TrickPlay(Seat.WEST, Card(Rank.ACE, Suit.HEARTS))
            it[3] = TrickPlay(Seat.EAST, Card(Rank.FIVE, Suit.SPADES))
        }
        assertEquals(Seat.EAST, GameEngine.trickWinner(withTrump, trump = Suit.SPADES))
    }

    @Test
    fun `a complete round distributes all card points and advances scoring`() {
        val state = playRound(stateAtTrickPlay(seed = 2026))
        assertTrue(state.phase == Phase.ROUND_SCORING || state.phase == Phase.MATCH_FINISHED)
        assertEquals(9, state.completedTricks.size)
        assertEquals(100, state.roundCardPoints.values.sum())
        assertEquals(36, state.completedTricks.flatMap { it.plays }.map { it.card }.toSet().size)
        assertTrue(state.completedTricks.flatMap { it.plays }.none { it.card in state.buried })
        assertTrue(state.eventLog.any { it is GameEvent.RoundCompleted })
    }

    @Test
    fun `observation never exposes other hands`() {
        val state = bidToKitty()
        val south = GameEngine.observation(state, Seat.SOUTH)
        assertEquals(9, south.hand.size)
        assertTrue(south.kittyCardsVisibleToPlayer.isEmpty())
        assertTrue(south.playerCardCounts.values.all { it == 9 })

        val bidder = requireNotNull(state.currentBid).seat
        val bidderView = GameEngine.observation(state, bidder)
        assertTrue(bidderView.kittyCardsVisibleToPlayer.isEmpty())

        val afterTrump = GameEngine.reduce(
            state,
            GameCommand.SelectTrump(bidder, Suit.HEARTS)
        ).state
        val exchangeView = GameEngine.observation(afterTrump, bidder)
        assertEquals(4, exchangeView.kittyCardsVisibleToPlayer.size)
    }

    @Test
    fun `start next round is rejected during an active round`() {
        val state = GameEngine.newMatch(seed = 3).state
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GameCommand.StartRound(seed = 4))
        }
    }

    @Test
    fun `start next round keeps match score and rotates dealer`() {
        val finished = playRound(stateAtTrickPlay(seed = 77))
        if (finished.phase == Phase.MATCH_FINISHED) return
        val score = finished.matchScore
        val oldDealer = finished.dealer
        val next = GameEngine.reduce(finished, GameCommand.StartRound(seed = 78)).state
        assertEquals(oldDealer.next(), next.dealer)
        assertEquals(score, next.matchScore)
        assertEquals(Phase.BIDDING, next.phase)
        assertTrue(next.hands.values.all { it.size == next.profile.handSize })
    }

    @Test
    fun `strict contract success requires more than the bid`() {
        val matchingSeed = (1L..200L).firstOrNull { seed ->
            val played = playRound(stateAtTrickPlay(seed))
            val bidderTeam = requireNotNull(played.currentBid).seat.team()
            played.roundCardPoints[bidderTeam] == played.currentBid?.amount
        }
        assertTrue(matchingSeed != null, "No deterministic fixture reached the exact bid.")

        val base = stateAtTrickPlay(requireNotNull(matchingSeed))
        val strictProfile = base.profile.copy(contractSuccess = ContractSuccess.MORE_THAN_BID)
        val strict = playRound(base.copy(profile = strictProfile))
        val bidderTeam = requireNotNull(strict.currentBid).seat.team()
        assertEquals(-requireNotNull(strict.currentBid).amount, strict.roundScoreDelta[bidderTeam])
    }

    @Test
    fun `reaching target score wins the match`() {
        val base = stateAtTrickPlay(seed = 77).copy(
            matchScore = mapOf(Team.NORTH_SOUTH to 400, Team.EAST_WEST to 50),
            currentBid = Bid(Seat.SOUTH, 50)
        )
        val finished = playRound(base)
        assertEquals(Phase.MATCH_FINISHED, finished.phase)
        assertEquals(Team.NORTH_SOUTH, finished.winner)
    }

    @Test
    fun `reaching negative elimination score loses the match`() {
        val base = stateAtTrickPlay(seed = 2026).copy(
            matchScore = mapOf(Team.NORTH_SOUTH to 0, Team.EAST_WEST to -195),
            currentBid = Bid(Seat.WEST, 200)
        )
        val finished = playRound(base)
        assertEquals(Phase.MATCH_FINISHED, finished.phase)
        assertEquals(Team.NORTH_SOUTH, finished.winner)
        assertTrue(finished.matchScore.getValue(Team.EAST_WEST) <= -200)
    }

    @Test
    fun `repeated legal rounds always terminate without duplicate trick cards`() {
        var state = GameEngine.newMatch(seed = 31415).state
        var rounds = 0
        while (state.phase != Phase.MATCH_FINISHED && rounds < 200) {
            state = GameEngine.reduce(state, GameCommand.PlaceBid(state.turn, 50)).state
            state = GameEngine.reduce(state, GameCommand.Pass(state.turn)).state
            state = GameEngine.reduce(state, GameCommand.Pass(state.turn)).state
            state = GameEngine.reduce(state, GameCommand.Pass(state.turn)).state
            val bidder = requireNotNull(state.currentBid).seat
            val trump = state.hands.getValue(bidder).groupingBy { it.suit }.eachCount().maxBy { it.value }.key
            state = GameEngine.reduce(state, GameCommand.SelectTrump(bidder, trump)).state
            val discards = state.hands.getValue(bidder).take(4).toSet()
            state = GameEngine.reduce(state, GameCommand.DiscardKitty(bidder, discards)).state
            state = playRound(state)
            rounds++
            if (state.phase == Phase.ROUND_SCORING) {
                state = GameEngine.reduce(state, GameCommand.StartRound(seed = 31415L + rounds)).state
            }
        }
        assertEquals(
            Phase.MATCH_FINISHED,
            state.phase,
"rounds=$rounds score=${state.matchScore}"
        )
        assertTrue(rounds < 200)
        assertFalse(state.matchScore.values.all { it == 0 })
    }
}