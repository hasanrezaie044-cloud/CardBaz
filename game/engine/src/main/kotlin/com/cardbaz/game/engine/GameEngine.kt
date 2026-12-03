package com.cardbaz.game.engine

import kotlin.random.Random

object GameEngine {

    fun newMatch(
        profile: RulesProfile = RulesProfile(),
        seed: Long,
        dealer: Seat = Seat.SOUTH
    ): Transition {
        val initial = GameState(profile = profile, dealer = dealer)
        return startRound(initial, seed, dealer, emptyList())
    }

    fun reduce(state: GameState, command: GameCommand): Transition = when (command) {
        is GameCommand.StartRound -> startNextRound(state, command)
        is GameCommand.PlaceBid -> placeBid(state, command)
        is GameCommand.Pass -> pass(state, command)
        is GameCommand.SelectTrump -> selectTrump(state, command)
        is GameCommand.DiscardKitty -> discardKitty(state, command)
        is GameCommand.PlayCard -> playCard(state, command)
    }

    fun legalCards(state: GameState, seat: Seat): Set<Card> {
        if (state.phase != Phase.TRICK_PLAY || state.turn != seat) return emptySet()
        val hand = state.hands[seat].orEmpty()
        val leadSuit = state.currentPlays.firstOrNull()?.card?.suit ?: return hand
        val suited = hand.filter { it.suit == leadSuit }.toSet()
        return if (suited.isNotEmpty()) suited else hand
    }

    fun allowedBids(state: GameState, seat: Seat): List<Int> {
        if (state.phase != Phase.BIDDING || state.turn != seat) return emptyList()
        val first = state.currentBid?.let { it.amount + state.profile.bidStep }
            ?: state.profile.minimumBid
        return generateSequence(first) { it + state.profile.bidStep }
            .takeWhile { it <= state.profile.maximumBid }
            .toList()
    }

    fun observation(state: GameState, seat: Seat): PlayerObservation {
        val isBidder = state.currentBid?.seat == seat
        return PlayerObservation(
            seat = seat,
            profile = state.profile,
            hand = state.hands[seat].orEmpty(),
            phase = state.phase,
            dealer = state.dealer,
            turn = state.turn,
            matchScore = state.matchScore,
            bids = state.bids,
            currentBid = state.currentBid,
            trump = state.trump,
            currentPlays = state.currentPlays,
            completedTricks = state.completedTricks,
            legalCards = legalCards(state, seat),
            playerCardCounts = Seat.entries.associateWith { state.hands[it]?.size ?: 0 },
            kittyCardsVisibleToPlayer = if (
                isBidder && state.phase == Phase.KITTY_EXCHANGE
            ) {
                state.kitty
            } else {
                emptySet()
            }
        )
    }

    fun trickWinner(plays: List<TrickPlay>, trump: Suit?): Seat {
        require(plays.isNotEmpty()) { "A trick needs at least one card." }
        val leadSuit = plays.first().card.suit
        val trumpPlays = if (trump == null) emptyList() else plays.filter { it.card.suit == trump }
        val candidates = if (trumpPlays.isNotEmpty()) {
            trumpPlays
        } else {
            plays.filter { it.card.suit == leadSuit }
        }
        return candidates.maxBy { it.card.rank.power }.seat
    }

    private fun startNextRound(state: GameState, command: GameCommand.StartRound): Transition {
        require(state.phase == Phase.ROUND_SCORING) { "A new round can only follow round scoring." }
        val nextDealer = command.dealer ?: if (state.hands.isEmpty()) state.dealer else state.dealer.next()
        return startRound(state, command.seed, nextDealer, emptyList())
    }

    private fun startRound(
        state: GameState,
        seed: Long,
        dealer: Seat,
        priorEvents: List<GameEvent>
    ): Transition {
        val profile = state.profile
        val deck = Suit.entries.flatMap { suit ->
            profile.ranks.map { rank -> Card(rank, suit) }
        }.shuffled(Random(seed))

        var cursor = 0
        val hands = mutableMapOf<Seat, Set<Card>>()
        for (seat in Seat.entries) {
            hands[seat] = deck.subList(cursor, cursor + profile.handSize).toSet()
            cursor += profile.handSize
        }
        val kitty = deck.subList(cursor, cursor + profile.kittySize).toSet()
        check(hands.values.sumOf { it.size } + kitty.size == profile.deckSize)

        val firstBidder = offsetSeat(dealer, profile.openingBidderOffset)
        val events = priorEvents + GameEvent.RoundStarted(dealer, seed)
        val next = state.copy(
            dealer = dealer,
            phase = Phase.BIDDING,
            hands = hands,
            kitty = kitty,
            buried = emptySet(),
            roundSeed = seed,
            turn = firstBidder,
            bids = emptyList(),
            passedSeats = emptySet(),
            consecutivePasses = 0,
            currentBid = null,
            trump = null,
            trickLeader = firstBidder,
            currentPlays = emptyList(),
            completedTricks = emptyList(),
            roundCardPoints = emptyMap(),
            roundScoreDelta = emptyMap(),
            winner = null,
            eventLog = state.eventLog + events
        )
        return Transition(next, events)
    }

    private fun placeBid(state: GameState, command: GameCommand.PlaceBid): Transition {
        require(state.phase == Phase.BIDDING) { "Bidding is not active." }
        require(state.turn == command.seat) { "It is not ${command.seat}'s turn." }
        val profile = state.profile
        val minimum = state.currentBid?.let { it.amount + profile.bidStep } ?: profile.minimumBid
        require(command.amount in minimum..profile.maximumBid) { "Bid is outside the allowed range." }
        require((command.amount - profile.minimumBid) % profile.bidStep == 0) {
            "Bid must follow the configured step."
        }
        val bid = Bid(command.seat, command.amount)
        val events = listOf(GameEvent.BidPlaced(command.seat, command.amount))
        val next = state.copy(
            bids = state.bids + bid,
            currentBid = bid,
            consecutivePasses = 0,
            turn = command.seat.next(),
            eventLog = state.eventLog + events
        )
        return Transition(next, events)
    }

    private fun pass(state: GameState, command: GameCommand.Pass): Transition {
        require(state.phase == Phase.BIDDING) { "Bidding is not active." }
        require(state.turn == command.seat) { "It is not ${command.seat}'s turn." }
        val passedSeats = state.passedSeats + command.seat
        val consecutive = state.consecutivePasses + 1
        val events = mutableListOf<GameEvent>(GameEvent.PlayerPassed(command.seat))

        if (state.currentBid == null && passedSeats.size == Seat.entries.size) {
            events += GameEvent.AllPlayersPassed(state.dealer)
            if (state.profile.allPassRedeal) {
                val nextDealer = state.dealer.next()
                return startRound(
                    state.copy(dealer = nextDealer),
                    state.roundSeed + 1,
                    nextDealer,
                    events
                )
            }
            val next = state.copy(
                phase = Phase.ROUND_SCORING,
                passedSeats = passedSeats,
                consecutivePasses = consecutive,
                eventLog = state.eventLog + events
            )
            return Transition(next, events)
        }

        val bid = state.currentBid
        if (bid != null && consecutive >= state.profile.passesToEndBidding) {
            events += GameEvent.BiddingFinished(bid.seat, bid.amount)
            val next = state.copy(
                phase = Phase.TRUMP_SELECTION,
                turn = bid.seat,
                passedSeats = passedSeats,
                consecutivePasses = consecutive,
                eventLog = state.eventLog + events
            )
            return Transition(next, events)
        }

        val next = state.copy(
            turn = command.seat.next(),
            passedSeats = passedSeats,
            consecutivePasses = consecutive,
            eventLog = state.eventLog + events
        )
        return Transition(next, events)
    }

    private fun selectTrump(state: GameState, command: GameCommand.SelectTrump): Transition {
        require(state.phase == Phase.TRUMP_SELECTION) { "Trump selection is not active." }
        val bid = requireNotNull(state.currentBid) { "There is no winning bid." }
        require(command.seat == bid.seat) { "Only the winning bidder can select trump." }
        val bidderHand = state.hands.getValue(command.seat)
        val events = listOf(GameEvent.TrumpSelected(command.seat, command.suit))
        val next = state.copy(
            phase = Phase.KITTY_EXCHANGE,
            trump = command.suit,
            turn = command.seat,
            hands = state.hands + (command.seat to (bidderHand + state.kitty)),
            eventLog = state.eventLog + events
        )
        return Transition(next, events)
    }

    private fun discardKitty(state: GameState, command: GameCommand.DiscardKitty): Transition {
        require(state.phase == Phase.KITTY_EXCHANGE) { "Kitty exchange is not active." }
        val bid = requireNotNull(state.currentBid) { "There is no winning bid." }
        require(command.seat == bid.seat) { "Only the winning bidder can exchange the kitty." }
        require(command.cards.size == state.profile.kittySize) { "Exactly ${state.profile.kittySize} cards are required." }
        val hand = state.hands.getValue(command.seat)
        require(hand.containsAll(command.cards)) { "Discarded cards must belong to the bidder." }
        val remaining = hand - command.cards
        require(remaining.size == state.profile.handSize) { "The bidder must return to the configured hand size." }
        val leader = when (state.profile.openingLead) {
            OpeningLead.BIDDER -> command.seat
            OpeningLead.DEALER_LEFT -> offsetSeat(state.dealer, state.profile.openingBidderOffset)
        }
        val events = listOf(GameEvent.KittyExchanged(command.seat, command.cards.size))
        val next = state.copy(
            phase = Phase.TRICK_PLAY,
            hands = state.hands + (command.seat to remaining),
            buried = command.cards,
            turn = leader,
            trickLeader = leader,
            currentPlays = emptyList(),
            eventLog = state.eventLog + events
        )
        return Transition(next, events)
    }

    private fun playCard(state: GameState, command: GameCommand.PlayCard): Transition {
        require(state.phase == Phase.TRICK_PLAY) { "Trick play is not active." }
        require(state.turn == command.seat) { "It is not ${command.seat}'s turn." }
        val hand = state.hands.getValue(command.seat)
        require(command.card in hand) { "The selected card is not in the player's hand." }
        val leadSuit = state.currentPlays.firstOrNull()?.card?.suit
        if (leadSuit != null) {
            val hasLead = hand.any { it.suit == leadSuit }
            require(!hasLead || command.card.suit == leadSuit) { "The player must follow the lead suit." }
        }

        val plays = state.currentPlays + TrickPlay(command.seat, command.card)
        val events = mutableListOf<GameEvent>(GameEvent.CardPlayed(command.seat, command.card))
        val hands = state.hands + (command.seat to (hand - command.card))

        if (plays.size < Seat.entries.size) {
            val next = state.copy(
                hands = hands,
                currentPlays = plays,
                turn = command.seat.next(),
                eventLog = state.eventLog + events
            )
            return Transition(next, events)
        }

        val winner = trickWinner(plays, state.trump)
        val points = plays.sumOf { state.profile.cardPoints.getValue(it.card.rank) }
        val completed = CompletedTrick(plays, winner, points)
        val completedTricks = state.completedTricks + completed
        events += GameEvent.TrickCompleted(winner, points)

        val trickState = state.copy(
            hands = hands,
            currentPlays = emptyList(),
            completedTricks = completedTricks,
            trickLeader = winner,
            turn = winner
        )
        if (completedTricks.size == state.profile.handSize) {
            return scoreRound(trickState, events)
        }

        val next = trickState.copy(eventLog = state.eventLog + events)
        return Transition(next, events)
    }

    private fun scoreRound(state: GameState, priorEvents: List<GameEvent>): Transition {
        val profile = state.profile
        val bid = requireNotNull(state.currentBid)
        val bidderTeam = bid.seat.team()
        val defenderTeam = bidderTeam.other()

        val trickPoints = Team.entries.associateWith { team ->
            state.completedTricks.filter { it.winner.team() == team }.sumOf { it.points }
        }
        // The original kitty is mixed into the bidder's hand. Only the final
        // kitty (the four buried discards) is scored separately.
        val finalKittyPoints = state.buried.sumOf { profile.cardPoints.getValue(it.rank) }
        val bidderCardPoints = trickPoints.getValue(bidderTeam) +
            (if (profile.finalKittyPointsToDefenders) 0 else finalKittyPoints)
        val defenderCardPoints = trickPoints.getValue(defenderTeam) +
            (if (profile.finalKittyPointsToDefenders) finalKittyPoints else 0)

        val success = when (profile.contractSuccess) {
            ContractSuccess.AT_LEAST_BID -> bidderCardPoints >= bid.amount
            ContractSuccess.MORE_THAN_BID -> bidderCardPoints > bid.amount
        }
        val bidderDelta = when (profile.contractScoring) {
            ContractScoring.CARD_POINTS_OR_NEGATIVE_BID -> if (success) bidderCardPoints else -bid.amount
            ContractScoring.BID_OR_NEGATIVE_BID -> if (success) bid.amount else -bid.amount
        }
        val scoreDelta = mapOf(
            bidderTeam to bidderDelta,
            defenderTeam to defenderCardPoints
        )
        // Kotlin's Map.plus replaces values; match scores must be added numerically.
        val matchScore = Team.entries.associateWith { team ->
            state.matchScore.getValue(team) + (scoreDelta[team] ?: 0)
        }
        val winner = determineWinner(matchScore, profile, bidderTeam)
        val phase = if (winner == null) Phase.ROUND_SCORING else Phase.MATCH_FINISHED
        val events = priorEvents + buildList {
            add(
                GameEvent.RoundCompleted(
                    cardPoints = mapOf(
                        bidderTeam to bidderCardPoints,
                        defenderTeam to defenderCardPoints
                    ),
                    scoreDelta = scoreDelta,
                    matchScore = matchScore
                )
            )
            if (winner != null) add(GameEvent.MatchFinished(winner))
        }
        val next = state.copy(
            phase = phase,
            matchScore = matchScore,
            roundCardPoints = mapOf(
                bidderTeam to bidderCardPoints,
                defenderTeam to defenderCardPoints
            ),
            roundScoreDelta = scoreDelta,
            winner = winner,
            eventLog = state.eventLog + events
        )
        return Transition(next, events)
    }

    private fun determineWinner(score: Map<Team, Int>, profile: RulesProfile, bidder: Team): Team? {
        val northSouth = score.getValue(Team.NORTH_SOUTH)
        val eastWest = score.getValue(Team.EAST_WEST)
        val northWon = northSouth >= profile.targetScore
        val eastWon = eastWest >= profile.targetScore
        val northEliminated = northSouth <= profile.eliminationScore
        val eastEliminated = eastWest <= profile.eliminationScore
        return when {
            // Reaching the negative limit loses the match; it is not a victory.
            northEliminated && eastEliminated -> when {
                northSouth == eastWest -> bidder.other()
                northSouth > eastWest -> Team.NORTH_SOUTH
                else -> Team.EAST_WEST
            }
            northEliminated -> Team.EAST_WEST
            eastEliminated -> Team.NORTH_SOUTH
            northWon && eastWon -> when {
                northSouth == eastWest -> bidder
                northSouth > eastWest -> Team.NORTH_SOUTH
                else -> Team.EAST_WEST
            }
            northWon -> Team.NORTH_SOUTH
            eastWon -> Team.EAST_WEST
            else -> null
        }
    }

    private fun offsetSeat(seat: Seat, offset: Int): Seat {
        var result = seat
        repeat(offset) { result = result.next() }
        return result
    }
}