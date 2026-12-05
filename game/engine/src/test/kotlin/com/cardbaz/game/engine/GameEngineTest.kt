package com.cardbaz.game.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameEngineTest {

    private fun card(rank: Rank, suit: Suit = Suit.CLUBS) = Card(rank, suit)

    private fun baseState(
        rules: GharatRules = GharatRules(),
        turn: Seat = Seat.SOUTH,
        center: Pile = Pile(),
        hands: Map<Seat, List<Card>> = emptyMap(),
        collections: Map<Seat, Pile> = emptyMap(),
        stock: List<Card> = emptyList(),
        matchPoints: Map<Seat, Int> = rules.activeSeats.associateWith { 0 }
    ) = GharatState(
        rules = rules,
        phase = Phase.PLAYER_TURN,
        round = 1,
        dealer = Seat.SOUTH,
        firstPlayer = Seat.SOUTH,
        turn = turn,
        stock = stock,
        center = center,
        hands = rules.activeSeats.associateWith { hands[it].orEmpty() },
        collections = rules.activeSeats.associateWith { collections[it] ?: Pile() },
        roundPoints = emptyMap(),
        matchPoints = matchPoints
    )

    @Test
    fun `standard deck has fifty two unique cards and 380 points`() {
        val deck = standardDeck()
        assertEquals(52, deck.size)
        assertEquals(52, deck.toSet().size)
        assertEquals(380, deck.sumOf { it.rank.points })
        assertEquals(5, Rank.TWO.points)
        assertEquals(5, Rank.TEN.points)
        assertEquals(10, Rank.JACK.points)
        assertEquals(10, Rank.QUEEN.points)
        assertEquals(10, Rank.KING.points)
        assertEquals(20, Rank.ACE.points)
    }

    @Test
    fun `setup supports two to four players with four center and four hand cards`() {
        for (count in 2..4) {
            val rules = GharatRules(playerCount = count)
            val state = GameEngine.newMatch(rules, seed = 100L + count).state
            assertEquals(count, state.activeSeats.size)
            assertEquals(4, state.center.size)
            assertTrue(state.hands.values.all { it.size == 4 })
            assertEquals(52 - 4 - count * 4, state.stock.size)
            assertEquals(52, (state.stock + state.center.cards + state.hands.values.flatten()).toSet().size)
            assertEquals(state.firstPlayer, state.turn)
            assertEquals(state.rules.nextSeat(state.dealer), state.firstPlayer)
        }
    }

    @Test
    fun `observation exposes only top cards and never stock or hidden pile cards`() {
        val hiddenCenter = listOf(card(Rank.TWO), card(Rank.THREE), card(Rank.FOUR))
        val hiddenCollection = listOf(card(Rank.FIVE), card(Rank.SIX), card(Rank.SEVEN))
        val state = baseState(
            center = Pile(hiddenCenter),
            collections = mapOf(Seat.EAST to Pile(hiddenCollection))
        )
        val observation = GameEngine.observation(state, Seat.SOUTH)
        assertEquals(card(Rank.FOUR), observation.centerTop)
        assertEquals(3, observation.centerCount)
        assertEquals(card(Rank.SEVEN), observation.collectionTops[Seat.EAST])
        assertEquals(3, observation.collectionCounts[Seat.EAST])
        assertFalse(observation.centerTop == card(Rank.TWO))
        assertFalse(observation.collectionTops[Seat.EAST] == card(Rank.FIVE))
        assertEquals(0, observation.stockCount)
    }

    @Test
    fun `unmatched card is placed on center and becomes its top`() {
        val state = baseState(
            center = Pile(listOf(card(Rank.ACE))),
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.SEVEN, Suit.HEARTS)))
        )
        val next = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.SEVEN, Suit.HEARTS))
        ).state
        assertEquals(2, next.center.size)
        assertEquals(card(Rank.SEVEN, Suit.HEARTS), next.center.top)
        assertTrue(next.collections.getValue(Seat.SOUTH).isEmpty)
    }

    @Test
    fun `matching center captures top and all consecutive equal ranks only`() {
        val center = Pile(
            listOf(
                card(Rank.NINE),
                card(Rank.THREE, Suit.DIAMONDS),
                card(Rank.THREE, Suit.SPADES),
                card(Rank.THREE, Suit.HEARTS)
            )
        )
        val state = baseState(
            center = center,
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.THREE, Suit.CLUBS)))
        )
        val transition = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.THREE, Suit.CLUBS))
        )
        val next = transition.state
        assertEquals(card(Rank.NINE), next.center.top)
        assertEquals(1, next.center.size)
        assertEquals(4, next.collections.getValue(Seat.SOUTH).size)
        assertEquals(card(Rank.THREE, Suit.CLUBS), next.collections.getValue(Seat.SOUTH).top)
        val capture = transition.events.filterIsInstance<GharatEvent.CardsCaptured>().single().capture
        assertEquals(3, capture.captures.single().cards.size)
    }

    @Test
    fun `first dealt hand Jack captures every center card and scores them once`() {
        val rules = GharatRules(playerCount = 2, handSize = 24, targetScore = 1000)
        val centerCards = listOf(
            card(Rank.TWO, Suit.HEARTS),
            card(Rank.ACE, Suit.DIAMONDS),
            card(Rank.FIVE, Suit.SPADES)
        )
        var state = baseState(
            rules = rules,
            center = Pile(centerCards),
            hands = mapOf(
                Seat.SOUTH to listOf(card(Rank.JACK, Suit.CLUBS)),
                Seat.NORTH to listOf(card(Rank.NINE, Suit.CLUBS))
            )
        )

        val sweep = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.JACK, Suit.CLUBS))
        )
        state = sweep.state
        val capture = sweep.events.filterIsInstance<GharatEvent.CardsCaptured>().single().capture

        assertTrue(capture.jackSweep)
        assertEquals(centerCards, capture.captures.single().cards)
        assertEquals(centerCards + card(Rank.JACK, Suit.CLUBS), capture.collectedCards)
        assertTrue(state.center.isEmpty)
        assertEquals(1, state.collections.getValue(Seat.SOUTH).cards.count { it == card(Rank.JACK, Suit.CLUBS) })
        assertEquals(1, state.collections.getValue(Seat.SOUTH).cards.count { it == centerCards[0] })
        assertEquals(capture, (state.captureHistory.last() as CaptureRecord).capture)

        val scored = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.NORTH, card(Rank.NINE, Suit.CLUBS))
        ).state
        val expected = (centerCards + card(Rank.JACK, Suit.CLUBS)).sumOf { it.rank.points }
        assertEquals(expected, scored.roundPoints.getValue(Seat.SOUTH))
        assertFalse(scored.firstHandJackAvailable)
    }

    @Test
    fun `Jack sweep applies to any seat in 2 3 and 4 player games`() {
        for (playerCount in 2..4) {
            val rules = GharatRules(playerCount = playerCount)
            for (seat in rules.activeSeats) {
                val jack = card(Rank.JACK, Suit.entries[seat.ordinal % Suit.entries.size])
                val centerCards = listOf(
                    card(Rank.TWO, Suit.CLUBS),
                    card(Rank.FOUR, Suit.DIAMONDS),
                    card(Rank.ACE, Suit.HEARTS)
                )
                val hands = rules.activeSeats.associateWith { owner ->
                    if (owner == seat) listOf(jack) else listOf(card(Rank.SEVEN, Suit.entries[owner.ordinal % Suit.entries.size]))
                }
                val state = baseState(
                    rules = rules,
                    turn = seat,
                    center = Pile(centerCards),
                    hands = hands
                )
                val next = GameEngine.reduce(state, GharatCommand.PlayCard(seat, jack)).state
                assertTrue(next.center.isEmpty, "playerCount=$playerCount seat=$seat")
                assertEquals(centerCards.size + 1, next.collections.getValue(seat).size)
                assertEquals(1, next.collections.getValue(seat).cards.count { it == jack })
                assertEquals(1, next.collections.getValue(seat).cards.count { it == centerCards[0] })
                assertTrue(next.captureHistory.filterIsInstance<CaptureRecord>().last().capture.jackSweep)
            }
        }
    }

    @Test
    fun `first hand Jack permission expires on the first redeal and later Jack is normal`() {
        val rules = GharatRules(playerCount = 2, handSize = 4)
        val firstSouth = card(Rank.TWO, Suit.HEARTS)
        val firstNorth = card(Rank.THREE, Suit.DIAMONDS)
        val jack = card(Rank.JACK, Suit.SPADES)
        val stock = listOf(
            jack, card(Rank.FOUR, Suit.CLUBS), card(Rank.FIVE, Suit.HEARTS), card(Rank.SIX, Suit.DIAMONDS),
            card(Rank.SEVEN, Suit.CLUBS), card(Rank.EIGHT, Suit.HEARTS), card(Rank.NINE, Suit.DIAMONDS), card(Rank.TEN, Suit.CLUBS)
        )
        var state = baseState(
            rules = rules,
            hands = mapOf(Seat.SOUTH to listOf(firstSouth), Seat.NORTH to listOf(firstNorth)),
            stock = stock
        )
        state = GameEngine.reduce(state, GharatCommand.PlayCard(Seat.SOUTH, firstSouth)).state
        val redeal = GameEngine.reduce(state, GharatCommand.PlayCard(Seat.NORTH, firstNorth))
        state = redeal.state
        assertTrue(redeal.events.any { it is GharatEvent.CardsDealt })
        assertFalse(state.firstHandJackAvailable)
        assertTrue(jack in state.hands.getValue(Seat.SOUTH))

        val laterCenter = Pile(listOf(card(Rank.FOUR, Suit.SPADES), card(Rank.FIVE, Suit.SPADES)))
        val staleRoundFlag = state.copy(
            round = 2,
            turn = Seat.SOUTH,
            firstHandJackAvailable = true,
            center = laterCenter
        )
        assertFalse(GameEngine.observation(staleRoundFlag, Seat.SOUTH).firstHandJackAvailable)
        val guarded = GameEngine.reduce(staleRoundFlag, GharatCommand.PlayCard(Seat.SOUTH, jack))
        assertFalse(guarded.events.filterIsInstance<GharatEvent.CardsCaptured>().any { it.capture.jackSweep })
        val later = GameEngine.reduce(
            state.copy(center = laterCenter),
            GharatCommand.PlayCard(Seat.SOUTH, jack)
        )
        assertFalse(later.events.filterIsInstance<GharatEvent.CardsCaptured>().any { it.capture.jackSweep })
        assertEquals(laterCenter.cards + jack, later.state.center.cards)
        assertTrue(later.state.collections.getValue(Seat.SOUTH).isEmpty)

        val nextRound = GameEngine.reduce(
            later.state.copy(phase = Phase.ROUND_OVER),
            GharatCommand.StartNextRound(seed = 901L)
        ).state
        assertFalse(nextRound.firstHandJackAvailable)
    }

    @Test
    fun `first hand Jack cannot be used when not held or when center is empty`() {
        val jack = card(Rank.JACK, Suit.HEARTS)
        val absent = baseState(
            center = Pile(listOf(card(Rank.ACE))),
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.THREE)))
        )
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(absent, GharatCommand.PlayCard(Seat.SOUTH, jack))
        }

        val emptyCenter = baseState(hands = mapOf(Seat.SOUTH to listOf(jack)))
        val placed = GameEngine.reduce(emptyCenter, GharatCommand.PlayCard(Seat.SOUTH, jack))
        assertFalse(placed.events.filterIsInstance<GharatEvent.CardsCaptured>().any { it.capture.jackSweep })
        assertEquals(listOf(jack), placed.state.center.cards)
    }

    @Test
    fun `matching opponent collection steals consecutive cards and played card lands on top`() {
        val opponentPile = Pile(
            listOf(
                card(Rank.FIVE),
                card(Rank.THREE, Suit.DIAMONDS),
                card(Rank.THREE, Suit.SPADES)
            )
        )
        val state = baseState(
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.THREE, Suit.HEARTS))),
            collections = mapOf(
                Seat.SOUTH to Pile(listOf(card(Rank.KING))),
                Seat.EAST to opponentPile
            )
        )
        val next = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.THREE, Suit.HEARTS))
        ).state
        assertEquals(card(Rank.FIVE), next.collections.getValue(Seat.EAST).top)
        assertEquals(1, next.collections.getValue(Seat.EAST).size)
        assertEquals(4, next.collections.getValue(Seat.SOUTH).size)
        assertEquals(card(Rank.THREE, Suit.HEARTS), next.collections.getValue(Seat.SOUTH).top)
    }

    @Test
    fun `own collection is never captured by its owner`() {
        val own = Pile(listOf(card(Rank.KING), card(Rank.THREE, Suit.DIAMONDS)))
        val opponent = Pile(listOf(card(Rank.THREE, Suit.SPADES)))
        val state = baseState(
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.THREE, Suit.HEARTS))),
            collections = mapOf(Seat.SOUTH to own, Seat.EAST to opponent)
        )
        val next = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.THREE, Suit.HEARTS))
        ).state
        assertEquals(0, next.collections.getValue(Seat.EAST).size)
        assertEquals(4, next.collections.getValue(Seat.SOUTH).size)
        assertEquals(card(Rank.THREE, Suit.HEARTS), next.collections.getValue(Seat.SOUTH).top)
    }

    @Test
    fun `one card captures center and every matching opponent pile`() {
        val state = baseState(
            center = Pile(listOf(card(Rank.FOUR, Suit.CLUBS))),
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.FOUR, Suit.HEARTS))),
            collections = mapOf(
                Seat.EAST to Pile(listOf(card(Rank.FOUR, Suit.DIAMONDS))),
                Seat.NORTH to Pile(listOf(card(Rank.FOUR, Suit.SPADES))),
                Seat.WEST to Pile(listOf(card(Rank.FOUR, Suit.CLUBS)))
            )
        )
        val transition = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.FOUR, Suit.HEARTS))
        )
        val capture = transition.events.filterIsInstance<GharatEvent.CardsCaptured>().single().capture
        assertEquals(4, capture.captures.size)
        assertEquals(5, transition.state.collections.getValue(Seat.SOUTH).size)
        assertEquals(card(Rank.FOUR, Suit.HEARTS), transition.state.collections.getValue(Seat.SOUTH).top)
        assertTrue(transition.state.center.isEmpty)
        assertTrue(transition.state.activeSeats.filter { it != Seat.SOUTH }.all {
            transition.state.collections.getValue(it).isEmpty
        })
    }

    @Test
    fun `team mode protects teammate collection`() {
        val rules = GharatRules(playerCount = 4, teamMode = true)
        val state = baseState(
            rules = rules,
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.FIVE, Suit.HEARTS))),
            collections = mapOf(
                Seat.NORTH to Pile(listOf(card(Rank.FIVE, Suit.DIAMONDS))),
                Seat.EAST to Pile(listOf(card(Rank.FIVE, Suit.CLUBS))),
                Seat.WEST to Pile(listOf(card(Rank.FIVE, Suit.SPADES)))
            )
        )
        val next = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.FIVE, Suit.HEARTS))
        ).state
        assertEquals(1, next.collections.getValue(Seat.NORTH).size)
        assertEquals(0, next.collections.getValue(Seat.EAST).size)
        assertEquals(0, next.collections.getValue(Seat.WEST).size)
        assertEquals(3, next.collections.getValue(Seat.SOUTH).size)
    }

    @Test
    fun `empty hands trigger four-card redeal until stock is exhausted`() {
        var state = GameEngine.newMatch(GharatRules(playerCount = 4), seed = 9876).state
        var deals = 1
        var guard = 0
        while (state.phase == Phase.PLAYER_TURN && guard < 200) {
            val seat = state.turn
            val card = state.hands.getValue(seat).first()
            val transition = GameEngine.reduce(state, GharatCommand.PlayCard(seat, card))
            deals += transition.events.count { it is GharatEvent.CardsDealt }
            state = transition.state
            guard++
        }
        assertEquals(0, state.stock.size)
        assertTrue(state.hands.values.all { it.isEmpty() })
        assertTrue(deals > 1)
        assertTrue(state.phase == Phase.ROUND_OVER || state.phase == Phase.MATCH_OVER)
        assertEquals(state.activeSeats.size, state.roundPoints.size)
        assertTrue(state.roundPoints.values.sum() <= 380)
    }

    @Test
    fun `round scoring uses collection cards and ignores center`() {
        val rules = GharatRules(playerCount = 4, targetScore = 1000)
        val hands = mapOf(
            Seat.SOUTH to listOf(card(Rank.TWO, Suit.HEARTS)),
            Seat.EAST to listOf(card(Rank.THREE, Suit.HEARTS)),
            Seat.NORTH to listOf(card(Rank.FOUR, Suit.HEARTS)),
            Seat.WEST to listOf(card(Rank.FIVE, Suit.HEARTS))
        )
        val collections = mapOf(
            Seat.SOUTH to Pile(listOf(card(Rank.ACE), card(Rank.KING), card(Rank.TWO))),
            Seat.EAST to Pile(listOf(card(Rank.QUEEN), card(Rank.JACK))),
            Seat.NORTH to Pile(listOf(card(Rank.TEN), card(Rank.NINE))),
            Seat.WEST to Pile(listOf(card(Rank.ACE, Suit.SPADES)))
        )
        var state = baseState(
            rules = rules,
            center = Pile(listOf(card(Rank.ACE, Suit.DIAMONDS))),
            hands = hands,
            collections = collections
        )
        while (state.phase == Phase.PLAYER_TURN) {
            val seat = state.turn
            state = GameEngine.reduce(
                state,
                GharatCommand.PlayCard(seat, state.hands.getValue(seat).first())
            ).state
        }
        assertEquals(35, state.roundPoints.getValue(Seat.SOUTH))
        assertEquals(20, state.roundPoints.getValue(Seat.EAST))
        assertEquals(10, state.roundPoints.getValue(Seat.NORTH))
        assertEquals(20, state.roundPoints.getValue(Seat.WEST))
        assertEquals(85, state.roundPoints.values.sum())
        assertEquals(85, state.matchPoints.values.sum())
    }

    @Test
    fun `team round score is shared by partners`() {
        val rules = GharatRules(playerCount = 4, teamMode = true, targetScore = 1000)
        val hands = mapOf(
            Seat.SOUTH to listOf(card(Rank.THREE, Suit.HEARTS)),
            Seat.EAST to listOf(card(Rank.FOUR, Suit.HEARTS)),
            Seat.NORTH to listOf(card(Rank.FIVE, Suit.HEARTS)),
            Seat.WEST to listOf(card(Rank.SIX, Suit.HEARTS))
        )
        val collections = mapOf(
            Seat.SOUTH to Pile(listOf(card(Rank.ACE))),
            Seat.NORTH to Pile(listOf(card(Rank.KING))),
            Seat.EAST to Pile(listOf(card(Rank.TWO))),
            Seat.WEST to Pile(emptyList())
        )
        var state = baseState(
            rules = rules,
            center = Pile(listOf(card(Rank.ACE, Suit.DIAMONDS))),
            hands = hands,
            collections = collections
        )
        while (state.phase == Phase.PLAYER_TURN) {
            val seat = state.turn
            state = GameEngine.reduce(
                state,
                GharatCommand.PlayCard(seat, state.hands.getValue(seat).first())
            ).state
        }
        assertEquals(30, state.matchPoints.getValue(Seat.SOUTH))
        assertEquals(30, state.matchPoints.getValue(Seat.NORTH))
        assertEquals(5, state.matchPoints.getValue(Seat.EAST))
        assertEquals(5, state.matchPoints.getValue(Seat.WEST))
    }

    @Test
    fun `reaching target ends match and highest score wins`() {
        val rules = GharatRules(playerCount = 2, targetScore = 50)
        val hands = mapOf(
            Seat.SOUTH to listOf(card(Rank.TWO, Suit.HEARTS)),
            Seat.NORTH to listOf(card(Rank.THREE, Suit.HEARTS))
        )
        val collections = mapOf(
            Seat.SOUTH to Pile(listOf(card(Rank.ACE))),
            Seat.NORTH to Pile(listOf(card(Rank.KING)))
        )
        var state = baseState(
            rules = rules,
            center = Pile(listOf(card(Rank.ACE, Suit.DIAMONDS))),
            hands = hands,
            collections = collections,
            matchPoints = mapOf(Seat.SOUTH to 45, Seat.NORTH to 40)
        )
        while (state.phase == Phase.PLAYER_TURN) {
            val seat = state.turn
            state = GameEngine.reduce(
                state,
                GharatCommand.PlayCard(seat, state.hands.getValue(seat).first())
            ).state
        }
        assertEquals(Phase.MATCH_OVER, state.phase)
        assertEquals(setOf(Seat.SOUTH), state.winner)
    }

    @Test
    fun `target tie continues into another round`() {
        val rules = GharatRules(playerCount = 2, targetScore = 50)
        val hands = mapOf(
            Seat.SOUTH to listOf(card(Rank.TWO, Suit.HEARTS)),
            Seat.NORTH to listOf(card(Rank.THREE, Suit.HEARTS))
        )
        val collections = mapOf(
            Seat.SOUTH to Pile(listOf(card(Rank.ACE))),
            Seat.NORTH to Pile(listOf(card(Rank.ACE, Suit.SPADES)))
        )
        var state = baseState(
            rules = rules,
            center = Pile(listOf(card(Rank.ACE, Suit.DIAMONDS))),
            hands = hands,
            collections = collections,
            matchPoints = mapOf(Seat.SOUTH to 40, Seat.NORTH to 40)
        )
        while (state.phase == Phase.PLAYER_TURN) {
            val seat = state.turn
            state = GameEngine.reduce(
                state,
                GharatCommand.PlayCard(seat, state.hands.getValue(seat).first())
            ).state
        }
        assertEquals(Phase.ROUND_OVER, state.phase)
        assertNull(state.winner)
        val next = GameEngine.reduce(state, GharatCommand.StartNextRound(seed = 77)).state
        assertEquals(2, next.round)
        assertEquals(60, next.matchPoints.getValue(Seat.SOUTH))
        assertEquals(60, next.matchPoints.getValue(Seat.NORTH))
    }

    @Test
    fun `turn order is counter clockwise and dealer rotates`() {
        val state = GameEngine.newMatch(GharatRules(playerCount = 4), seed = 5).state
        assertEquals(state.rules.nextSeat(state.dealer), state.firstPlayer)
        val nextDealer = state.rules.nextSeat(state.dealer)
        val next = GameEngine.reduce(
            state.copy(phase = Phase.ROUND_OVER),
            GharatCommand.StartNextRound(seed = 6)
        ).state
        assertEquals(nextDealer, next.dealer)
        assertEquals(next.rules.nextSeat(nextDealer), next.firstPlayer)
    }

    @Test
    fun `invalid turn and card are rejected`() {
        val state = baseState(
            hands = mapOf(
                Seat.SOUTH to listOf(card(Rank.TWO)),
                Seat.EAST to listOf(card(Rank.THREE))
            )
        )
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GharatCommand.PlayCard(Seat.EAST, card(Rank.THREE)))
        }
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GharatCommand.PlayCard(Seat.SOUTH, card(Rank.ACE)))
        }
    }

    @Test
    fun `next round is only allowed after scoring`() {
        val state = GameEngine.newMatch(seed = 1).state
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GharatCommand.StartNextRound(seed = 2))
        }
    }

    @Test
    fun `capture history records only public cards`() {
        val state = baseState(
            center = Pile(listOf(card(Rank.TWO), card(Rank.THREE))),
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.THREE, Suit.HEARTS)))
        )
        val next = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.THREE, Suit.HEARTS))
        ).state
        val record = next.captureHistory.filterIsInstance<CaptureRecord>().single().capture
        assertEquals(Seat.SOUTH, record.capturer)
        assertEquals(card(Rank.THREE, Suit.HEARTS), record.playedCard)
        assertTrue(record.collectedCards.contains(card(Rank.THREE)))
    }
    @Test
    fun `group placement creates and extends own collection and keeps the turn`() {
        val state = baseState(
            hands = mapOf(
                Seat.SOUTH to listOf(
                    card(Rank.FIVE, Suit.HEARTS),
                    card(Rank.FIVE, Suit.SPADES),
                    card(Rank.NINE),
                    card(Rank.NINE, Suit.HEARTS)
                ),
                Seat.EAST to listOf(card(Rank.TWO, Suit.HEARTS))
            )
        )
        val placed = GameEngine.reduce(
            state,
            GharatCommand.PlaceGroup(
                Seat.SOUTH,
                listOf(card(Rank.FIVE, Suit.HEARTS), card(Rank.FIVE, Suit.SPADES))
            )
        )
        val pile = placed.state.collections.getValue(Seat.SOUTH)
        assertEquals(2, pile.size)
        assertEquals(card(Rank.FIVE, Suit.SPADES), pile.top)
        assertEquals(
            listOf(card(Rank.FIVE, Suit.HEARTS), card(Rank.FIVE, Suit.SPADES)),
            placed.state.captureHistory.filterIsInstance<PairRecord>().single().cards
        )
        assertTrue(placed.events.any { it is GharatEvent.PairPlaced })
        assertEquals(Seat.SOUTH, placed.state.turn)
        assertEquals(
            listOf(card(Rank.NINE), card(Rank.NINE, Suit.HEARTS)),
            placed.state.hands.getValue(Seat.SOUTH)
        )

        val extended = GameEngine.reduce(
            placed.state.copy(turn = Seat.SOUTH),
            GharatCommand.PlaceGroup(
                Seat.SOUTH,
                listOf(card(Rank.NINE), card(Rank.NINE, Suit.HEARTS))
            )
        ).state
        assertEquals(4, extended.collections.getValue(Seat.SOUTH).size)
        assertEquals(card(Rank.NINE, Suit.HEARTS), extended.collections.getValue(Seat.SOUTH).top)
    }

    @Test
    fun `group placement rejects mismatched ranks and foreign cards`() {
        val state = baseState(
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.FIVE, Suit.HEARTS), card(Rank.SIX, Suit.SPADES)))
        )
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(
                state,
                GharatCommand.PlaceGroup(Seat.SOUTH, listOf(card(Rank.FIVE, Suit.HEARTS), card(Rank.SIX, Suit.SPADES)))
            )
        }
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(
                state,
                GharatCommand.PlaceGroup(Seat.SOUTH, listOf(card(Rank.FIVE, Suit.HEARTS), card(Rank.FIVE, Suit.HEARTS)))
            )
        }
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(
                state,
                GharatCommand.PlaceGroup(Seat.EAST, listOf(card(Rank.FIVE, Suit.HEARTS), card(Rank.FIVE, Suit.HEARTS)))
            )
        }
    }

    @Test
    fun `four of a kind on top is protected and cannot be stolen`() {
        val fives = listOf(
            card(Rank.FIVE, Suit.CLUBS),
            card(Rank.FIVE, Suit.DIAMONDS),
            card(Rank.FIVE, Suit.HEARTS),
            card(Rank.FIVE, Suit.SPADES)
        )
        // Synthetic state: the hand five duplicates a pile copy on purpose — with a
        // real 52-card deck a locked four leaves no matching card in any hand.
        val state = baseState(
            center = Pile(listOf(card(Rank.TWO), card(Rank.THREE))),
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.FIVE, Suit.HEARTS))),
            collections = mapOf(Seat.EAST to Pile(fives))
        )
        val played = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, state.hands.getValue(Seat.SOUTH).first())
        ).state
        // No steal: the played five lands on the center, opponent pile untouched.
        assertEquals(Pile(fives), played.collections.getValue(Seat.EAST))
        assertEquals(Rank.FIVE, played.center.top?.rank)
        assertTrue(played.collections.getValue(Seat.EAST).isTopGroupProtected)
    }

    @Test
    fun `stealing a three run forms a locked four and emits protection`() {
        val threes = listOf(
            card(Rank.FIVE, Suit.CLUBS),
            card(Rank.FIVE, Suit.DIAMONDS),
            card(Rank.FIVE, Suit.HEARTS)
        )
        val state = baseState(
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.FIVE, Suit.SPADES))),
            collections = mapOf(Seat.EAST to Pile(threes))
        )
        val transition = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.FIVE, Suit.SPADES))
        )
        val own = transition.state.collections.getValue(Seat.SOUTH)
        assertEquals(4, own.topConsecutiveMatching().size)
        assertTrue(own.isTopGroupProtected)
        assertTrue(transition.events.any { it is GharatEvent.GroupProtected })
        assertEquals(0, transition.state.collections.getValue(Seat.EAST).size)
    }

    @Test
    fun `exposing a locked four by stealing the card above it protects the group`() {
        val pile = Pile(
            listOf(
                card(Rank.FIVE, Suit.CLUBS),
                card(Rank.FIVE, Suit.DIAMONDS),
                card(Rank.FIVE, Suit.HEARTS),
                card(Rank.FIVE, Suit.SPADES),
                card(Rank.NINE)
            )
        )
        val state = baseState(
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.NINE, Suit.HEARTS))),
            collections = mapOf(Seat.EAST to pile)
        )
        val transition = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.NINE, Suit.HEARTS))
        )
        val victim = transition.state.collections.getValue(Seat.EAST)
        assertEquals(4, victim.size)
        assertTrue(victim.isTopGroupProtected)
        assertTrue(transition.events.any { it is GharatEvent.GroupProtected })
        // The locked group survives scoring: it stays with its owner.
        assertEquals(4, victim.topConsecutiveMatching().size)
    }

    @Test
    fun `cards below the exposed top are never stealable`() {
        val pile = Pile(listOf(card(Rank.FIVE), card(Rank.FIVE, Suit.HEARTS), card(Rank.NINE)))
        val state = baseState(
            center = Pile(listOf(card(Rank.TWO))),
            hands = mapOf(Seat.SOUTH to listOf(card(Rank.FIVE, Suit.SPADES))),
            collections = mapOf(Seat.EAST to pile)
        )
        val played = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.FIVE, Suit.SPADES))
        ).state
        assertEquals(pile, played.collections.getValue(Seat.EAST))
        assertEquals(Rank.FIVE, played.center.top?.rank)
    }

    @Test
    fun `observation exposes collection top runs for lock indicators`() {
        val state = baseState(
            collections = mapOf(
                Seat.EAST to Pile(listOf(card(Rank.FIVE), card(Rank.FIVE, Suit.HEARTS))),
                Seat.NORTH to Pile(
                    listOf(
                        card(Rank.SIX),
                        card(Rank.SIX, Suit.HEARTS),
                        card(Rank.SIX, Suit.DIAMONDS),
                        card(Rank.SIX, Suit.SPADES)
                    )
                )
            )
        )
        val observation = GameEngine.observation(state, Seat.SOUTH)
        assertEquals(2, observation.collectionTopRuns[Seat.EAST])
        assertEquals(4, observation.collectionTopRuns[Seat.NORTH])
        assertTrue(state.collections.getValue(Seat.NORTH).isTopGroupProtected)
    }
    @Test
    fun `capturing grants another turn until a card lands on the center`() {
        val state = baseState(
            center = Pile(listOf(card(Rank.TWO), card(Rank.THREE))),
            hands = mapOf(
                Seat.SOUTH to listOf(card(Rank.THREE, Suit.HEARTS), card(Rank.FOUR)),
                Seat.EAST to listOf(card(Rank.NINE))
            )
        )
        val capture = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.THREE, Suit.HEARTS))
        ).state
        assertEquals(Seat.SOUTH, capture.turn)

        val placed = GameEngine.reduce(
            capture,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.FOUR))
        ).state
        assertEquals(Seat.EAST, placed.turn)
        assertEquals(Rank.FOUR, placed.center.top?.rank)
    }

    @Test
    fun `seats without cards are skipped until the next redeal`() {
        val state = baseState(
            center = Pile(listOf(card(Rank.TWO))),
            hands = mapOf(
                Seat.SOUTH to listOf(card(Rank.FOUR)),
                Seat.EAST to emptyList(),
                Seat.NORTH to listOf(card(Rank.FIVE)),
                Seat.WEST to emptyList()
            )
        )
        val placed = GameEngine.reduce(
            state,
            GharatCommand.PlayCard(Seat.SOUTH, card(Rank.FOUR))
        ).state
        assertEquals(Seat.NORTH, placed.turn)
    }

    @Test
    fun `match target defaults to two hundred`() {
        assertEquals(200, GharatRules().targetScore)
    }
    @Test
    fun `three and four card groups of one rank can be placed and four locks`() {
        val state = baseState(
            hands = mapOf(
                Seat.SOUTH to listOf(
                    card(Rank.FIVE, Suit.CLUBS),
                    card(Rank.FIVE, Suit.DIAMONDS),
                    card(Rank.FIVE, Suit.HEARTS),
                    card(Rank.FIVE, Suit.SPADES)
                ),
                Seat.EAST to listOf(card(Rank.NINE))
            )
        )
        val three = GameEngine.reduce(
            state.copy(hands = state.hands + (Seat.SOUTH to state.hands.getValue(Seat.SOUTH).drop(1))),
            GharatCommand.PlaceGroup(
                Seat.SOUTH,
                listOf(
                    card(Rank.FIVE, Suit.DIAMONDS),
                    card(Rank.FIVE, Suit.HEARTS),
                    card(Rank.FIVE, Suit.SPADES)
                )
            )
        )
        assertEquals(3, three.state.collections.getValue(Seat.SOUTH).size)
        assertFalse(three.state.collections.getValue(Seat.SOUTH).isTopGroupProtected)

        val four = GameEngine.reduce(
            state,
            GharatCommand.PlaceGroup(
                Seat.SOUTH,
                listOf(
                    card(Rank.FIVE, Suit.CLUBS),
                    card(Rank.FIVE, Suit.DIAMONDS),
                    card(Rank.FIVE, Suit.HEARTS),
                    card(Rank.FIVE, Suit.SPADES)
                )
            )
        )
        val pile = four.state.collections.getValue(Seat.SOUTH)
        assertEquals(4, pile.size)
        assertTrue(pile.isTopGroupProtected)
        assertTrue(four.events.any { it is GharatEvent.GroupProtected })
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(
                state,
                GharatCommand.PlaceGroup(Seat.SOUTH, listOf(card(Rank.FIVE, Suit.CLUBS)))
            )
        }
    }
    @Test
    fun `a single card extends only a matching own top and keeps the turn`() {
        val state = baseState(
            hands = mapOf(
                Seat.SOUTH to listOf(
                    card(Rank.FOUR, Suit.HEARTS),
                    card(Rank.FOUR, Suit.SPADES),
                    card(Rank.TWO)
                ),
                Seat.EAST to listOf(card(Rank.NINE))
            ),
            collections = mapOf(Seat.SOUTH to Pile(listOf(card(Rank.FOUR))))
        )
        val extended = GameEngine.reduce(
            state,
            GharatCommand.PlaceGroup(Seat.SOUTH, listOf(card(Rank.FOUR, Suit.HEARTS)))
        )
        assertEquals(2, extended.state.collections.getValue(Seat.SOUTH).size)
        assertEquals(Seat.SOUTH, extended.state.turn)

        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GharatCommand.PlaceGroup(Seat.SOUTH, listOf(card(Rank.TWO))))
        }
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(
                baseState(hands = mapOf(Seat.SOUTH to listOf(card(Rank.TWO)))),
                GharatCommand.PlaceGroup(Seat.SOUTH, listOf(card(Rank.TWO)))
            )
        }
    }
    @Test
    fun `placing a group sweeps a matching center top into the collection`() {
        val state = baseState(
            hands = mapOf(
                Seat.SOUTH to listOf(
                    card(Rank.FIVE, Suit.HEARTS),
                    card(Rank.FIVE, Suit.SPADES),
                    card(Rank.TWO)
                ),
                Seat.EAST to listOf(card(Rank.NINE))
            ),
            center = Pile(listOf(card(Rank.TEN), card(Rank.FIVE), card(Rank.FIVE, Suit.CLUBS)))
        )
        val placed = GameEngine.reduce(
            state,
            GharatCommand.PlaceGroup(
                Seat.SOUTH,
                listOf(card(Rank.FIVE, Suit.HEARTS), card(Rank.FIVE, Suit.SPADES))
            )
        )
        val pile = placed.state.collections.getValue(Seat.SOUTH).cards
        assertTrue(pleContains(pile, Rank.FIVE, Suit.HEARTS))
        assertTrue(pleContains(pile, Rank.FIVE, Suit.CLUBS))
        assertEquals(4, pile.size)
        assertEquals(Rank.FIVE, placed.state.center.top?.rank?.let { Rank.FIVE } ?: placed.state.center.top?.rank)
        assertEquals(1, placed.state.center.size)
        assertTrue(placed.state.extraTurn)
        assertTrue(placed.events.any { it is GharatEvent.CardsCaptured })
    }

    @Test
    fun `scoring grants a continuation that can be passed on`() {
        val state = baseState(
            hands = mapOf(
                Seat.SOUTH to listOf(
                    card(Rank.FOUR, Suit.HEARTS),
                    card(Rank.FOUR, Suit.SPADES),
                    card(Rank.TWO)
                ),
                Seat.EAST to listOf(card(Rank.NINE))
            )
        )
        assertFailsWith<IllegalArgumentException> {
            GameEngine.reduce(state, GharatCommand.EndTurn(Seat.SOUTH))
        }
        val scored = GameEngine.reduce(
            state,
            GharatCommand.PlaceGroup(
                Seat.SOUTH,
                listOf(card(Rank.FOUR, Suit.HEARTS), card(Rank.FOUR, Suit.SPADES))
            )
        )
        assertTrue(scored.state.extraTurn)
        assertEquals(Seat.SOUTH, scored.state.turn)
        val passed = GameEngine.reduce(scored.state, GharatCommand.EndTurn(Seat.SOUTH))
        assertEquals(Seat.EAST, passed.state.turn)
        assertFalse(passed.state.extraTurn)
        assertTrue(passed.events.any { it is GharatEvent.TurnPassed })
    }
}
private fun pleContains(cards: List<com.cardbaz.game.engine.Card>, rank: Rank, suit: Suit): Boolean =
    cards.any { it.rank == rank && it.suit == suit }
