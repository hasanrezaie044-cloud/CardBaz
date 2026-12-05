package com.cardbaz.game.engine

import kotlin.random.Random

object GameEngine {

    fun newMatch(rules: GharatRules = GharatRules(), seed: Long): Transition {
        val active = rules.activeSeats
        val dealer = active[Random(seed xor 0x44EEL).nextInt(active.size)]
        val firstPlayer = rules.nextSeat(dealer)
        val deck = standardDeck().shuffled(Random(seed))
        val center = Pile(deck.take(rules.initialCenterCards))
        val remaining = deck.drop(rules.initialCenterCards)
        val (hands, stock) = deal(remaining, active, rules.handSize, firstPlayer)
        val state = GharatState(
            rules = rules,
            phase = Phase.PLAYER_TURN,
            round = 1,
            dealer = dealer,
            firstPlayer = firstPlayer,
            turn = firstPlayer,
            stock = stock,
            center = center,
            hands = hands,
            collections = active.associateWith { Pile() },
            roundPoints = emptyMap(),
            matchPoints = active.associateWith { 0 },
            winner = null,
            captureHistory = emptyList()
        )
        val events = listOf(
            GharatEvent.RoundStarted(1, dealer, firstPlayer, center.top),
            GharatEvent.CardsDealt(active.associateWith { rules.handSize })
        )
        return Transition(state, events)
    }

    fun reduce(state: GharatState, command: GharatCommand): Transition = when (command) {
        is GharatCommand.PlayCard -> playCard(state, command)
        is GharatCommand.PlaceGroup -> placeGroup(state, command)
        is GharatCommand.EndTurn -> endTurn(state, command)
        is GharatCommand.StartNextRound -> startNextRound(state, command.seed)
    }

    fun observation(state: GharatState, seat: Seat): GharatObservation {
        require(seat in state.activeSeats) { "$seat is not active in this game." }
        return GharatObservation(
            seat = seat,
            rules = state.rules,
            phase = state.phase,
            round = state.round,
            dealer = state.dealer,
            firstPlayer = state.firstPlayer,
            turn = state.turn,
            hand = state.hands[seat].orEmpty(),
            handCounts = state.activeSeats.associateWith { state.hands[it]?.size ?: 0 },
            stockCount = state.stock.size,
            centerTop = state.center.top,
            centerCount = state.center.size,
            collectionTops = state.activeSeats.associateWith { state.collections[it]?.top },
            collectionCounts = state.activeSeats.associateWith { state.collections[it]?.size ?: 0 },
            roundPoints = state.roundPoints,
            matchPoints = state.matchPoints,
            captureHistory = state.captureHistory,
            collectionTopRuns = state.activeSeats.associateWith { seat ->
                state.collections[seat]?.topConsecutiveMatching()?.size ?: 0
            },
            firstHandJackAvailable = state.round == 1 && state.firstHandJackAvailable
        )
    }

    fun legalCards(state: GharatState, seat: Seat): List<Card> =
        if (state.phase == Phase.PLAYER_TURN && state.turn == seat) {
            state.hands[seat].orEmpty()
        } else {
            emptyList()
        }

    private fun playCard(state: GharatState, command: GharatCommand.PlayCard): Transition {
        require(state.phase == Phase.PLAYER_TURN) { "The round is not accepting card plays." }
        require(state.turn == command.seat) { "It is not ${command.seat}'s turn." }
        val hand = state.hands.getValue(command.seat)
        require(command.card in hand) { "The selected card is not in the player's hand." }

        val remainingHand = hand - command.card
        val jackSweep = state.round == 1 && state.firstHandJackAvailable &&
            command.card.rank == Rank.JACK &&
            !state.center.isEmpty
        val centerMatches = state.center.top?.rank == command.card.rank
        val captureCenter = jackSweep || centerMatches
        val captureOrder = otherSeatsInTurnOrder(state, command.seat)
        val matchingCollections = captureOrder.filter { owner ->
            state.rules.canCaptureCollection(command.seat, owner) &&
                state.collections[owner]?.isTopGroupProtected != true &&
                state.collections[owner]?.top?.rank == command.card.rank
        }

        val events = mutableListOf<GharatEvent>(
            GharatEvent.CardPlayed(command.seat, command.card)
        )
        var center = state.center
        var collections = state.collections
        var history = state.captureHistory

        if (!captureCenter && matchingCollections.isEmpty()) {
            center = Pile(center.cards + command.card)
            events += GharatEvent.CardPlacedOnTable(command.seat, command.card)
        } else {
            val captures = mutableListOf<CapturedCards>()
            if (captureCenter) {
                val cards = if (jackSweep) center.cards else center.topConsecutiveMatching()
                center = if (jackSweep) Pile() else center.removeTopConsecutiveMatching()
                captures += CapturedCards(CaptureSource.Center, cards)
            }
            for (owner in matchingCollections) {
                val pile = collections.getValue(owner)
                captures += CapturedCards(
                    CaptureSource.Collection(owner),
                    pile.topConsecutiveMatching()
                )
                collections = collections + (owner to pile.removeTopConsecutiveMatching())
            }
            val capturedCards = captures.flatMap { it.cards }
            val block = if (state.rules.playedCardOnTop) {
                capturedCards + command.card
            } else {
                listOf(command.card) + capturedCards
            }
            val ownPile = collections.getValue(command.seat)
            collections = collections + (
                command.seat to Pile(ownPile.cards + block)
                )
            val publicCapture = PublicCapture(
                capturer = command.seat,
                playedCard = command.card,
                captures = captures,
                collectedCards = block,
                jackSweep = jackSweep
            )
            history = history + CaptureRecord(publicCapture)
            events += GharatEvent.CardsCaptured(publicCapture)
            events += protectionEvents(state.collections, collections)
        }

        val afterPlay = state.copy(
            center = center,
            hands = state.hands + (command.seat to remainingHand),
            collections = collections,
            captureHistory = history
        )
        val captured = captureCenter || matchingCollections.isNotEmpty()
        return advanceAfterPlay(afterPlay, events, keepTurn = captured)
    }

    private fun placeGroup(state: GharatState, command: GharatCommand.PlaceGroup): Transition {
        require(state.phase == Phase.PLAYER_TURN) { "The round is not accepting card plays." }
        require(state.turn == command.seat) { "It is not ${command.seat}'s turn." }
        val cards = command.cards
        require(cards.size in 1..4) { "A group needs one to four cards." }
        require(cards.distinct().size == cards.size) { "Group cards must be distinct." }
        require(cards.distinctBy { it.rank }.size == 1) { "A group must share one rank." }
        val hand = state.hands.getValue(command.seat)
        require(cards.all { it in hand }) { "Every group card must be in the player's hand." }

        val ownPile = state.collections.getValue(command.seat)
        if (cards.size == 1) {
            require(ownPile.top?.rank == cards.first().rank) {
                "A single card can only extend a matching top of the own collection."
            }
        }
        val rank = cards.first().rank
        var center = state.center
        val swept = if (center.top?.rank == rank) {
            val taken = center.topConsecutiveMatching()
            center = center.removeTopConsecutiveMatching()
            taken
        } else {
            emptyList()
        }
        val newPile = Pile(ownPile.cards + cards + swept)
        val collections = state.collections + (command.seat to newPile)
        val events = mutableListOf<GharatEvent>(GharatEvent.PairPlaced(command.seat, cards))
        if (swept.isNotEmpty()) {
            val capture = PublicCapture(
                capturer = command.seat,
                playedCard = cards.first(),
                collectedCards = cards + swept,
                captures = listOf(CapturedCards(CaptureSource.Center, swept))
            )
            events += GharatEvent.CardsCaptured(capture)
        }
        events += protectionEvents(state.collections, collections)
        var remaining = hand
        cards.forEach { remaining = remaining - it }
        val history = state.captureHistory + PairRecord(command.seat, cards) +
            if (swept.isNotEmpty()) {
                listOf(
                    CaptureRecord(
                        PublicCapture(
                            capturer = command.seat,
                            playedCard = cards.first(),
                            collectedCards = cards + swept,
                            captures = listOf(CapturedCards(CaptureSource.Center, swept))
                        )
                    )
                )
            } else {
                emptyList()
            }
        val afterPlay = state.copy(
            hands = state.hands + (command.seat to remaining),
            center = center,
            collections = collections,
            captureHistory = history
        )
        // Placing into the own collection scores, so the player keeps the turn.
        return advanceAfterPlay(afterPlay, events, keepTurn = true)
    }

    private fun endTurn(state: GharatState, command: GharatCommand.EndTurn): Transition {
        require(state.phase == Phase.PLAYER_TURN) { "The round is not accepting card plays." }
        require(state.turn == command.seat) { "It is not ${command.seat}'s turn." }
        require(state.extraTurn) { "The turn can only be passed after scoring." }
        val events = mutableListOf<GharatEvent>(GharatEvent.TurnPassed(command.seat))
        return advanceAfterPlay(state, events, keepTurn = false)
    }

    /** Emits GroupProtected for piles whose top group became a locked four. */
    private fun protectionEvents(
        before: Map<Seat, Pile>,
        after: Map<Seat, Pile>
    ): List<GharatEvent> = after.keys.mapNotNull { seat ->
        val pile = after.getValue(seat)
        val was = before[seat]?.isTopGroupProtected == true
        if (!was && pile.isTopGroupProtected) {
            GharatEvent.GroupProtected(seat, pile.cards.last().rank)
        } else {
            null
        }
    }

    /**
     * A capturing player keeps the turn (extra turn) until a play lands a card
     * on the center; seats without cards are skipped until the next redeal.
     */
    private fun nextTurnSeat(state: GharatState, keepTurn: Boolean): Seat {
        if (keepTurn && state.hands[state.turn]?.isNotEmpty() == true) return state.turn
        var candidate = state.rules.nextSeat(state.turn)
        repeat(state.activeSeats.size) {
            if (state.hands[candidate]?.isNotEmpty() == true) return candidate
            candidate = state.rules.nextSeat(candidate)
        }
        return state.turn
    }

    private fun advanceAfterPlay(
        state: GharatState,
        priorEvents: MutableList<GharatEvent>,
        keepTurn: Boolean
    ): Transition {
        val base = state.copy(extraTurn = false)
        val allHandsEmpty = base.activeSeats.all { base.hands[it].isNullOrEmpty() }
        if (!allHandsEmpty) {
            val next = nextTurnSeat(base, keepTurn)
            return Transition(
                base.copy(turn = next, extraTurn = keepTurn && next == base.turn),
                priorEvents
            )
        }

        if (state.stock.isNotEmpty()) {
            val batchSize = state.activeSeats.size * state.rules.handSize
            require(state.stock.size >= batchSize) {
                "The remaining stock cannot complete another equal deal."
            }
            val (hands, stock) = deal(
                base.stock,
                base.activeSeats,
                base.rules.handSize,
                base.firstPlayer
            )
            val events = priorEvents + GharatEvent.CardsDealt(
                base.activeSeats.associateWith { base.rules.handSize }
            )
            // This is the boundary after the initial dealt hand. The Jack sweep
            // never returns for later hand batches or future scored rounds.
            val redealt = base.copy(
                hands = hands,
                stock = stock,
                firstHandJackAvailable = false
            )
            return Transition(
                redealt.copy(turn = nextTurnSeat(redealt, keepTurn)),
                events
            )
        }

        return scoreRound(base.copy(firstHandJackAvailable = false), priorEvents)
    }

    private fun scoreRound(
        state: GharatState,
        priorEvents: MutableList<GharatEvent>
    ): Transition {
        val roundPoints = state.activeSeats.associateWith { seat ->
            state.collections.getValue(seat).cards.sumOf { card ->
                state.rules.cardPoints.getValue(card.rank)
            }
        }
        val scoreDelta = if (state.rules.teamMode) {
            val teamPoints = Team.entries.associateWith { team ->
                state.activeSeats
                    .filter { state.rules.teamOf(it) == team }
                    .sumOf { roundPoints.getValue(it) }
            }
            state.activeSeats.associateWith { seat ->
                teamPoints.getValue(state.rules.teamOf(seat))
            }
        } else {
            roundPoints
        }
        val matchPoints = state.activeSeats.associateWith { seat ->
            state.matchPoints.getValue(seat) + scoreDelta.getValue(seat)
        }
        val winners = determineWinners(matchPoints, state.rules)
        val phase = if (winners == null) Phase.ROUND_OVER else Phase.MATCH_OVER
        val events = priorEvents + buildList {
            add(GharatEvent.RoundScored(roundPoints, matchPoints))
            if (winners != null) add(GharatEvent.MatchFinished(winners))
        }
        return Transition(
            state.copy(
                phase = phase,
                roundPoints = roundPoints,
                matchPoints = matchPoints,
                winner = winners,
                turn = state.turn
            ),
            events
        )
    }

    private fun determineWinners(scores: Map<Seat, Int>, rules: GharatRules): Set<Seat>? {
        val competitors: List<Set<Seat>> = if (rules.teamMode) {
            Team.entries.map { team ->
                rules.activeSeats.filter { rules.teamOf(it) == team }.toSet()
            }
        } else {
            rules.activeSeats.map { setOf(it) }
        }
        val totals = competitors.associateWith { seats -> scores.getValue(seats.first()) }
        val highest = totals.values.maxOrNull() ?: return null
        val leaders = totals.filterValues { it == highest }
        if (highest < rules.targetScore || leaders.size != 1) return null
        return leaders.keys.first()
    }

    private fun startNextRound(state: GharatState, seed: Long): Transition {
        require(state.phase == Phase.ROUND_OVER) { "The next round can only follow scoring." }
        val dealer = state.rules.nextSeat(state.dealer)
        val firstPlayer = state.rules.nextSeat(dealer)
        val deck = standardDeck().shuffled(Random(seed))
        val center = Pile(deck.take(state.rules.initialCenterCards))
        val (hands, stock) = deal(
            deck.drop(state.rules.initialCenterCards),
            state.activeSeats,
            state.rules.handSize,
            firstPlayer
        )
        val next = state.copy(
            phase = Phase.PLAYER_TURN,
            round = state.round + 1,
            dealer = dealer,
            firstPlayer = firstPlayer,
            turn = firstPlayer,
            stock = stock,
            center = center,
            hands = hands,
            collections = state.activeSeats.associateWith { Pile() },
            roundPoints = emptyMap(),
            winner = null,
            captureHistory = emptyList(),
            firstHandJackAvailable = false
        )
        val events = listOf(
            GharatEvent.RoundStarted(next.round, dealer, firstPlayer, center.top),
            GharatEvent.CardsDealt(state.activeSeats.associateWith { state.rules.handSize })
        )
        return Transition(next, events)
    }

    private fun deal(
        deck: List<Card>,
        seats: List<Seat>,
        handSize: Int,
        firstPlayer: Seat
    ): Pair<Map<Seat, List<Card>>, List<Card>> {
        val firstIndex = seats.indexOf(firstPlayer).coerceAtLeast(0)
        val order = seats.drop(firstIndex) + seats.take(firstIndex)
        val hands = seats.associateWith { mutableListOf<Card>() }.toMutableMap()
        var cursor = 0
        repeat(handSize) {
            for (seat in order) {
                hands.getValue(seat).add(deck[cursor])
                cursor++
            }
        }
        return hands.mapValues { it.value.toList() } to deck.drop(cursor)
    }

    private fun otherSeatsInTurnOrder(state: GharatState, seat: Seat): List<Seat> =
        generateSequence(state.rules.nextSeat(seat)) { state.rules.nextSeat(it) }
            .take(state.activeSeats.size - 1)
            .toList()
}