package com.cardbaz.app.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cardbaz.app.components.fa
import com.cardbaz.game.ai.AiDifficulty
import com.cardbaz.game.ai.CardBazAi
import com.cardbaz.game.engine.CaptureSource
import com.cardbaz.game.engine.Card
import com.cardbaz.game.engine.GharatCommand
import com.cardbaz.game.engine.GharatEvent
import com.cardbaz.game.engine.GharatRules
import com.cardbaz.game.engine.GharatState
import com.cardbaz.game.engine.GameEngine
import com.cardbaz.game.engine.Phase
import com.cardbaz.game.engine.Seat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

object GharatMotion {
    const val PLAY_MS = 750L
    const val CAPTURE_MS = 1200L
    const val DEAL_MS = 600L
    /** Full staggered deal: every card flies from the stock to its hand. */
    const val DEAL_TOTAL_MS = 2200L
}

data class GharatUiState(
    val game: GharatState,
    val difficulty: AiDifficulty,
    val humanSeats: Set<Seat> = setOf(Seat.SOUTH),
    val aiThinking: Boolean = false,
    val message: String? = null,
    val lastEvents: List<GharatEvent> = emptyList(),
    val actionSerial: Int = 0,
    val restored: Boolean = false
) {
    /** The human who acts right now, or null while a bot holds the turn. */
    val activeHuman: Seat?
        get() = game.turn.takeIf { game.phase == Phase.PLAYER_TURN && it in humanSeats }
}

class GharatViewModel(
    application: Application,
    private val rules: GharatRules,
    private val difficulty: AiDifficulty,
    private val humanSeats: Set<Seat>,
    resume: Boolean
) : AndroidViewModel(application) {
    private val store = GharatStore(application)
    private val saveExecutor = Executors.newSingleThreadExecutor()
    private val saveScope = CoroutineScope(
        SupervisorJob() + saveExecutor.asCoroutineDispatcher()
    )
    private val saved = store.load()
    private val canRestore = saved?.let { candidate ->
        resume &&
            candidate.rules == rules &&
            candidate.difficulty == difficulty &&
            candidate.humanSeats == humanSeats
    } == true

    private val initialState = if (canRestore) {
        requireNotNull(saved).state
    } else {
        GameEngine.newMatch(rules, System.nanoTime()).state
    }

    private val _state = MutableStateFlow(
        GharatUiState(
            game = initialState,
            difficulty = difficulty,
            humanSeats = humanSeats,
            restored = canRestore,
            // A fresh match opens with the dealing animation; a resumed save does not.
            lastEvents = if (canRestore) {
                emptyList()
            } else {
                listOf(GharatEvent.CardsDealt(rules.activeSeats.associateWith { rules.handSize }))
            },
            actionSerial = if (canRestore) 0 else 1
        )
    )
    val state: StateFlow<GharatUiState> = _state.asStateFlow()

    private var aiJob: Job? = null
    private var session = 0

    init {
        if (!canRestore) {
            store.clear()
            persist()
        }
        scheduleAi()
    }

    fun playCard(card: Card) {
        val current = _state.value
        val seat = current.game.turn
        if (current.game.phase != Phase.PLAYER_TURN) return
        if (seat !in current.humanSeats) return
        if (card !in current.game.hands[seat].orEmpty()) return
        val transition = GameEngine.reduce(
            current.game,
            GharatCommand.PlayCard(seat, card)
        )
        _state.value = current.copy(
            game = transition.state,
            message = eventMessage(transition.events),
            lastEvents = transition.events,
            actionSerial = current.actionSerial + 1,
            restored = false
        )
        persist()
        scheduleAi()
    }

    /** Places one to four equal-rank hand cards onto the human's own collection. */
    fun playGroup(cards: List<Card>) {
        val current = _state.value
        val seat = current.game.turn
        if (current.game.phase != Phase.PLAYER_TURN) return
        if (seat !in current.humanSeats) return
        if (cards.size !in 1..4) return
        if (cards.distinctBy { it.rank }.size != 1) return
        val hand = current.game.hands[seat].orEmpty()
        if (cards.distinct().size != cards.size || cards.any { it !in hand }) return
        val transition = GameEngine.reduce(
            current.game,
            GharatCommand.PlaceGroup(seat, cards)
        )
        _state.value = current.copy(
            game = transition.state,
            message = eventMessage(transition.events),
            lastEvents = transition.events,
            actionSerial = current.actionSerial + 1,
            restored = false
        )
        persist()
        scheduleAi()
    }

    /** Gives up a continuation turn earned by scoring. */
    fun passTurn() {
        val current = _state.value
        val seat = current.game.turn
        if (current.game.phase != Phase.PLAYER_TURN) return
        if (seat !in current.humanSeats) return
        if (!current.game.extraTurn) return
        val transition = GameEngine.reduce(
            current.game,
            GharatCommand.EndTurn(seat)
        )
        _state.value = current.copy(
            game = transition.state,
            message = eventMessage(transition.events),
            lastEvents = transition.events,
            actionSerial = current.actionSerial + 1,
            restored = false
        )
        persist()
        scheduleAi()
    }

    fun startNextRound() {
        val current = _state.value
        if (current.game.phase != Phase.ROUND_OVER) return
        val transition = GameEngine.reduce(
            current.game,
            GharatCommand.StartNextRound(seed = System.nanoTime())
        )
        _state.value = current.copy(
            game = transition.state,
            message = null,
            lastEvents = transition.events,
            actionSerial = current.actionSerial + 1
        )
        persist()
        scheduleAi()
    }

    fun restart() {
        session++
        aiJob?.cancel()
        store.clear()
        val fresh = GameEngine.newMatch(rules, System.nanoTime()).state
        _state.value = GharatUiState(
            game = fresh,
            difficulty = difficulty,
            humanSeats = humanSeats,
            lastEvents = listOf(
                GharatEvent.CardsDealt(rules.activeSeats.associateWith { rules.handSize })
            ),
            actionSerial = 1
        )
        persist()
        scheduleAi()
    }

    private fun scheduleAi() {
        aiJob?.cancel()
        startAiIfNeeded()
    }

    private fun startAiIfNeeded() {
        val snapshot = _state.value
        val game = snapshot.game
        if (game.phase != Phase.PLAYER_TURN || game.turn in snapshot.humanSeats) {
            _state.value = snapshot.copy(aiThinking = false)
            return
        }
        val seat = game.turn
        val expectedSession = session
        aiJob = viewModelScope.launch {
            _state.value = _state.value.copy(aiThinking = true)
            delay(animationWait(snapshot.lastEvents) + thinkTime())
            if (expectedSession != session) return@launch
            val latest = _state.value
            if (latest.game.phase != Phase.PLAYER_TURN || latest.game.turn != seat) {
                _state.value = latest.copy(aiThinking = false)
                return@launch
            }
            val observation = GameEngine.observation(latest.game, seat)
            val ai = CardBazAi(
                difficulty = difficulty,
                seed = latest.game.round * 1009L +
                    seat.ordinal * 97L +
                    latest.game.stock.size * 31L +
                    latest.game.captureHistory.size * 17L +
                    latest.game.hands[seat].orEmpty().hashCode()
            )
            val card = withContext(Dispatchers.Default) { ai.chooseCard(observation) }
            val transition = GameEngine.reduce(
                latest.game,
                GharatCommand.PlayCard(seat, card)
            )
            _state.value = _state.value.copy(
                game = transition.state,
                aiThinking = false,
                message = eventMessage(transition.events),
                lastEvents = transition.events,
                actionSerial = _state.value.actionSerial + 1
            )
            persist()
            startAiIfNeeded()
        }
    }

    private fun thinkTime(): Long = when (difficulty) {
        AiDifficulty.EASY -> 380L
        AiDifficulty.MEDIUM -> 560L
        AiDifficulty.HARD -> 760L
    }

    private fun animationWait(events: List<GharatEvent>): Long = when {
        events.any { it is GharatEvent.CardsCaptured } -> GharatMotion.CAPTURE_MS
        events.any { it is GharatEvent.PairPlaced } -> GharatMotion.PLAY_MS
        events.any { it is GharatEvent.CardPlayed } -> GharatMotion.PLAY_MS
        events.any { it is GharatEvent.CardsDealt } -> GharatMotion.DEAL_TOTAL_MS
        else -> 0L
    }

    private fun seatWord(seat: Seat): String = when (seat) {
        Seat.SOUTH -> "پایین"
        Seat.EAST -> "راست"
        Seat.NORTH -> "روبه‌رو"
        Seat.WEST -> "چپ"
    }

    private fun eventMessage(events: List<GharatEvent>): String? {
        val humans = _state.value.humanSeats
        val lockMine = events.filterIsInstance<GharatEvent.GroupProtected>()
            .any { it.seat in humans }
        val suffix = when {
            events.any { it is GharatEvent.GroupProtected } && lockMine -> " • گروه چهارتایی شما قفل شد"
            events.any { it is GharatEvent.GroupProtected } -> " • گروه چهارتایی حریف قفل شد"
            else -> ""
        }
        val capture = events.filterIsInstance<GharatEvent.CardsCaptured>().lastOrNull()
        if (capture != null) {
            val owner = capture.capture.captures
                .mapNotNull { (it.source as? CaptureSource.Collection)?.owner }
                .firstOrNull()
            val base = when {
                capture.capture.jackSweep && capture.capture.capturer in humans ->
                    "سربازِ دست اول همهٔ کارت‌های وسط را جمع کرد!"
                capture.capture.jackSweep ->
                    "سربازِ ${seatWord(capture.capture.capturer)} همهٔ کارت‌های وسط را جمع کرد"
                capture.capture.capturer in humans && owner != null ->
                    "غارت از دستهٔ ${seatWord(owner)}! ${capture.capture.collectedCards.size} کارت"
                capture.capture.capturer in humans ->
                    "غارت شد! ${capture.capture.collectedCards.size} کارت"
                else -> "${seatWord(capture.capture.capturer)} غارت کرد"
            }
            return base + suffix
        }
        val placed = events.filterIsInstance<GharatEvent.PairPlaced>().lastOrNull()
        if (placed != null) {
            return if (placed.seat in humans) {
                "${placed.cards.size.fa()} کارت در دستهٔ شما نشست؛ نوبت شما ادامه دارد" + suffix
            } else {
                "${seatWord(placed.seat)} کارت‌ها را در دستهٔ خود نشاند؛ نوبت او ادامه دارد" + suffix
            }
        }
        val passed = events.filterIsInstance<GharatEvent.TurnPassed>().lastOrNull()
        if (passed != null) {
            return if (passed.seat in humans) "نوبت را رد کردید" else "${seatWord(passed.seat)} نوبت را رد کرد"
        }
        if (events.any { it is GharatEvent.RoundScored }) return "پایان دور"
        if (events.any { it is GharatEvent.MatchFinished }) return "پایان بازی"
        return null
    }

    private fun persist() {
        val snapshot = _state.value.game
        saveScope.launch { store.save(rules, difficulty, snapshot, humanSeats) }
    }

    override fun onCleared() {
        aiJob?.cancel()
        saveScope.launch {
            store.save(rules, difficulty, _state.value.game, humanSeats)
            saveExecutor.shutdown()
        }
        super.onCleared()
    }
}

class GharatViewModelFactory(
    private val application: Application,
    private val rules: GharatRules,
    private val difficulty: AiDifficulty,
    private val humanSeats: Set<Seat>,
    private val resume: Boolean
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        GharatViewModel(application, rules, difficulty, humanSeats, resume) as T
}
