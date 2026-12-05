package com.cardbaz.app.game

import android.app.Application
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cardbaz.app.R
import com.cardbaz.app.components.fa
import com.cardbaz.core.designsystem.CardBazBackground
import com.cardbaz.core.designsystem.CardBazColors
import com.cardbaz.core.designsystem.CardBazPrimaryButton
import com.cardbaz.core.designsystem.CardBazSecondaryButton
import com.cardbaz.core.designsystem.CardRank
import com.cardbaz.core.designsystem.CardSuit
import com.cardbaz.core.designsystem.CardUi
import com.cardbaz.core.designsystem.GlassPanel
import com.cardbaz.core.designsystem.GoldDivider
import com.cardbaz.core.designsystem.PlayingCard
import com.cardbaz.core.designsystem.StatusPill
import com.cardbaz.game.ai.AiDifficulty
import com.cardbaz.game.engine.CaptureSource
import com.cardbaz.game.engine.Card
import com.cardbaz.game.engine.GharatEvent
import com.cardbaz.game.engine.GharatRules
import com.cardbaz.game.engine.GharatState
import com.cardbaz.game.engine.Phase
import com.cardbaz.game.engine.Rank
import com.cardbaz.game.engine.Seat
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GharatTableScreen(
    rules: GharatRules,
    difficulty: AiDifficulty,
    resume: Boolean,
    humanSeats: Set<Seat> = setOf(Seat.SOUTH),
    onExit: () -> Unit
) {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: GharatViewModel = viewModel(
        factory = GharatViewModelFactory(application, rules, difficulty, humanSeats, resume)
    )
    val ui by viewModel.state.collectAsStateWithLifecycle()
    GharatTable(
        ui = ui,
        onPlay = viewModel::playCard,
        onPlayGroup = viewModel::playGroup,
        onPassTurn = viewModel::passTurn,
        onNextRound = viewModel::startNextRound,
        onRestart = viewModel::restart,
        onExit = onExit
    )
}

@Composable
private fun GharatTable(
    ui: GharatUiState,
    onPlay: (Card) -> Unit,
    onPlayGroup: (List<Card>) -> Unit,
    onPassTurn: () -> Unit,
    onNextRound: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    val game = ui.game
    val humanSeats = ui.humanSeats
    val turnSeat = game.turn
    val viewer = ui.activeHuman
    val localSeat = viewer ?: (if (Seat.SOUTH in humanSeats) Seat.SOUTH else humanSeats.firstOrNull() ?: Seat.SOUTH)
    val solo = humanSeats == setOf(Seat.SOUTH)
    fun label(seat: Seat): String = when {
        solo -> seatName(seat, game.rules)
        seat in humanSeats -> "بازیکن ${seat.numberFa(game)}"
        else -> "ربات ${seat.numberFa(game)}"
    }
    var selectedIds by remember(game.round, game.turn, ui.actionSerial) {
        mutableStateOf(setOf<String>())
    }
    var revealed by remember(game.round, game.turn) {
        mutableStateOf(humanSeats.size <= 1)
    }
    val context = LocalContext.current
    val density = LocalDensity.current
    val handCards = if (viewer != null && revealed) game.hands[viewer].orEmpty() else emptyList()
    val reduceMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
    var inputLocked by remember { mutableStateOf(false) }
    LaunchedEffect(ui.actionSerial) {
        if (ui.actionSerial == 0 || reduceMotion) return@LaunchedEffect
        inputLocked = true
        val events = ui.lastEvents
        val wait = when {
            events.any { it is GharatEvent.CardsCaptured } -> GharatMotion.CAPTURE_MS
            events.any { it is GharatEvent.CardsDealt } -> GharatMotion.DEAL_TOTAL_MS
            else -> GharatMotion.PLAY_MS
        }
        delay(wait)
        inputLocked = false
    }
    val selection = handCards.filter { it.id in selectedIds }
    fun topCardOf(seat: Seat): Card? = game.collections[seat]?.top
    fun stealableSeat(seat: Seat): Boolean {
        val watcher = viewer ?: return false
        if (game.phase != Phase.PLAYER_TURN || game.turn != watcher || seat == watcher) return false
        val pile = game.collections[seat] ?: return false
        if (pile.isEmpty || pile.isTopGroupProtected) return false
        val top = pile.top ?: return false
        return game.hands[watcher].orEmpty().any { it.rank == top.rank }
    }
    fun armedSeat(seat: Seat): Boolean =
        stealableSeat(seat) &&
            selection.size == 1 &&
            selection.first().rank == topCardOf(seat)?.rank
    fun onStealClick(seat: Seat) {
        if (inputLocked || viewer == null) return
        if (armedSeat(seat)) {
            onPlay(selection.first())
            return
        }
        val top = topCardOf(seat) ?: return
        val match = handCards.firstOrNull { it.rank == top.rank } ?: return
        GameAudio.play(CardBazSfx.Click)
        selectedIds = setOf(match.id)
    }


    // ---- audio lifecycle + event sfx ----
    LaunchedEffect(Unit) { GameAudio.startMusic(context) }
    DisposableEffect(Unit) { onDispose { GameAudio.stopMusic() } }
    LaunchedEffect(ui.actionSerial) {
        if (ui.actionSerial == 0) return@LaunchedEffect
        val events = ui.lastEvents
        when {
            events.any { it is GharatEvent.CardsDealt } -> GameAudio.play(CardBazSfx.Deal)
            events.any { it is GharatEvent.GroupProtected } -> GameAudio.play(CardBazSfx.Lock)
            events.any { it is GharatEvent.CardsCaptured } -> {
                val capture = events.filterIsInstance<GharatEvent.CardsCaptured>().last().capture
                val stole = capture.captures.any { it.source is CaptureSource.Collection }
                GameAudio.play(if (stole) CardBazSfx.Steal else CardBazSfx.Collect)
            }
            events.any { it is GharatEvent.PairPlaced } -> GameAudio.play(CardBazSfx.Place)
            events.any { it is GharatEvent.CardPlacedOnTable } -> GameAudio.play(CardBazSfx.Place)
        }
        if (events.any { it is GharatEvent.MatchFinished }) {
            val won = game.winner.orEmpty().any { it in humanSeats }
            GameAudio.play(if (won) CardBazSfx.RoundWin else CardBazSfx.RoundLose)
        } else if (events.any { it is GharatEvent.RoundScored }) {
            val points = game.roundPoints
            val won = (humanSeats.maxOf { points[it] ?: 0 }) >= (points.values.maxOrNull() ?: 0)
            GameAudio.play(if (won) CardBazSfx.RoundWin else CardBazSfx.RoundLose)
        }
    }

    CardBazBackground {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val sceneResource = when (game.activeSeats.size) {
                2 -> R.drawable.gharat_pov_2_final
                3 -> R.drawable.gharat_pov_3_final
                else -> R.drawable.gharat_pov_4_final
            }
            Image(
                painter = painterResource(sceneResource),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color(0x18020706), Color.Transparent, Color(0x33000000))
                    )
                )
            )
            val width = constraints.maxWidth.toFloat()
            val height = constraints.maxHeight.toFloat()
            val centerCardWidth = (maxWidth * 0.18f).coerceIn(60.dp, 78.dp)
            val mainHandCardWidth = ((maxWidth - 6.dp * (game.rules.handSize - 1)) / game.rules.handSize)
                .coerceIn(54.dp, 84.dp)
            val stockOffset = centerCardWidth * 0.85f + 12.dp
            // Physical positions never rotate with the turn: SOUTH stays at the
            // near edge, NORTH opposite, and EAST/WEST on the sides.
            val slots = when (game.activeSeats.size) {
                2 -> listOf(0, 2)
                3 -> listOf(0, 1, 2)
                else -> listOf(0, 1, 2, 3)
            }
            val seatAtSlot = game.activeSeats.zip(slots).associate { (seat, slot) -> slot to seat }
            val collectionSlots = listOf(
                Offset(0.70f, 0.66f),
                Offset(0.83f, 0.50f),
                Offset(0.50f, 0.40f),
                Offset(0.17f, 0.50f)
            )
            val handSlots = listOf(
                Offset(0.50f, 0.90f),
                Offset(0.86f, 0.46f),
                Offset(0.50f, 0.25f),
                Offset(0.14f, 0.46f)
            )
            val resolvedAnchors = ResolvedAnchors(
                center = Offset(0.5f * width, 0.57f * height),
                stock = Offset(0.5f * width + with(density) { stockOffset.toPx() }, 0.57f * height),
                collections = game.activeSeats.mapIndexed { index, seat ->
                    seat to collectionSlots[slots[index]].let { Offset(it.x * width, it.y * height) }
                }.toMap(),
                hands = game.activeSeats.mapIndexed { index, seat ->
                    seat to handSlots[slots[index]].let { Offset(it.x * width, it.y * height) }
                }.toMap()
            )
            val sidePanelWidth = (maxWidth * 0.28f).coerceIn(92.dp, 116.dp)
            val farPanelWidth = (maxWidth * 0.82f).coerceIn(230.dp, 320.dp)
            val ownPanelWidth = (maxWidth * 0.64f).coerceIn(210.dp, 300.dp)

            Column(Modifier.fillMaxSize()) {
                GharatTopBar(
                    game = game,
                    scoreSeat = localSeat,
                    onBack = onExit,
                    modifier = Modifier.fillMaxWidth()
                )
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val waiting = ui.aiThinking ||
                        (game.phase == Phase.PLAYER_TURN && game.turn !in humanSeats)
                    if (waiting) {
                        TrendyHourglass(
                            active = true,
                            modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 10.dp)
                        )
                    }
                    seatAtSlot[2]?.let { seat ->
                        OpponentPanel(
                            game = game,
                            seat = seat,
                            name = label(seat),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = maxHeight * 0.36f)
                                .width(farPanelWidth),
                            cardWidth = 50.dp,
                            stealable = stealableSeat(seat),
                            armed = armedSeat(seat),
                            onSteal = { onStealClick(seat) }
                        )
                    }
                    seatAtSlot[3]?.let { seat ->
                        OpponentPanel(
                            game = game,
                            seat = seat,
                            name = label(seat),
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(y = maxHeight * 0.03f)
                                .width(sidePanelWidth)
                                .padding(start = 3.dp),
                            cardWidth = (sidePanelWidth * 0.48f).coerceIn(42.dp, 48.dp),
                            stealable = stealableSeat(seat),
                            armed = armedSeat(seat),
                            onSteal = { onStealClick(seat) }
                        )
                    }
                    seatAtSlot[1]?.let { seat ->
                        OpponentPanel(
                            game = game,
                            seat = seat,
                            name = label(seat),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .offset(y = maxHeight * 0.03f)
                                .width(sidePanelWidth)
                                .padding(end = 3.dp),
                            cardWidth = (sidePanelWidth * 0.48f).coerceIn(42.dp, 48.dp),
                            stealable = stealableSeat(seat),
                            armed = armedSeat(seat),
                            onSteal = { onStealClick(seat) }
                        )
                    }
                    CenterTable(
                        game = game,
                        reduceMotion = reduceMotion,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(y = maxHeight * 0.25f)
                            .fillMaxWidth(0.42f)
                    )
                    CapturedCardsField(
                        cards = game.collections[localSeat]?.cards.orEmpty(),
                        title = if (localSeat in humanSeats) "دستهٔ من" else "دستهٔ ${label(localSeat)}",
                        cardWidth = 49.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .width(ownPanelWidth)
                            .padding(end = 3.dp, bottom = 2.dp),
                        prominent = true,
                        highlighted = game.turn == localSeat,
                        protectedTop = game.collections[localSeat]?.isTopGroupProtected == true
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val sameRank = selection.isNotEmpty() && selection.distinctBy { it.rank }.size == 1
                    val rankInHand = if (sameRank) {
                        handCards.count { it.rank == selection.first().rank }
                    } else {
                        0
                    }
                    val ownTop = game.collections[turnSeat]?.top
                    val groupOk = sameRank &&
                        (selection.size >= 2 || (selection.size == 1 && ownTop?.rank == selection.first().rank))
                    val canAct = !inputLocked && viewer != null && revealed
                    HumanHand(
                        cards = handCards,
                        handSize = game.rules.handSize,
                        selectedIds = selectedIds,
                        enabled = canAct,
                        onToggle = { card ->
                            GameAudio.play(CardBazSfx.Click)
                            selectedIds = if (card.id in selectedIds) {
                                selectedIds - card.id
                            } else {
                                selectedIds + card.id
                            }
                        }
                    )
                    Spacer(Modifier.height(3.dp))
                    if (sameRank && rankInHand > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "تعداد:",
                                style = MaterialTheme.typography.labelSmall,
                                color = CardBazColors.TextSecondary
                            )
                            (1..rankInHand).forEach { count ->
                                CountChip(
                                    text = count.fa(),
                                    selected = selection.size == count,
                                    onClick = {
                                        GameAudio.play(CardBazSfx.Click)
                                        selectedIds = handCards
                                            .filter { it.rank == selection.first().rank }
                                            .take(count)
                                            .map { it.id }
                                            .toSet()
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconActionButton(
                            enabled = canAct && selection.size == 1,
                            onClick = { onPlay(selection.first()) },
                            description = "بازی کارت به وسط یا غارت",
                            label = "وسط / غارت"
                        ) { PlayCenterIcon(canAct && selection.size == 1) }
                        IconActionButton(
                            enabled = canAct && groupOk,
                            onClick = { onPlayGroup(selection) },
                            description = "نشاندن کارت‌ها در دستهٔ من",
                            label = "نشستن"
                        ) { HandPileIcon(canAct && groupOk) }
                        IconActionButton(
                            enabled = canAct && game.extraTurn,
                            onClick = onPassTurn,
                            description = "رد نوبت",
                            label = "رد نوبت"
                        ) {
                            TrendyHourglass(
                                active = canAct && game.extraTurn,
                                dimmed = !(canAct && game.extraTurn),
                                reduceMotion = reduceMotion
                            )
                        }
                    }
                    Text(
                        text = when {
                            selection.size >= 2 && !sameRank -> "فقط کارت‌های هم‌رتبه با هم قابل بازی‌اند"
                            game.activeSeats.any { stealableSeat(it) } -> "برای غارت، دستهٔ حریف و سپس کارت هم‌رتبه را بزنید"
                            else -> "کارت را انتخاب کنید و یکی از حرکت‌ها را بزنید"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = CardBazColors.TextSecondary,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Box(Modifier.fillMaxSize()) {
                CaptureAnimationLayer(
                    events = ui.lastEvents,
                    serial = ui.actionSerial,
                    anchors = resolvedAnchors,
                    playedOnTop = game.rules.playedCardOnTop,
                    centerCardWidth = centerCardWidth,
                    humanSeats = humanSeats,
                    mainHandCardWidth = mainHandCardWidth,
                    modifier = Modifier.fillMaxSize()
                )
                DealAnimationLayer(
                    events = ui.lastEvents,
                    serial = ui.actionSerial,
                    anchors = resolvedAnchors,
                    humanSeats = humanSeats,
                    handSize = game.rules.handSize,
                    mainHandCardWidth = mainHandCardWidth,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (viewer != null && !revealed) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xCC04120E))
                ) {
                    GlassPanel(
                        modifier = Modifier.align(Alignment.Center).padding(28.dp),
                        borderColor = CardBazColors.Gold500.copy(alpha = 0.8f)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "دستگاه را به ${label(viewer)} بدهید",
                                style = MaterialTheme.typography.titleLarge,
                                color = CardBazColors.Gold300
                            )
                            Text(
                                text = "تا وقتی این بازیکن آماده نشود، دست کسی نمایش داده نمی‌شود",
                                style = MaterialTheme.typography.bodySmall,
                                color = CardBazColors.TextSecondary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            Spacer(Modifier.height(14.dp))
                            CardBazPrimaryButton(
                                text = "نمایش دست من",
                                onClick = { revealed = true }
                            )
                        }
                    }
                }
            }

            if (game.phase == Phase.ROUND_OVER) {
                RoundReportDialog(game = game, onNextRound = onNextRound, onExit = onExit, label = { label(it) })
            }
            if (game.phase == Phase.MATCH_OVER) {
                MatchReportDialog(
                    game = game,
                    humanSeats = humanSeats,
                    onRestart = onRestart,
                    onExit = onExit,
                    label = { label(it) }
                )
            }
        }
    }
}


@Composable
private fun TrendyHourglass(
    active: Boolean,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    reduceMotion: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "hourglass")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Restart),
        label = "sand"
    )
    val flip by transition.animateFloat(
        initialValue = 0f,
        targetValue = 180f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 2000
                0f at 0
                0f at 1720
                180f at 2000
            },
            RepeatMode.Restart
        ),
        label = "flip"
    )
    val halo by transition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "halo"
    )
    Canvas(modifier.size(30.dp)) {
        val w = size.width
        val h = size.height
        val animate = active && !reduceMotion
        val p = if (animate) progress else 0.5f
        val gold = if (dimmed) {
            CardBazColors.TextSecondary.copy(alpha = 0.5f)
        } else {
            CardBazColors.Gold300
        }
        val sand = if (dimmed) {
            CardBazColors.TextSecondary.copy(alpha = 0.4f)
        } else {
            CardBazColors.Gold500
        }
        if (active && !dimmed && !reduceMotion) {
            drawCircle(
                color = CardBazColors.Gold500.copy(alpha = halo),
                radius = w * 0.66f,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4f)
            )
        }
        rotate(if (animate) flip else 0f, pivot = Offset(w / 2, h / 2)) {
            drawRoundRect(
                color = gold,
                topLeft = Offset(w * 0.12f, 1f),
                size = Size(w * 0.76f, 3.2f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = gold,
                topLeft = Offset(w * 0.12f, h - 4.2f),
                size = Size(w * 0.76f, 3.2f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            val frame = Path().apply {
                moveTo(w * 0.24f, 5f)
                quadraticBezierTo(w * 0.24f, h * 0.5f, w * 0.5f, h * 0.5f)
                quadraticBezierTo(w * 0.76f, h * 0.5f, w * 0.76f, h - 5f)
                moveTo(w * 0.76f, 5f)
                quadraticBezierTo(w * 0.76f, h * 0.5f, w * 0.5f, h * 0.5f)
                quadraticBezierTo(w * 0.24f, h * 0.5f, w * 0.24f, h - 5f)
            }
            drawPath(
                frame,
                gold,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.1f,
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )
            val topHeight = (h / 2 - 8f) * (1f - p)
            drawPath(
                Path().apply {
                    moveTo(w * 0.30f, 6f)
                    lineTo(w * 0.70f, 6f)
                    lineTo(w / 2, 6f + topHeight.coerceAtLeast(1f))
                    close()
                },
                sand
            )
            val bottomHeight = (h / 2 - 8f) * p
            drawPath(
                Path().apply {
                    moveTo(w / 2, h - 6f - bottomHeight.coerceAtLeast(1f))
                    lineTo(w * 0.70f, h - 6f)
                    lineTo(w * 0.30f, h - 6f)
                    close()
                },
                sand
            )
            if (animate && p in 0.06f..0.94f) {
                drawCircle(
                    color = sand,
                    radius = 1.5f,
                    center = Offset(w / 2, h * 0.52f + (h * 0.34f) * p)
                )
            }
        }
    }
}

@Composable
private fun IconActionButton(
    enabled: Boolean,
    onClick: () -> Unit,
    description: String,
    label: String,
    icon: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = tween(150, easing = FastOutSlowInEasing),
        label = "premium-action-press"
    )
    Column(
        modifier = Modifier.width(92.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            modifier = Modifier
                .size(48.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .semantics { contentDescription = description },
            shape = RoundedCornerShape(15.dp),
            color = if (enabled) CardBazColors.Emerald700 else CardBazColors.SurfaceGlass,
            border = BorderStroke(
                width = if (enabled) 1.3.dp else 0.8.dp,
                color = if (enabled) CardBazColors.Gold500 else CardBazColors.Gold900
            ),
            shadowElevation = if (enabled) 7.dp else 1.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                icon()
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) CardBazColors.Gold300 else CardBazColors.TextSecondary,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun PlayCenterIcon(enabled: Boolean) {
    val color = if (enabled) CardBazColors.Gold300 else CardBazColors.TextSecondary
    Canvas(Modifier.size(26.dp)) {
        val w = size.width
        val h = size.height
        val glow = color.copy(alpha = 0.22f)
        drawArc(
            color = glow,
            startAngle = -60f,
            sweepAngle = 300f,
            useCenter = false,
            topLeft = Offset(w / 2 - w * 0.28f, h * 0.66f - w * 0.28f),
            size = Size(w * 0.56f, w * 0.56f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f)
        )
        drawArc(
            color = color,
            startAngle = -60f,
            sweepAngle = 300f,
            useCenter = false,
            topLeft = Offset(w / 2 - w * 0.28f, h * 0.66f - w * 0.28f),
            size = Size(w * 0.56f, w * 0.56f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 2.2f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        )
        drawLine(
            color = glow,
            start = Offset(w / 2, h * 0.04f),
            end = Offset(w / 2, h * 0.46f),
            strokeWidth = 5f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w / 2, h * 0.06f),
            end = Offset(w / 2, h * 0.44f),
            strokeWidth = 2.4f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w / 2 - 4.5f, h * 0.30f),
            end = Offset(w / 2, h * 0.46f),
            strokeWidth = 2.4f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w / 2 + 4.5f, h * 0.30f),
            end = Offset(w / 2, h * 0.46f),
            strokeWidth = 2.4f,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }
}

@Composable
private fun HandPileIcon(enabled: Boolean) {
    val color = if (enabled) CardBazColors.Gold300 else CardBazColors.TextSecondary
    Canvas(Modifier.size(26.dp)) {
        val w = size.width
        val h = size.height
        for (tilt in listOf(-18f, 0f, 18f)) {
            rotate(tilt, pivot = Offset(w / 2, h * 0.92f)) {
                drawRoundRect(
                    color = color.copy(alpha = 0.22f),
                    topLeft = Offset(w * 0.32f, h * 0.10f),
                    size = Size(w * 0.36f, h * 0.66f),
                    cornerRadius = CornerRadius(3.5f, 3.5f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4.6f)
                )
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.32f, h * 0.10f),
                    size = Size(w * 0.36f, h * 0.66f),
                    cornerRadius = CornerRadius(3.5f, 3.5f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
                )
            }
        }
    }
}


@Composable
private fun CountChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(38.dp, 32.dp),
        shape = RoundedCornerShape(50),
        color = if (selected) CardBazColors.Gold500 else CardBazColors.SurfaceRaised,
        border = BorderStroke(1.dp, if (selected) CardBazColors.Gold300 else CardBazColors.Gold900)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) CardBazColors.Obsidian else CardBazColors.Gold300
            )
        }
    }
}

@Composable
private fun GharatTopBar(
    game: GharatState,
    scoreSeat: Seat,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scoreSeats = if (game.rules.teamMode) {
        game.activeSeats.filter { game.rules.teamOf(it) == game.rules.teamOf(scoreSeat) }
    } else {
        listOf(scoreSeat)
    }
    val roundScore = if (game.phase == Phase.ROUND_OVER || game.phase == Phase.MATCH_OVER) {
        scoreSeats.sumOf { game.roundPoints[it] ?: 0 }
    } else {
        scoreSeats.sumOf { seat ->
            game.collections[seat]?.cards.orEmpty().sumOf { card -> game.rules.cardPoints.getValue(card.rank) }
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        color = CardBazColors.Obsidian.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, CardBazColors.Gold500.copy(alpha = 0.82f)),
        shadowElevation = 8.dp
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت", tint = CardBazColors.Gold300)
                }
                Text(
                    "غارت",
                    style = MaterialTheme.typography.titleMedium,
                    color = CardBazColors.Gold300,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
                if (game.round == 1 && game.firstHandJackAvailable) {
                    Surface(
                        modifier = Modifier.padding(start = 8.dp),
                        shape = RoundedCornerShape(50),
                        color = CardBazColors.Gold500.copy(alpha = 0.16f),
                        border = BorderStroke(0.8.dp, CardBazColors.Gold500.copy(alpha = 0.65f))
                    ) {
                        Text(
                            "سرباز ویژه",
                            style = MaterialTheme.typography.labelSmall,
                            color = CardBazColors.Gold300,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                StatusPill("ذخیره ${game.stockCount.fa()}", color = CardBazColors.Emerald300)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScoreMetric("دور", game.round.fa(), Modifier.weight(1f))
                ScoreMetric("هدف", game.rules.targetScore.fa(), Modifier.weight(1f))
                ScoreMetric("امتیاز دور", roundScore.fa(), Modifier.weight(1.15f))
            }
        }
    }
}

@Composable
private fun ScoreMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = CardBazColors.Emerald900.copy(alpha = 0.66f),
        border = BorderStroke(0.7.dp, CardBazColors.Gold900.copy(alpha = 0.8f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = CardBazColors.TextSecondary)
            Text("  $value", style = MaterialTheme.typography.labelMedium, color = CardBazColors.Gold300)
        }
    }
}

@Composable
private fun HiddenHandFan(
    cardCount: Int,
    maxShown: Int = 5,
    cardWidth: Dp = 30.dp
) {
    if (cardCount == 0) {
        Surface(
            shape = RoundedCornerShape(50),
            color = CardBazColors.Obsidian.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, CardBazColors.Gold900)
        ) {
            Text(
                text = "دست خالی",
                style = MaterialTheme.typography.labelSmall,
                color = CardBazColors.TextSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
        return
    }
    val visibleBacks = minOf(cardCount, maxShown)
    val step = cardWidth * 0.52f
    val cardHeight = cardWidth * 1.45f
    val fanWidth = cardWidth + step * (visibleBacks - 1)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.width(fanWidth).height(cardHeight + 8.dp)) {
            repeat(visibleBacks) { index ->
                val middle = (visibleBacks - 1) / 2f
                PlayingCard(
                    card = CardUi(CardRank.ACE, CardSuit.SPADES, "hidden-hand-$index"),
                    faceUp = false,
                    width = cardWidth,
                    height = cardHeight,
                    modifier = Modifier
                        .offset(x = step * index, y = (kotlin.math.abs(index - middle) * 2f).dp)
                        .graphicsLayer { rotationZ = (index - middle) * 3.5f }
                        .zIndex(index.toFloat())
                )
            }
        }
        Surface(
            modifier = Modifier.size(21.dp),
            shape = RoundedCornerShape(50),
            color = CardBazColors.Obsidian,
            border = BorderStroke(1.dp, CardBazColors.Gold500)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(cardCount.fa(), style = MaterialTheme.typography.labelSmall, color = CardBazColors.Gold300)
            }
        }
    }
}
@Composable
private fun OpponentPanel(
    game: GharatState,
    seat: Seat,
    name: String,
    modifier: Modifier = Modifier,
    cardWidth: Dp,
    stealable: Boolean = false,
    armed: Boolean = false,
    onSteal: (() -> Unit)? = null
) {
    CapturedCardsField(
        cards = game.collections[seat]?.cards.orEmpty(),
        title = name,
        cardWidth = cardWidth,
        modifier = modifier,
        highlighted = game.turn == seat,
        stealable = stealable,
        armed = armed,
        protectedTop = game.collections[seat]?.isTopGroupProtected == true,
        onClick = if (stealable) onSteal else null
    )
}

/** Shows every public captured card as a face-up card from the shared renderer. */
@Composable
private fun CapturedCardsField(
    cards: List<Card>,
    title: String,
    cardWidth: Dp,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
    highlighted: Boolean = false,
    stealable: Boolean = false,
    armed: Boolean = false,
    protectedTop: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val cardHeight = cardWidth * 1.45f
    val scrollState = rememberScrollState()
    LaunchedEffect(cards.lastOrNull()) { scrollState.animateScrollTo(0) }
    val headerColor = if (stealable || armed) CardBazColors.Gold300 else CardBazColors.TextPrimary
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(if (prominent) 8.dp else 5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = if (prominent) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
                    color = headerColor,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CardBazColors.Obsidian,
                    border = BorderStroke(0.8.dp, CardBazColors.Gold500.copy(alpha = 0.8f))
                ) {
                    Text(
                        text = cards.size.fa(),
                        style = MaterialTheme.typography.labelSmall,
                        color = CardBazColors.Gold300,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
            if (cards.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(cardHeight + 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "هنوز کارتی جمع نشده",
                        style = MaterialTheme.typography.labelSmall,
                        color = CardBazColors.TextSecondary,
                        maxLines = 1
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(cardHeight + 8.dp)
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    cards.asReversed().forEachIndexed { index, card ->
                        val isTop = index == 0
                        Box {
                            PlayingCard(
                                card = card.toUi(),
                                width = cardWidth,
                                height = cardHeight,
                                selected = (armed && isTop) || (highlighted && isTop && !prominent),
                                onClick = if (stealable) ({ onClick?.invoke() }) else null
                            )
                            if (protectedTop && isTop) {
                                Surface(
                                    modifier = Modifier.align(Alignment.TopStart).offset(x = (-3).dp, y = (-3).dp),
                                    shape = RoundedCornerShape(50),
                                    color = CardBazColors.Gold500,
                                    border = BorderStroke(1.dp, CardBazColors.Gold300)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "گروه چهارتایی قفل شده",
                                        tint = CardBazColors.Obsidian,
                                        modifier = Modifier.padding(2.dp).size(10.dp)
                                    )
                                }
                            }
                            if (stealable && isTop) {
                                Box(
                                    Modifier.align(Alignment.BottomCenter)
                                        .fillMaxWidth(0.9f)
                                        .height(2.dp)
                                        .background(if (armed) CardBazColors.Gold300 else CardBazColors.Gold500)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (prominent) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(16.dp),
            color = CardBazColors.Obsidian.copy(alpha = 0.84f),
            border = BorderStroke(1.2.dp, CardBazColors.Gold500.copy(alpha = 0.88f)),
            shadowElevation = 7.dp
        ) { content() }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(14.dp),
            color = CardBazColors.Obsidian.copy(alpha = 0.70f),
            border = BorderStroke(
                if (armed) 1.5.dp else 0.8.dp,
                if (stealable || armed) CardBazColors.Gold300 else CardBazColors.Gold900.copy(alpha = 0.72f)
            ),
            shadowElevation = 4.dp
        ) { content() }
    }
}

@Composable
private fun CenterTable(
    game: GharatState,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false
) {
    val bobTransition = rememberInfiniteTransition(label = "center-bob")
    val bob by bobTransition.animateFloat(
        initialValue = -1.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    BoxWithConstraints(modifier) {
        val cardWidth = (maxWidth * 0.18f).coerceIn(60.dp, 78.dp)
        val cardHeight = cardWidth * 1.45f
        val stockWidth = cardWidth * 0.70f
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CollectionPile(
                title = "وسط",
                topCard = game.center.top,
                count = game.center.size,
                cardWidth = cardWidth,
                cardHeight = cardHeight,
                highlighted = false,
                modifier = Modifier.graphicsLayer { translationY = if (reduceMotion) 0f else bob }
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PlayingCard(
                    card = CardUi(CardRank.ACE, CardSuit.SPADES, "stock"),
                    faceUp = false,
                    width = stockWidth,
                    height = stockWidth * 1.45f
                )
                Text(
                    "ذخیره ${game.stockCount.fa()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CardBazColors.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun CollectionPile(
    title: String,
    topCard: Card?,
    count: Int,
    cardWidth: Dp,
    cardHeight: Dp,
    highlighted: Boolean,
    protected: Boolean = false,
    animateLock: Boolean = false,
    modifier: Modifier = Modifier
) {
    val lockPulse = if (protected && animateLock) {
        val transition = rememberInfiniteTransition(label = "lock")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.75f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = tween(1100),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
            ),
            label = "lockPulse"
        ).value
    } else {
        0.55f
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (title.isNotEmpty()) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = CardBazColors.TextSecondary,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
        Box(contentAlignment = Alignment.Center) {
            if (protected) {
                Surface(
                    modifier = Modifier.size(cardWidth + 9.dp, cardHeight + 9.dp),
                    shape = RoundedCornerShape(cardWidth * 0.16f),
                    color = androidx.compose.ui.graphics.Color.Transparent,
                    border = BorderStroke(1.6.dp, CardBazColors.Gold500.copy(alpha = lockPulse))
                ) {}
            }
            if (count == 0 || topCard == null) {
                Surface(
                    modifier = Modifier.size(cardWidth, cardHeight),
                    shape = RoundedCornerShape(cardWidth * 0.11f),
                    color = CardBazColors.Obsidian.copy(alpha = 0.16f),
                    border = BorderStroke(
                        1.dp,
                        if (protected) CardBazColors.Gold500.copy(alpha = 0.8f)
                        else CardBazColors.Gold900.copy(alpha = 0.32f)
                    )
                ) {}
            } else {
                repeat(minOf((count - 1).coerceAtLeast(0), 3)) { index ->
                    PlayingCard(
                        card = CardUi(CardRank.ACE, CardSuit.SPADES, "pile-back-$index"),
                        faceUp = false,
                        width = cardWidth,
                        height = cardHeight,
                        modifier = Modifier.offset(x = (index * 2).dp, y = (-index * 2).dp)
                    )
                }
                PlayingCard(
                    card = topCard.toUi(),
                    width = cardWidth,
                    height = cardHeight,
                    selected = highlighted,
                    modifier = Modifier.zIndex(4f)
                )
            }
            if (protected) {
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).offset(x = (-7).dp, y = (-7).dp),
                    shape = RoundedCornerShape(50),
                    color = CardBazColors.Gold500,
                    border = BorderStroke(1.dp, CardBazColors.Gold300)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "گروه چهارتایی قفل شده",
                        tint = CardBazColors.Obsidian,
                        modifier = Modifier.padding(3.dp).size(10.dp)
                    )
                }
            }
            if (count > 0) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp),
                    shape = RoundedCornerShape(50),
                    color = CardBazColors.Obsidian,
                    border = BorderStroke(1.dp, CardBazColors.Gold500)
                ) {
                    Text(
                        text = count.fa(),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = CardBazColors.Gold300
                    )
                }
            }
        }
    }
}

@Composable
private fun HumanHand(
    cards: List<Card>,
    handSize: Int,
    selectedIds: Set<String>,
    enabled: Boolean,
    onToggle: (Card) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(132.dp)) {
        val layoutCount = maxOf(cards.size, handSize).coerceAtLeast(1)
        val cardWidth = ((maxWidth - 6.dp * (layoutCount - 1)) / layoutCount)
            .coerceIn(54.dp, 84.dp)
        val cardHeight = cardWidth * 1.45f
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val density = LocalDensity.current
            cards.forEach { card ->
                val isSelected = card.id in selectedIds
                val lift by animateFloatAsState(
                    targetValue = if (isSelected) -14f else 0f,
                    animationSpec = tween(170, easing = FastOutSlowInEasing),
                    label = "lift"
                )
                PlayingCard(
                    card = card.toUi(),
                    width = cardWidth,
                    height = cardHeight,
                    selected = isSelected,
                    dimmed = !enabled,
                    onClick = if (enabled) ({ onToggle(card) }) else null,
                    modifier = Modifier.graphicsLayer {
                        translationY = lift * density.density
                    }
                )
            }
        }
    }
}

private data class ResolvedAnchors(
    val center: Offset,
    val stock: Offset,
    val collections: Map<Seat, Offset>,
    val hands: Map<Seat, Offset>
)

@Composable
private fun BoxScope.CaptureAnimationLayer(
    events: List<GharatEvent>,
    serial: Int,
    anchors: ResolvedAnchors,
    playedOnTop: Boolean,
    centerCardWidth: Dp,
    humanSeats: Set<Seat>,
    mainHandCardWidth: Dp,
    modifier: Modifier = Modifier
) {
    if (serial == 0) return
    val played = events.filterIsInstance<GharatEvent.CardPlayed>().lastOrNull()
    val capture = events.filterIsInstance<GharatEvent.CardsCaptured>().lastOrNull()?.capture
    if (played == null && capture == null) return

    val progress = remember(serial) { Animatable(0f) }
    LaunchedEffect(serial) {
        progress.snapTo(0f)
        progress.animateTo(
            1f,
            animationSpec = tween(
                durationMillis = if (capture != null) {
                    GharatMotion.CAPTURE_MS.toInt()
                } else {
                    GharatMotion.PLAY_MS.toInt()
                },
                easing = FastOutSlowInEasing
            )
        )
    }

    Box(modifier) {
        if (played != null) {
            val start = anchors.hands[played.seat] ?: anchors.center
            val end = if (capture != null) {
                anchors.collections[played.seat] ?: anchors.center
            } else {
                anchors.center
            }
            FlyingCard(
                card = played.card,
                faceUp = true,
                start = start,
                end = end,
                startWidth = if (played.seat in humanSeats) mainHandCardWidth else opponentHandCardWidth(played.seat),
                targetWidth = if (capture != null) collectionCardWidth(played.seat) else centerCardWidth,
                onTop = capture != null && playedOnTop,
                progress = progress.value
            )
        }
        if (capture != null) {
            val destination = anchors.collections[capture.capturer] ?: anchors.center
            capture.captures.forEach { captured ->
                val start = when (val source = captured.source) {
                    CaptureSource.Center -> anchors.center
                    is CaptureSource.Collection -> anchors.collections[source.owner] ?: anchors.center
                }
                val sourceWidth = when (val source = captured.source) {
                    CaptureSource.Center -> centerCardWidth
                    is CaptureSource.Collection -> collectionCardWidth(source.owner)
                }
                val visibleFlightCards = captured.cards.takeLast(4)
                visibleFlightCards.forEachIndexed { index, card ->
                    FlyingCard(
                        card = card,
                        faceUp = true,
                        start = start + Offset(index * 3f, -index * 3f),
                        end = destination + Offset(index * 3f, -index * 3f),
                        startWidth = sourceWidth,
                        targetWidth = collectionCardWidth(capture.capturer),
                        progress = progress.value
                    )
                }
            }
            val settle = progress.value
            if (settle < 1f) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(
                        color = CardBazColors.Gold300.copy(alpha = (1f - settle) * 0.5f),
                        radius = 24f + settle * 72f,
                        center = destination,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
                    )
                }
            }
        }
    }
}

private fun collectionCardWidth(seat: Seat): Dp = when (seat) {
    Seat.SOUTH -> 49.dp
    Seat.NORTH -> 50.dp
    Seat.EAST, Seat.WEST -> 46.dp
}

private fun opponentHandCardWidth(seat: Seat): Dp =
    if (seat == Seat.NORTH) 30.dp else 24.dp

@Composable
private fun FlyingCard(
    card: Card,
    faceUp: Boolean,
    start: Offset,
    end: Offset,
    startWidth: Dp,
    targetWidth: Dp,
    onTop: Boolean = false,
    progress: Float
) {
    if (progress >= 1f) return
    val t = progress.coerceIn(0f, 1f)
    val density = LocalDensity.current
    val width = startWidth + (targetWidth - startWidth) * t
    val height = width * 1.45f
    val widthPx = with(density) { width.toPx() }
    val heightPx = with(density) { height.toPx() }
    val arc = with(density) { 74.dp.toPx() } * sin(PI * t).toFloat()
    val x = start.x + (end.x - start.x) * t
    val y = start.y + (end.y - start.y) * t - arc
    PlayingCard(
        card = card.toUi(),
        faceUp = faceUp,
        width = width,
        height = height,
        modifier = Modifier
            .offset {
                IntOffset(
                    (x - widthPx / 2f).roundToInt(),
                    (y - heightPx / 2f).roundToInt()
                )
            }
            .zIndex(if (onTop) 10f else 0f)
            .graphicsLayer {
                alpha = 0.99f
                rotationZ = 10f * sin(PI * t).toFloat() - 8f * t
                rotationY = 8f * sin(PI * t).toFloat()
                scaleX = 1.02f
                scaleY = 1.02f
            }
    )
}

@Composable
private fun BoxScope.DealAnimationLayer(
    events: List<GharatEvent>,
    serial: Int,
    anchors: ResolvedAnchors,
    humanSeats: Set<Seat>,
    handSize: Int,
    mainHandCardWidth: Dp,
    modifier: Modifier = Modifier
) {
    if (serial == 0) return
    if (!events.any { it is GharatEvent.CardsDealt }) return
    val order = anchors.hands.keys.toList()
    if (order.isEmpty() || handSize <= 0) return
    val stagger = 110
    val flight = 480
    val total = order.size * handSize * stagger + flight
    val progress = remember(serial) { Animatable(0f) }
    LaunchedEffect(serial) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(total, easing = LinearEasing))
    }
    val elapsed = progress.value * total
    val density = LocalDensity.current
    val sourceCardWidth = 46.dp
    val dealArcPx = with(density) { 46.dp.toPx() }
    Box(modifier) {
        order.forEachIndexed { seatIndex, seat ->
            val handAnchor = anchors.hands.getValue(seat)
            val handStep = if (seat in humanSeats) mainHandCardWidth + 6.dp else opponentHandCardWidth(seat) * 0.52f
            val handStepPx = with(density) { handStep.toPx() }
            for (round in 0 until handSize) {
                val index = round * order.size + seatIndex
                val startAt = index * stagger
                val fanOffsetPx = (round - (handSize - 1) / 2f) * handStepPx
                val target = Offset(handAnchor.x + fanOffsetPx, handAnchor.y)
                if (elapsed < startAt) continue
                val t = ((elapsed - startAt) / flight.toFloat()).coerceIn(0f, 1f)
                if (t >= 1f) continue
                val from = anchors.stock
                val arc = sin(PI * t).toFloat() * dealArcPx
                val x = from.x + (target.x - from.x) * t
                val y = from.y + (target.y - from.y) * t - arc
                val endWidth = when {
                    seat in humanSeats -> mainHandCardWidth
                    else -> opponentHandCardWidth(seat)
                }
                val cardWidth = sourceCardWidth + (endWidth - sourceCardWidth) * t
                val cardHeight = cardWidth * 1.45f
                val cardWidthPx = with(density) { cardWidth.toPx() }
                val cardHeightPx = with(density) { cardHeight.toPx() }
                PlayingCard(
                    card = CardUi(CardRank.ACE, CardSuit.SPADES, "deal-$seat-$index"),
                    faceUp = false,
                    width = cardWidth,
                    height = cardHeight,
                    modifier = Modifier
                        .offset { IntOffset((x - cardWidthPx / 2f).roundToInt(), (y - cardHeightPx / 2f).roundToInt()) }
                        .graphicsLayer {
                            rotationZ = (1f - t) * 14f
                            rotationY = 8f * sin(PI * t).toFloat()
                            scaleX = 0.92f + 0.08f * t
                            scaleY = 0.92f + 0.08f * t
                        }
                )
            }
        }
    }
}

@Composable
private fun RoundReportDialog(
    game: GharatState,
    onNextRound: () -> Unit,
    onExit: () -> Unit,
    label: (Seat) -> String
) {
    Dialog(onDismissRequest = {}) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.88f),
            shape = RoundedCornerShape(26.dp),
            color = CardBazColors.Surface,
            border = BorderStroke(1.dp, CardBazColors.Gold700)
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "پایان دور ${game.round.fa()}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = CardBazColors.Gold300
                )
                Text(
                    "کارت‌های باقی‌مانده در وسط امتیاز ندارند.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CardBazColors.TextSecondary
                )
                game.activeSeats.forEach { seat ->
                    GlassPanel(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = label(seat),
                            style = MaterialTheme.typography.titleMedium,
                            color = CardBazColors.Gold300
                        )
                        Text(
                            text = "${game.collections[seat]?.size?.fa() ?: "۰"} کارت • ${game.roundPoints[seat]?.fa() ?: "۰"} امتیاز",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = collectionBreakdown(game, seat),
                            style = MaterialTheme.typography.bodySmall,
                            color = CardBazColors.TextSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Text(
                            text = "مجموع مسابقه: ${game.matchPoints[seat]?.fa() ?: "۰"}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                CardBazPrimaryButton("دور بعد", onNextRound)
                CardBazSecondaryButton("بازگشت به خانه", onExit)
            }
        }
    }
}

@Composable
private fun MatchReportDialog(
    game: GharatState,
    humanSeats: Set<Seat>,
    onRestart: () -> Unit,
    onExit: () -> Unit,
    label: (Seat) -> String
) {
    val winners = game.winner.orEmpty()
    val humanWon = winners.any { it in humanSeats }
    Dialog(onDismissRequest = {}) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = CardBazColors.Surface,
            border = BorderStroke(1.dp, CardBazColors.Gold500)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (humanWon) "پیروزی!" else "پایان بازی",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CardBazColors.Gold300
                )
                Text(
                    text = winners.joinToString(" و ") { label(it) },
                    style = MaterialTheme.typography.titleMedium
                )
                GoldDivider()
                game.activeSeats.forEach { seat ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label(seat), color = CardBazColors.TextSecondary)
                        Text(game.matchPoints[seat]?.fa() ?: "۰", color = CardBazColors.TextPrimary)
                    }
                }
                CardBazPrimaryButton("بازی مجدد", onRestart)
                CardBazSecondaryButton("بازگشت به خانه", onExit)
            }
        }
    }
}

private fun collectionBreakdown(game: GharatState, seat: Seat): String {
    val cards = game.collections[seat]?.cards.orEmpty()
    if (cards.isEmpty()) return "کارتی جمع‌آوری نشده"
    return cards
        .groupBy { it.rank }
        .toSortedMap(compareByDescending { it.order })
        .entries
        .joinToString("، ") { (rank, group) ->
            "${rank.shortLabel()}×${group.size.fa()} = ${group.sumOf { game.rules.cardPoints.getValue(it.rank) }.fa()}"
        }
}

/** Rank notation follows the card faces: standard international labels. */
private fun Rank.shortLabel(): String = when (this) {
    Rank.TWO -> "2"
    Rank.THREE -> "3"
    Rank.FOUR -> "4"
    Rank.FIVE -> "5"
    Rank.SIX -> "6"
    Rank.SEVEN -> "7"
    Rank.EIGHT -> "8"
    Rank.NINE -> "9"
    Rank.TEN -> "10"
    Rank.JACK -> "J"
    Rank.QUEEN -> "Q"
    Rank.KING -> "K"
    Rank.ACE -> "A"
}

private fun Seat.numberFa(game: GharatState): String =
    (game.activeSeats.indexOf(this) + 1).fa()

private fun seatName(seat: Seat, rules: GharatRules): String = when (seat) {
    Seat.SOUTH -> "شما"
    Seat.NORTH -> if (rules.teamMode) "هم‌تیمی" else "حریف روبه‌رو"
    Seat.EAST -> if (rules.teamMode) "حریف راست" else "حریف"
    Seat.WEST -> if (rules.teamMode) "حریف چپ" else "حریف"
}

private fun Card.toUi(): CardUi = CardUi(
    rank = CardRank.valueOf(rank.name),
    suit = CardSuit.valueOf(suit.name),
    id = id
)
