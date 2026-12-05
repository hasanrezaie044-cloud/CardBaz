package com.cardbaz.app.game

import android.content.Context
import com.cardbaz.game.ai.AiDifficulty
import com.cardbaz.game.engine.CaptureRecord
import com.cardbaz.game.engine.CapturedCards
import com.cardbaz.game.engine.CaptureSource
import com.cardbaz.game.engine.Card
import com.cardbaz.game.engine.GharatRules
import com.cardbaz.game.engine.GharatState
import com.cardbaz.game.engine.Phase
import com.cardbaz.game.engine.PairRecord
import com.cardbaz.game.engine.Pile
import com.cardbaz.game.engine.PublicCapture
import com.cardbaz.game.engine.PublicRecord
import com.cardbaz.game.engine.Rank
import com.cardbaz.game.engine.Seat
import com.cardbaz.game.engine.Suit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SavedGharatMatch(
    val rules: GharatRules,
    val difficulty: AiDifficulty,
    val state: GharatState,
    val humanSeats: Set<Seat> = setOf(Seat.SOUTH)
)

/** App-private, versioned save. The legacy 200/trump save is never loaded. */
class GharatStore(context: Context) {
    private val file = File(context.filesDir, "gharat_match_v2.json")
    private val temporary = File(context.filesDir, "gharat_match_v2.tmp")

    @Synchronized
    fun load(): SavedGharatMatch? {
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText())
            require(root.optInt("version") == SAVE_VERSION)
            val rules = readRules(root.getJSONObject("rules"))
            SavedGharatMatch(
                rules = rules,
                difficulty = AiDifficulty.valueOf(root.getString("difficulty")),
                state = readState(root.getJSONObject("state"), rules),
                humanSeats = Seat.entries
                    .filter { root.optInt("humans", 1) and (1 shl it.ordinal) != 0 }
                    .toSet()
                    .ifEmpty { setOf(Seat.SOUTH) }
            )
        }.getOrElse {
            file.delete()
            null
        }
    }

    @Synchronized
    fun save(
        rules: GharatRules,
        difficulty: AiDifficulty,
        state: GharatState,
        humanSeats: Set<Seat>
    ) {
        val root = JSONObject()
            .put("version", SAVE_VERSION)
            .put("difficulty", difficulty.name)
            .put("humans", humanSeats.sumOf { seat -> 1 shl seat.ordinal })
            .put("rules", writeRules(rules))
            .put("state", writeState(state))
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

    private fun writeRules(rules: GharatRules): JSONObject = JSONObject().apply {
        put("playerCount", rules.playerCount)
        put("teamMode", rules.teamMode)
        put("targetScore", rules.targetScore)
        put("handSize", rules.handSize)
        put("initialCenterCards", rules.initialCenterCards)
        put("playedCardOnTop", rules.playedCardOnTop)
        put("allowTeammateCapture", rules.allowTeammateCapture)
        put("cardPoints", JSONObject().apply {
            rules.cardPoints.forEach { (rank, points) -> put(rank.name, points) }
        })
    }

    private fun readRules(json: JSONObject): GharatRules {
        val pointsJson = json.getJSONObject("cardPoints")
        return GharatRules(
            playerCount = json.getInt("playerCount"),
            teamMode = json.getBoolean("teamMode"),
            targetScore = json.getInt("targetScore"),
            handSize = json.getInt("handSize"),
            initialCenterCards = json.getInt("initialCenterCards"),
            playedCardOnTop = json.getBoolean("playedCardOnTop"),
            allowTeammateCapture = json.getBoolean("allowTeammateCapture"),
            cardPoints = Rank.entries.associateWith { rank ->
                pointsJson.optInt(rank.name, rank.points)
            }
        )
    }

    private fun writeState(state: GharatState): JSONObject = JSONObject().apply {
        put("phase", state.phase.name)
        put("round", state.round)
        put("dealer", state.dealer.name)
        put("firstPlayer", state.firstPlayer.name)
        put("turn", state.turn.name)
        put("stock", writeCards(state.stock))
        put("center", writeCards(state.center.cards))
        put("hands", JSONObject().apply {
            state.hands.forEach { (seat, cards) -> put(seat.name, writeCards(cards)) }
        })
        put("collections", JSONObject().apply {
            state.collections.forEach { (seat, pile) -> put(seat.name, writeCards(pile.cards)) }
        })
        put("roundPoints", writeSeatInts(state.roundPoints))
        put("matchPoints", writeSeatInts(state.matchPoints))
        put("winner", state.winner?.let { seats ->
            JSONArray().apply { seats.forEach { put(it.name) } }
        })
        put("extraTurn", state.extraTurn)
        put("firstHandJackAvailable", state.firstHandJackAvailable)
        put("captureHistory", JSONArray().apply {
            state.captureHistory.forEach { record ->
                put(
                    when (record) {
                        is CaptureRecord -> writeCapture(record.capture).put("kind", "capture")
                        is PairRecord -> JSONObject().apply {
                            put("kind", "pair")
                            put("seat", record.seat.name)
                            put("cards", writeCards(record.cards))
                        }
                    }
                )
            }
        })
    }

    private fun readState(json: JSONObject, rules: GharatRules): GharatState {
        return GharatState(
            rules = rules,
            phase = Phase.valueOf(json.getString("phase")),
            round = json.getInt("round"),
            dealer = Seat.valueOf(json.getString("dealer")),
            firstPlayer = Seat.valueOf(json.getString("firstPlayer")),
            turn = Seat.valueOf(json.getString("turn")),
            stock = readCards(json.getJSONArray("stock")),
            center = Pile(readCards(json.getJSONArray("center"))),
            hands = readSeatCards(json.getJSONObject("hands")),
            collections = readSeatCards(json.getJSONObject("collections")).mapValues { Pile(it.value) },
            roundPoints = readSeatInts(json.optJSONObject("roundPoints")),
            matchPoints = readSeatInts(json.optJSONObject("matchPoints")),
            winner = json.optJSONArray("winner")?.let(::readSeats),
            captureHistory = json.optJSONArray("captureHistory")?.let(::readRecords).orEmpty(),
            firstHandJackAvailable = json.optBoolean(
                "firstHandJackAvailable",
                json.optInt("round", 1) == 1 &&
                    Phase.valueOf(json.getString("phase")) == Phase.PLAYER_TURN &&
                    readCards(json.getJSONArray("stock")).size ==
                    (52 - rules.initialCenterCards - rules.playerCount * rules.handSize)
            ),
            extraTurn = json.optBoolean("extraTurn", false)
        )
    }

    private fun writeCapture(capture: PublicCapture): JSONObject = JSONObject().apply {
        put("capturer", capture.capturer.name)
        put("playedCard", writeCard(capture.playedCard))
        put("collectedCards", writeCards(capture.collectedCards))
        put("jackSweep", capture.jackSweep)
        put("captures", JSONArray().apply {
            capture.captures.forEach { captured ->
                put(JSONObject().apply {
                    when (val source = captured.source) {
                        CaptureSource.Center -> put("type", "center")
                        is CaptureSource.Collection -> {
                            put("type", "collection")
                            put("owner", source.owner.name)
                        }
                    }
                    put("cards", writeCards(captured.cards))
                })
            }
        })
    }

    private fun readRecords(array: JSONArray): List<PublicRecord> =
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            when (item.optString("kind", "capture")) {
                "pair" -> PairRecord(
                    seat = Seat.valueOf(item.getString("seat")),
                    cards = readCards(item.getJSONArray("cards"))
                )
                else -> CaptureRecord(
                    PublicCapture(
                        capturer = Seat.valueOf(item.getString("capturer")),
                        playedCard = readCard(item.getJSONObject("playedCard")),
                        captures = item.getJSONArray("captures").let(::readCapturedCards),
                        collectedCards = readCards(item.getJSONArray("collectedCards")),
                        jackSweep = item.optBoolean("jackSweep", false)
                    )
                )
            }
        }

    private fun readCapturedCards(array: JSONArray): List<CapturedCards> =
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            val source = when (item.getString("type")) {
                "center" -> CaptureSource.Center
                else -> CaptureSource.Collection(Seat.valueOf(item.getString("owner")))
            }
            CapturedCards(source, readCards(item.getJSONArray("cards")))
        }

    private fun writeCard(card: Card): JSONObject = JSONObject()
        .put("rank", card.rank.name)
        .put("suit", card.suit.name)

    private fun readCard(json: JSONObject): Card = Card(
        rank = Rank.valueOf(json.getString("rank")),
        suit = Suit.valueOf(json.getString("suit"))
    )

    private fun writeCards(cards: Collection<Card>): JSONArray = JSONArray().apply {
        cards.forEach { put(writeCard(it)) }
    }

    private fun readCards(array: JSONArray): List<Card> =
        List(array.length()) { index -> readCard(array.getJSONObject(index)) }

    private fun writeSeatInts(values: Map<Seat, Int>): JSONObject = JSONObject().apply {
        values.forEach { (seat, value) -> put(seat.name, value) }
    }

    private fun readSeatInts(json: JSONObject?): Map<Seat, Int> =
        Seat.entries.associateWith { seat -> json?.optInt(seat.name, 0) ?: 0 }

    private fun readSeatCards(json: JSONObject): Map<Seat, List<Card>> =
        Seat.entries.associateWith { seat ->
            json.optJSONArray(seat.name)?.let(::readCards).orEmpty()
        }

    private fun readSeats(array: JSONArray): Set<Seat> =
        buildSet { repeat(array.length()) { add(Seat.valueOf(array.getString(it))) } }

    private companion object {
        const val SAVE_VERSION = 4
    }
}
