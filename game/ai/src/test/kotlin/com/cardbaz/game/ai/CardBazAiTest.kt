package com.cardbaz.game.ai

import com.cardbaz.game.engine.GameCommand
import com.cardbaz.game.engine.GameEngine
import com.cardbaz.game.engine.Phase
import com.cardbaz.game.engine.Seat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CardBazAiTest {

    @Test
    fun `all difficulty levels complete legal matches using observations only`() {
        for (difficulty in AiDifficulty.entries) {
            repeat(3) { run ->
            val matchSeed = 1000L + difficulty.ordinal * 100 + run * 1000
            var state = GameEngine.newMatch(seed = matchSeed).state
            val players = Seat.entries.associateWith { seat ->
                CardBazAi(difficulty, seed = matchSeed + seat.ordinal * 17L)
            }
            var actions = 0
            while (state.phase != Phase.MATCH_FINISHED && actions < 6000) {
                val seat = state.turn
                val ai = players.getValue(seat)
                val observation = GameEngine.observation(state, seat)
                state = when (state.phase) {
                    Phase.BIDDING -> {
                        val bid = ai.chooseBid(observation)
                        if (bid == null) {
                            GameEngine.reduce(state, GameCommand.Pass(seat)).state
                        } else {
                            assertTrue(bid in GameEngine.allowedBids(state, seat))
                            GameEngine.reduce(state, GameCommand.PlaceBid(seat, bid)).state
                        }
                    }
                    Phase.TRUMP_SELECTION -> {
                        GameEngine.reduce(state, GameCommand.SelectTrump(seat, ai.chooseTrump(observation))).state
                    }
                    Phase.KITTY_EXCHANGE -> {
                        val discards = ai.chooseDiscards(observation)
                        assertEquals(state.profile.kittySize, discards.size)
                        assertTrue(discards.all { it in observation.hand })
                        GameEngine.reduce(state, GameCommand.DiscardKitty(seat, discards)).state
                    }
                    Phase.TRICK_PLAY -> {
                        val card = ai.chooseCard(observation)
                        assertTrue(card in observation.legalCards)
                        GameEngine.reduce(state, GameCommand.PlayCard(seat, card)).state
                    }
                    Phase.ROUND_SCORING -> {
                        GameEngine.reduce(state, GameCommand.StartRound(seed = 2000L + actions)).state
                    }
                    Phase.MATCH_FINISHED -> state
                }
                actions++
            }
            assertEquals(
                Phase.MATCH_FINISHED,
                state.phase,
                "AI match did not finish for $difficulty run $run"
            )
            assertTrue(actions < 6000)
            }
        }
    }

    @Test
    fun `beginner still chooses only legal cards`() {
        var state = GameEngine.newMatch(seed = 55).state
        state = GameEngine.reduce(state, GameCommand.PlaceBid(state.turn, 50)).state
        repeat(3) { state = GameEngine.reduce(state, GameCommand.Pass(state.turn)).state }
        val bidder = state.currentBid!!.seat
        val ai = CardBazAi(AiDifficulty.BEGINNER, seed = 7)
        state = GameEngine.reduce(state, GameCommand.SelectTrump(bidder, ai.chooseTrump(GameEngine.observation(state, bidder)))).state
        val discards = ai.chooseDiscards(GameEngine.observation(state, bidder))
        state = GameEngine.reduce(state, GameCommand.DiscardKitty(bidder, discards)).state
        repeat(20) {
            if (state.phase == Phase.TRICK_PLAY) {
                val observation = GameEngine.observation(state, state.turn)
                val card = ai.chooseCard(observation)
                assertTrue(card in GameEngine.legalCards(state, state.turn))
                state = GameEngine.reduce(state, GameCommand.PlayCard(state.turn, card)).state
            }
        }
    }
}