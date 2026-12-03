package com.cardbaz.app.game

import android.content.Context
import com.cardbaz.game.ai.AiDifficulty
import com.cardbaz.game.engine.Bid
import com.cardbaz.game.engine.Card
import com.cardbaz.game.engine.CompletedTrick
import com.cardbaz.game.engine.ContractScoring
import com.cardbaz.game.engine.ContractSuccess
import com.cardbaz.game.engine.GameState
import com.cardbaz.game.engine.OpeningLead
import com.cardbaz.game.engine.Phase
import com.cardbaz.game.engine.Rank
import com.cardbaz.game.engine.RulesProfile
import com.cardbaz.game.engine.Seat
import com.cardbaz.game.engine.Suit
import com.cardbaz.game.engine.Team
import com.cardbaz.game.engine.TrickPlay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedOfflineMatch(
    val difficulty: AiDifficulty,
    val state: GameState
)

/**
 * Local, app-private save for offline games. This is deliberately independent
 * from any online protocol; the future online server will remain authoritative.
 */
class OfflineMatchStore(context: Context) {
    private val file = File(context.filesDir, "offline_match_v1.json")
    private val temporary = File(context.filesDir, "offline_match_v1.tmp")

    @Synchronized
    fun load(): SavedOfflineMatch? {
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText())
            require(root.optInt("version") == SAVE_VERSION)
            val difficulty = AiDifficulty.valueOf(root.getString("difficulty"))
            val state = readGameState(root.getJSONObject("state"))
            SavedOfflineMatch(difficulty, state)
        }.getOrElse {
            // A damaged save must never prevent the app from opening.
            file.delete()
            null
        }
    }

    @Synchronized
    fun save(difficulty: AiDifficulty, state: GameState) {
        val root = JSONObject()
            .put("version", SAVE_VERSION)
            .put("difficulty", difficulty.name)
            .put("state", writeGameState(state))
        temporary.writeText(root.toString())
        if (!temporary.renameTo(file)) {
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        }
    }

    @Synchronized
    fun clear() {
        temporary.delete()
        file.delete()
    }

    private fun writeGameState(state: GameState): JSONObject = JSONObject().apply {
        put("profile", writeProfile(state.profile))
        put("matchScore", writeTeamMap(state.matchScore))
        put("dealer", state.dealer.name)
        put("phase", state.phase.name)
        put("hands", JSONObject().apply { state.hands.forEach { (seat, cards) -> put(seat.name, cards.cardsToJson()) } })
        put("kitty", state.kitty.cardsToJson())
        put("buried", state.buried.cardsToJson())
        put("roundSeed", state.roundSeed)
        put("turn", state.turn.name)
        put("bids", JSONArray().apply {
            state.bids.forEach { put(JSONObject().put("seat", it.seat.name).put("amount", it.amount)) }
        })
        put("passedSeats", JSONArray().apply { state.passedSeats.forEach { put(it.name) } })
        put("consecutivePasses", state.consecutivePasses)
        put("currentBid", state.currentBid?.let { JSONObject().put("seat", it.seat.name).put("amount", it.amount) })
        put("trump", state.trump?.name)
        put("trickLeader", state.trickLeader.name)
        put("currentPlays", state.currentPlays.trickPlaysToJson())
        put("completedTricks", JSONArray().apply { state.completedTricks.forEach { put(writeTrick(it)) } })
        put("roundCardPoints", writeTeamMap(state.roundCardPoints))
        put("roundScoreDelta", writeTeamMap(state.roundScoreDelta))
        put("winner", state.winner?.name)
    }

    private fun readGameState(json: JSONObject): GameState {
        val profile = readProfile(json.getJSONObject("profile"))
        return GameState(
            profile = profile,
            matchScore = readTeamMap(json.optJSONObject("matchScore")),
            dealer = Seat.valueOf(json.getString("dealer")),
            phase = Phase.valueOf(json.getString("phase")),
            hands = readHands(json.getJSONObject("hands")),
            kitty = json.getJSONArray("kitty").toCards(),
            buried = json.getJSONArray("buried").toCards(),
            roundSeed = json.getLong("roundSeed"),
            turn = Seat.valueOf(json.getString("turn")),
            bids = json.optJSONArray("bids").toBids(),
            passedSeats = json.optJSONArray("passedSeats").toSeats(),
            consecutivePasses = json.optInt("consecutivePasses"),
            currentBid = json.optJSONObject("currentBid")?.let(::readBid),
            trump = json.optString("trump").takeIf { it.isNotBlank() && it != "null" }?.let(Suit::valueOf),
            trickLeader = Seat.valueOf(json.getString("trickLeader")),
            currentPlays = json.optJSONArray("currentPlays").toTrickPlays(),
            completedTricks = json.optJSONArray("completedTricks").toCompletedTricks(),
            roundCardPoints = readTeamMap(json.optJSONObject("roundCardPoints")),
            roundScoreDelta = readTeamMap(json.optJSONObject("roundScoreDelta")),
            winner = json.optString("winner").takeIf { it.isNotBlank() && it != "null" }?.let(Team::valueOf)
        )
    }

    private fun writeProfile(profile: RulesProfile): JSONObject = JSONObject().apply {
        put("name", profile.name)
        put("ranks", JSONArray().apply { profile.ranks.forEach { put(it.name) } })
        put("kittySize", profile.kittySize)
        put("minimumBid", profile.minimumBid)
        put("bidStep", profile.bidStep)
        put("maximumBid", profile.maximumBid)
        put("targetScore", profile.targetScore)
        put("eliminationScore", profile.eliminationScore)
        put("cardPoints", JSONObject().apply {
            profile.cardPoints.forEach { (rank, points) -> put(rank.name, points) }
        })
        put("finalKittyPointsToDefenders", profile.finalKittyPointsToDefenders)
        put("openingBidderOffset", profile.openingBidderOffset)
        put("openingLead", profile.openingLead.name)
        put("allPassRedeal", profile.allPassRedeal)
        put("contractScoring", profile.contractScoring.name)
        put("contractSuccess", profile.contractSuccess.name)
        put("passesToEndBidding", profile.passesToEndBidding)
    }

    private fun readProfile(json: JSONObject): RulesProfile {
        val ranks = json.getJSONArray("ranks").let { array ->
            List(array.length()) { Rank.valueOf(array.getString(it)) }
        }
        val pointsJson = json.getJSONObject("cardPoints")
        val cardPoints = ranks.associateWith { rank -> pointsJson.optInt(rank.name, rank.defaultPoints) }
        return RulesProfile(
            name = json.getString("name"),
            ranks = ranks,
            kittySize = json.getInt("kittySize"),
            minimumBid = json.getInt("minimumBid"),
            bidStep = json.getInt("bidStep"),
            maximumBid = json.getInt("maximumBid"),
            targetScore = json.getInt("targetScore"),
            eliminationScore = json.getInt("eliminationScore"),
            cardPoints = cardPoints,
            finalKittyPointsToDefenders = json.getBoolean("finalKittyPointsToDefenders"),
            openingBidderOffset = json.getInt("openingBidderOffset"),
            openingLead = OpeningLead.valueOf(json.getString("openingLead")),
            allPassRedeal = json.getBoolean("allPassRedeal"),
            contractScoring = ContractScoring.valueOf(json.getString("contractScoring")),
            contractSuccess = json.optString("contractSuccess")
                .takeIf { it.isNotBlank() }
                ?.let(ContractSuccess::valueOf)
                ?: ContractSuccess.AT_LEAST_BID,
            passesToEndBidding = json.optInt("passesToEndBidding", 3)
        )
    }

    private fun writeTrick(trick: CompletedTrick): JSONObject = JSONObject()
        .put("plays", trick.plays.trickPlaysToJson())
        .put("winner", trick.winner.name)
        .put("points", trick.points)

    private fun writeTeamMap(values: Map<Team, Int>): JSONObject = JSONObject().apply {
        values.forEach { (team, value) -> put(team.name, value) }
    }

    private fun readTeamMap(json: JSONObject?): Map<Team, Int> =
        Team.entries.associateWith { team -> json?.optInt(team.name, 0) ?: 0 }

    private fun readHands(json: JSONObject): Map<Seat, Set<Card>> =
        Seat.entries.associateWith { seat -> json.optJSONArray(seat.name).toCards() }

    private fun Collection<Card>.cardsToJson(): JSONArray = JSONArray().also { array ->
        forEach { array.put(it.rank.name).put(it.suit.name) }
    }

    private fun Collection<TrickPlay>.trickPlaysToJson(): JSONArray = JSONArray().also { array ->
        forEach { play ->
            array.put(JSONObject().put("seat", play.seat.name).put("card", JSONObject().put("rank", play.card.rank.name).put("suit", play.card.suit.name)))
        }
    }

    private fun JSONArray?.toCards(): Set<Card> {
        if (this == null) return emptySet()
        return buildSet {
            var index = 0
            while (index + 1 < length()) {
                add(Card(Rank.valueOf(getString(index)), Suit.valueOf(getString(index + 1))))
                index += 2
            }
        }
    }

    private fun JSONArray?.toTrickPlays(): List<TrickPlay> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            val item = getJSONObject(index)
            val card = item.getJSONObject("card")
            TrickPlay(
                seat = Seat.valueOf(item.getString("seat")),
                card = Card(Rank.valueOf(card.getString("rank")), Suit.valueOf(card.getString("suit")))
            )
        }
    }

    private fun JSONArray?.toBids(): List<Bid> {
        if (this == null) return emptyList()
        return List(length()) { index -> readBid(getJSONObject(index)) }
    }

    private fun readBid(json: JSONObject) = Bid(
        seat = Seat.valueOf(json.getString("seat")),
        amount = json.getInt("amount")
    )

    private fun JSONArray?.toSeats(): Set<Seat> {
        if (this == null) return emptySet()
        return buildSet { repeat(length()) { add(Seat.valueOf(getString(it))) } }
    }

    private fun JSONArray?.toCompletedTricks(): List<CompletedTrick> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            val item = getJSONObject(index)
            CompletedTrick(
                plays = item.getJSONArray("plays").toTrickPlays(),
                winner = Seat.valueOf(item.getString("winner")),
                points = item.getInt("points")
            )
        }
    }

    private companion object {
        const val SAVE_VERSION = 1
    }
}
