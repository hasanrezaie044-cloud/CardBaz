package com.cardbaz.game.ai

import com.cardbaz.game.engine.Card
import com.cardbaz.game.engine.GharatCommand
import com.cardbaz.game.engine.GharatRules
import com.cardbaz.game.engine.GameEngine
import com.cardbaz.game.engine.Phase
import com.cardbaz.game.engine.Pile
import com.cardbaz.game.engine.Rank
import com.cardbaz.game.engine.Seat
import com.cardbaz.game.engine.Suit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CardBazAiTest {

    private fun card(rank: Rank, suit: Suit = Suit.CLUBS) = Card(rank, suit)

    @Test
    fun `all difficulties finish legal matches using observations only`() {
        for (difficulty in AiDifficulty.entries) {
            repeat(3) { run ->
                val rules = GharatRules(
                    playerCount = 4,
                    targetScore = 100,
                    teamMode = false
                )
                var state = GameEngine.newMatch(rules, seed = 1000L + difficulty.ordinal * 97 + run).state
                var actions = 0
                while (state.phase != Phase.MATCH_OVER && actions < 3000) {
                    if (state.phase == Phase.ROUND_OVER) {
                        state = GameEngine.reduce(
                            state,
                            GharatCommand.StartNextRound(seed = 5000L + actions)
                        ).state
                    } else {
                        val seat = state.turn
                        val observation = GameEngine.observation(state, seat)
                        val ai = CardBazAi(
                            difficulty,
                            seed = state.round * 31L + seat.ordinal * 17L + actions
                        )
                        val chosen = ai.chooseCard(observation)
                        assertTrue(chosen in observation.hand)
                        assertTrue(chosen in GameEngine.legalCards(state, seat))
                        state = GameEngine.reduce(
                            state,
                            GharatCommand.PlayCard(seat, chosen)
                        ).state
                    }
                    actions++
                }
                assertEquals(
                    Phase.MATCH_OVER,
                    state.phase,
                    "AI did not finish $difficulty run $run"
                )
                assertTrue(actions < 3000)
            }
        }
    }

    @Test
    fun `hard AI takes an available capture instead of sacrificing a high card`() {
        val rules = GharatRules(playerCount = 2)
        val captureCard = card(Rank.THREE, Suit.HEARTS)
        val highCard = card(Rank.ACE, Suit.SPADES)
        val state = GameEngine.newMatch(rules, seed = 12).state.copy(
            turn = Seat.SOUTH,
            hands = mapOf(
                Seat.SOUTH to listOf(highCard, captureCard),
                Seat.NORTH to listOf(card(Rank.FOUR), card(Rank.FIVE))
            ),
            center = Pile(listOf(card(Rank.THREE, Suit.DIAMONDS))),
            collections = mapOf(
                Seat.SOUTH to Pile(),
                Seat.NORTH to Pile(listOf(card(Rank.THREE, Suit.SPADES)))
            )
        )
        val observation = GameEngine.observation(state, Seat.SOUTH)
        val chosen = CardBazAi(AiDifficulty.HARD, seed = 1).chooseCard(observation)
        assertEquals(captureCard, chosen)
    }

    @Test
    fun `AI uses first-hand Jack sweep and returns to normal choices later`() {
        val state = GameEngine.newMatch(GharatRules(playerCount = 2), seed = 21).state.copy(
            turn = Seat.SOUTH,
            hands = mapOf(
                Seat.SOUTH to listOf(card(Rank.JACK, Suit.SPADES), card(Rank.THREE, Suit.HEARTS)),
                Seat.NORTH to listOf(card(Rank.FOUR), card(Rank.FIVE))
            ),
            center = Pile(listOf(card(Rank.THREE, Suit.DIAMONDS))),
            firstHandJackAvailable = true
        )
        val ai = CardBazAi(AiDifficulty.HARD, seed = 2)
        assertEquals(card(Rank.JACK, Suit.SPADES), ai.chooseCard(GameEngine.observation(state, Seat.SOUTH)))

        val laterHand = state.copy(firstHandJackAvailable = false)
        assertEquals(card(Rank.THREE, Suit.HEARTS), ai.chooseCard(GameEngine.observation(laterHand, Seat.SOUTH)))
    }

    @Test
    fun `AI choice remains legal when no capture exists`() {
        val state = GameEngine.newMatch(GharatRules(playerCount = 3), seed = 77).state
        for (difficulty in AiDifficulty.entries) {
            val observation = GameEngine.observation(state, state.turn)
            val chosen = CardBazAi(difficulty, seed = 9).chooseCard(observation)
            assertTrue(chosen in observation.legalCards)
        }
    }
}