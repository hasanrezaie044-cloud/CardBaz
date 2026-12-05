package com.cardbaz.game.ai

import com.cardbaz.game.engine.CaptureRecord
import com.cardbaz.game.engine.CaptureSource
import com.cardbaz.game.engine.Card
import com.cardbaz.game.engine.GharatObservation
import com.cardbaz.game.engine.PairRecord
import com.cardbaz.game.engine.Phase
import com.cardbaz.game.engine.Pile
import com.cardbaz.game.engine.Seat
import kotlin.math.max
import kotlin.random.Random

enum class AiDifficulty {
    EASY,
    MEDIUM,
    HARD
}

/**
 * Information-set AI for Ghârat.
 *
 * It receives only [GharatObservation]: its own hand, visible top cards and
 * public capture history. It never receives the stock, hidden center cards or
 * face-down collection cards.
 */
class CardBazAi(
    private val difficulty: AiDifficulty,
    private val seed: Long = 0L
) {
    private val random = Random(seed)

    fun chooseCard(observation: GharatObservation): Card {
        require(observation.phase == Phase.PLAYER_TURN)
        val legal = observation.legalCards
        require(legal.isNotEmpty()) { "The AI has no legal card." }
        if (observation.firstHandJackAvailable && observation.centerCount > 0) {
            legal.firstOrNull { it.rank == com.cardbaz.game.engine.Rank.JACK }?.let { return it }
        }
        if (legal.size == 1) return legal.first()

        val publicCollections = if (difficulty == AiDifficulty.HARD) {
            reconstructPublicCollections(observation)
        } else {
            emptyMap()
        }
        val seenCards = visibleAndRememberedCards(observation, publicCollections)
        val scored = legal.map { card ->
            card to evaluate(card, observation, publicCollections, seenCards)
        }.sortedByDescending { it.second }

        return when (difficulty) {
            AiDifficulty.EASY -> {
                val pool = scored.take(3)
                pool[random.nextInt(pool.size)].first
            }
            AiDifficulty.MEDIUM -> {
                if (scored.size > 1 && random.nextFloat() < 0.18f) scored[1].first else scored.first().first
            }
            AiDifficulty.HARD -> scored.first().first
        }
    }

    private fun evaluate(
        card: Card,
        observation: GharatObservation,
        publicCollections: Map<Seat, Pile>,
        seenCards: Set<Card>
    ): Double {
        val captures = captureSources(card, observation, publicCollections)
        val capturedCards = captures.flatMap { it.second }
        val isCapture = captures.isNotEmpty()
        val cardPoints = observation.rules.cardPoints.getValue(card.rank)

        var value = if (isCapture) cardPoints.toDouble() else -cardPoints * 0.45
        for ((source, cards) in captures) {
            val points = cards.sumOf { observation.rules.cardPoints.getValue(it.rank) }
            value += when (source) {
                CaptureSource.Center -> points + cards.size * 0.35
                is CaptureSource.Collection -> points * 1.35 + cards.size * 0.55
            }
        }

        if (isCapture) {
            val ownPile = publicCollections[observation.seat] ?: Pile()
            val ownBlock = ownPile.cards.takeLastWhile { it.rank == card.rank }
            val exposedValue = ownBlock.sumOf { observation.rules.cardPoints.getValue(it.rank) } +
                capturedCards.sumOf { observation.rules.cardPoints.getValue(it.rank) } + cardPoints
            val remainingCopies = remainingCopies(card, observation, seenCards)
            val riskFactor = when (difficulty) {
                AiDifficulty.EASY -> 0.015
                AiDifficulty.MEDIUM -> 0.055
                AiDifficulty.HARD -> 0.12
            }
            value -= remainingCopies * exposedValue * riskFactor
            value += when (difficulty) {
                AiDifficulty.EASY -> random.nextDouble(0.0, 3.0)
                AiDifficulty.MEDIUM -> random.nextDouble(0.0, 0.8)
                AiDifficulty.HARD -> 0.0
            }
        } else {
            val remainingCopies = remainingCopies(card, observation, seenCards)
            value -= remainingCopies * cardPoints * 0.08
            value += when (difficulty) {
                AiDifficulty.EASY -> random.nextDouble(0.0, 2.5)
                AiDifficulty.MEDIUM -> random.nextDouble(0.0, 0.5)
                AiDifficulty.HARD -> 0.0
            }
        }
        return value
    }

    /** Returns public capture sources and the cards the AI believes are exposed. */
    private fun captureSources(
        card: Card,
        observation: GharatObservation,
        publicCollections: Map<Seat, Pile>
    ): List<Pair<CaptureSource, List<Card>>> {
        val result = mutableListOf<Pair<CaptureSource, List<Card>>>()
        if (observation.centerTop?.rank == card.rank) {
            // Only the visible top is known for the center; hidden cards are not assumed.
            result += CaptureSource.Center to listOfNotNull(observation.centerTop)
        }
        val opponents = observation.rules.activeSeats.filter { owner ->
            owner != observation.seat &&
                (observation.rules.allowTeammateCapture ||
                    !observation.rules.areTeammates(observation.seat, owner)) &&
                (observation.collectionTopRuns[owner] ?: 0) < 4 &&
                observation.collectionTops[owner]?.rank == card.rank
        }
        for (owner in opponents) {
            val known = if (difficulty == AiDifficulty.HARD) {
                publicCollections[owner]?.topConsecutiveMatching().orEmpty()
            } else {
                listOfNotNull(observation.collectionTops[owner])
            }
            result += CaptureSource.Collection(owner) to known
        }
        return result
    }

    /**
     * Reconstructs collection piles from public capture events only.
     * The initial and hidden center cards are never inferred.
     */
    private fun reconstructPublicCollections(
        observation: GharatObservation
    ): Map<Seat, Pile> {
        val piles = observation.rules.activeSeats.associateWith { mutableListOf<Card>() }
        for (record in observation.captureHistory) {
            when (record) {
                is CaptureRecord -> {
                    for (capture in record.capture.captures) {
                        val source = capture.source
                        if (source is CaptureSource.Collection) {
                            val pile = piles.getValue(source.owner)
                            repeat(capture.cards.size) { if (pile.isNotEmpty()) pile.removeAt(pile.lastIndex) }
                        }
                    }
                    piles.getValue(record.capture.capturer).addAll(record.capture.collectedCards)
                }
                is PairRecord -> piles.getValue(record.seat).addAll(record.cards)
            }
        }
        return piles.mapValues { Pile(it.value) }
    }

    private fun visibleAndRememberedCards(
        observation: GharatObservation,
        publicCollections: Map<Seat, Pile>
    ): Set<Card> = buildSet {
        addAll(observation.hand)
        observation.centerTop?.let(::add)
        addAll(observation.collectionTops.values.filterNotNull())
        observation.captureHistory.forEach { record ->
            when (record) {
                is CaptureRecord -> {
                    add(record.capture.playedCard)
                    addAll(record.capture.collectedCards)
                }
                is PairRecord -> addAll(record.cards)
            }
        }
        if (difficulty == AiDifficulty.HARD) {
            publicCollections.values.forEach { addAll(it.cards) }
        }
    }

    private fun remainingCopies(
        card: Card,
        observation: GharatObservation,
        seenCards: Set<Card>
    ): Int {
        val seenOfRank = seenCards.count { it.rank == card.rank }
        val ownOfRank = observation.hand.count { it.rank == card.rank }
        return max(0, 4 - max(seenOfRank, ownOfRank))
    }
}