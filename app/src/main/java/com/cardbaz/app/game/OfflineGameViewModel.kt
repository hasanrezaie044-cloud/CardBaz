package com.cardbaz.app.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cardbaz.game.ai.AiDifficulty
import com.cardbaz.game.ai.CardBazAi
import com.cardbaz.game.engine.GameCommand
import com.cardbaz.game.engine.GameEngine
import com.cardbaz.game.engine.GameEvent
import com.cardbaz.game.engine.GameState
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

data class OfflineUiState(
    val game: GameState,
    val difficulty: AiDifficulty,
    val humanSeat: Seat = Seat.SOUTH,
    val aiThinking: Boolean = false,
    val message: String? = null,
    val restored: Boolean = false
)

class OfflineGameViewModel(
    application: Application,
    private val difficulty: AiDifficulty
) : AndroidViewModel(application) {
    private val store = OfflineMatchStore(application)
    private val saveExecutor = Executors.newSingleThreadExecutor()
    private val saveScope = CoroutineScope(
        SupervisorJob() + saveExecutor.asCoroutineDispatcher()
    )
    private val restoredMatch = store.load()
    private val canRestore = restoredMatch?.difficulty == difficulty

    private val _state = MutableStateFlow(
        OfflineUiState(
            game = if (canRestore) requireNotNull(restoredMatch).state else freshGame(),
            difficulty = difficulty,
            restored = canRestore
        )
    )
    val state: StateFlow<OfflineUiState> = _state.asStateFlow()

    private var aiJob: Job? = null
    private var session = 0

    init {
        if (!canRestore) persist()
        scheduleAi()
    }

    fun dispatch(command: GameCommand) {
        val current = _state.value
        val phase = current.game.phase
        val activeTurn = phase == Phase.BIDDING || phase == Phase.TRUMP_SELECTION ||
            phase == Phase.KITTY_EXCHANGE || phase == Phase.TRICK_PLAY
        if (activeTurn && current.game.turn != current.humanSeat) return

        val transition = runCatching { GameEngine.reduce(current.game, command) }
            .getOrElse {
                _state.value = current.copy(message = "این حرکت در وضعیت فعلی مجاز نیست")
                return
            }
        _state.value = current.copy(
            game = transition.state,
            message = eventMessage(transition.events.lastOrNull()),
            restored = false
        )
        persist()
        scheduleAi()
    }

    fun nextRound() {
        if (_state.value.game.phase != Phase.ROUND_SCORING) return
        dispatch(GameCommand.StartRound(seed = System.nanoTime()))
    }

    fun restart() {
        session++
        aiJob?.cancel()
        store.clear()
        _state.value = OfflineUiState(game = freshGame(), difficulty = difficulty)
        persist()
        scheduleAi()
    }

    private fun scheduleAi() {
        aiJob?.cancel()
        startAiIfNeeded(session)
    }

    private fun startAiIfNeeded(expectedSession: Int) {
        val snapshot = _state.value
        val game = snapshot.game
        if (game.phase == Phase.ROUND_SCORING || game.phase == Phase.MATCH_FINISHED) {
            _state.value = snapshot.copy(aiThinking = false)
            return
        }
        if (game.turn == snapshot.humanSeat) {
            _state.value = snapshot.copy(aiThinking = false)
            return
        }
        val seat = game.turn
        aiJob = viewModelScope.launch {
            _state.value = _state.value.copy(aiThinking = true)
            delay(
                when (difficulty) {
                    AiDifficulty.BEGINNER -> 450L
                    AiDifficulty.MEDIUM -> 600L
                    AiDifficulty.PROFESSIONAL -> 750L
                    AiDifficulty.MASTER -> 900L
                }
            )
            if (expectedSession != session) return@launch
            val current = _state.value.game
            if (current.turn != seat || current.phase == Phase.ROUND_SCORING || current.phase == Phase.MATCH_FINISHED) {
                _state.value = _state.value.copy(aiThinking = false)
                return@launch
            }
            val observation = GameEngine.observation(current, seat)
            val ai = CardBazAi(
                difficulty = difficulty,
                seed = current.roundSeed + seat.ordinal * 97L +
                    current.completedTricks.size * 31L + current.currentPlays.size * 7L
            )
            val command = withContext(Dispatchers.Default) {
                when (current.phase) {
                    Phase.BIDDING -> ai.chooseBid(observation)?.let {
                        GameCommand.PlaceBid(seat, it)
                    } ?: GameCommand.Pass(seat)
                    Phase.TRUMP_SELECTION -> GameCommand.SelectTrump(seat, ai.chooseTrump(observation))
                    Phase.KITTY_EXCHANGE -> GameCommand.DiscardKitty(seat, ai.chooseDiscards(observation))
                    Phase.TRICK_PLAY -> GameCommand.PlayCard(seat, ai.chooseCard(observation))
                    else -> null
                }
            }
            if (expectedSession != session) return@launch
            if (command != null) {
                val transition = GameEngine.reduce(current, command)
                _state.value = _state.value.copy(
                    game = transition.state,
                    aiThinking = false,
                    message = eventMessage(transition.events.lastOrNull())
                )
                persist()
            } else {
                _state.value = _state.value.copy(aiThinking = false)
            }
            startAiIfNeeded(expectedSession)
        }
    }

    private fun persist() {
        val snapshot = _state.value.game
        saveScope.launch { store.save(difficulty, snapshot) }
    }

    override fun onCleared() {
        aiJob?.cancel()
        saveScope.launch {
            store.save(difficulty, _state.value.game)
            saveExecutor.shutdown()
        }
        super.onCleared()
    }

    private fun eventMessage(event: GameEvent?): String? = when (event) {
        is GameEvent.BidPlaced -> "پیشنهاد ${event.amount}"
        is GameEvent.PlayerPassed -> "پاس"
        is GameEvent.TrumpSelected -> "حکم انتخاب شد"
        is GameEvent.KittyExchanged -> "کیتی تعویض شد"
        is GameEvent.TrickCompleted -> "دست این دور جمع شد"
        is GameEvent.RoundCompleted -> "دور به پایان رسید"
        is GameEvent.MatchFinished -> "مسابقه تمام شد"
        else -> null
    }

    companion object {
        private fun freshGame(): GameState = GameEngine.newMatch(
            seed = System.nanoTime(),
            dealer = Seat.EAST
        ).state
    }
}

class OfflineGameViewModelFactory(
    private val application: Application,
    private val difficulty: AiDifficulty
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return OfflineGameViewModel(application, difficulty) as T
    }
}
