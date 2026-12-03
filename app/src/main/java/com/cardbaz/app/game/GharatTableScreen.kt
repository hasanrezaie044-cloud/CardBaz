package com.cardbaz.app.game

import android.app.Application
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.cardbaz.core.designsystem.PlayerAvatar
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
    onExit: () -> Unit
) {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: GharatViewModel = viewModel(
        factory = GharatViewModelFactory(application, rules, difficulty, resume)
    )
    val ui by viewModel.state.collectAsStateWithLifecycle()
    GharatTable(
        ui = ui,
        onPlay = viewModel::playCard,
        onPlayPair = viewModel::playPair,
        onNextRound = viewModel::startNextRound,
        onRestart = viewModel::restart,
        onExit = onExit
    )
}

@Composable
private fun GharatTable(
    ui: GharatUiState,
    onPlay: (Card) -> Unit,
    onPlayPair: (Card, Card) -> Unit,
    onNextRound: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    val game = ui.game
    val human = ui.humanSeat
    var selected by remember(game.round, game.turn) { mutableStateOf<Card?>(null) }
    val anchors = rememberTableAnchors(game.rules)
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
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
        val capture = ui.lastEvents.any { it is GharatEvent.CardsCaptured }
        delay(if (capture) GharatMotion.CAPTURE_MS else GharatMotion.PLAY_MS)
        inputLocked = false
    }

    // ---- drag & drop state ----
    var dragCard by remember { mutableStateOf<Card?>(null) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    var returnFlight by remember { mutableStateOf<Pair<Card, Offset>?>(null) }
    val dropRects = remember { mutableStateMapOf<String, Rect>() }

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
            val won = human in game.winner.orEmpty()
            GameAudio.play(if (won) CardBazSfx.RoundWin else CardBazSfx.RoundLose)
        } else if (events.any { it is GharatEvent.RoundScored }) {
            val points = game.roundPoints
            val won = (points[human] ?: 0) >= (points.values.maxOrNull() ?: 0)
            GameAudio.play(if (won) CardBazSfx.RoundWin else CardBazSfx.RoundLose)
        }
    }

    CardBazBackground {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val width = constraints.maxWidth.toFloat()
            val height = constraints.maxHeight.toFloat()
            val resolvedAnchors = anchors.resolve(width, height)
            val zoneInflate = with(density) { 22.dp.toPx() }
            fun zoneRectFor(key: String): Rect? = dropRects[key]?.let {
                Rect(it.left - zoneInflate, it.top - zoneInflate, it.right + zoneInflate, it.bottom + zoneInflate)
            }
            val handCards = game.hands[human].orEmpty()
            val dragActive = dragCard != null &&
                game.phase == Phase.PLAYER_TURN &&
                game.turn == human &&
                !inputLocked
            val zones: List<Pair<DropTarget, Rect>> = if (dragActive) {
                val dragged = requireNotNull(dragCard)
                buildList {
                    zoneRectFor("center")?.let { add(DropTarget.Center to it) }
                    game.activeSeats.filter { it != human }.forEach { seat ->
                        val pile = game.collections[seat]
                        if (pile?.top?.rank == dragged.rank &&
                            !pile.isTopGroupProtected &&
                            game.rules.canCaptureCollection(human, seat)
                        ) {
                            zoneRectFor("seat-${seat.name}")?.let { add(DropTarget.Steal(seat) to it) }
                        }
                    }
                    val twin = handCards.firstOrNull { it.rank == dragged.rank && it != dragged }
                    if (twin != null) {
                        zoneRectFor("own")?.let { add(DropTarget.OwnPair(twin) to it) }
                    }
                }
            } else {
                emptyList()
            }
            val hovered = zones.firstOrNull { it.second.contains(dragPos) }

            TableFelt()

            GharatTopBar(
                game = game,
                onBack = onExit,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            val opponents = game.activeSeats.filter { it != human }
            if (Seat.NORTH in opponents) {
                OpponentPanel(
                    game = game,
                    seat = Seat.NORTH,
                    reduceMotion = reduceMotion,
                    reportBounds = { dropRects["seat-NORTH"] = it },
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 74.dp)
                )
            }
            if (Seat.WEST in opponents) {
                OpponentPanel(
                    game = game,
                    seat = Seat.WEST,
                    reduceMotion = reduceMotion,
                    reportBounds = { dropRects["seat-WEST"] = it },
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).offset(y = (-40).dp)
                )
            }
            if (Seat.EAST in opponents) {
                OpponentPanel(
                    game = game,
                    seat = Seat.EAST,
                    reduceMotion = reduceMotion,
                    reportBounds = { dropRects["seat-EAST"] = it },
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp).offset(y = (-40).dp)
                )
            }

            CenterTable(
                game = game,
                reportBounds = { dropRects["center"] = it },
                modifier = Modifier.align(Alignment.Center).offset(y = (-38).dp)
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 196.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CollectionPile(
                    title = "دستهٔ شما",
                    topCard = game.collections[human]?.top,
                    count = game.collections[human]?.size ?: 0,
                    cardWidth = 52.dp,
                    cardHeight = 76.dp,
                    highlighted = game.turn == human,
                    protected = game.collections[human]?.isTopGroupProtected == true,
                    animateLock = !reduceMotion,
                    reportBounds = { dropRects["own"] = it }
                )
                Text(
                    text = "امتیاز این دور: ${(game.roundPoints[human] ?: 0).fa()}  •  مجموع: ${(game.matchPoints[human] ?: 0).fa()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = CardBazColors.Gold300,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            val status = when {
                ui.restored -> "بازی ذخیره‌شده ادامه یافت"
                ui.message != null -> ui.message.orEmpty()
                game.turn == human -> "نوبت شما"
                else -> "نوبت ${seatName(game.turn, game.rules)}"
            }
            StatusPill(
                text = status,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp),
                color = if (game.turn == human) CardBazColors.Gold300 else CardBazColors.Emerald300
            )
            if (ui.aiThinking) {
                StatusPill(
                    text = "حریف در حال فکر کردن…",
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 104.dp),
                    color = CardBazColors.Emerald300
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HumanHand(
                    cards = handCards,
                    selected = selected,
                    dragged = dragCard,
                    enabled = !inputLocked &&
                        game.phase == Phase.PLAYER_TURN &&
                        game.turn == human,
                    onSelect = { selected = it },
                    onDragStart = { card, pos ->
                        dragCard = card
                        dragPos = pos
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        GameAudio.play(CardBazSfx.Pickup)
                    },
                    onDragMove = { dragPos = it },
                    onDragEnd = {
                        val card = dragCard
                        dragCard = null
                        if (card == null) return@HumanHand
                        when (val target = hovered?.first) {
                            DropTarget.Center -> onPlay(card)
                            is DropTarget.Steal -> onPlay(card)
                            is DropTarget.OwnPair -> onPlayPair(card, target.twin)
                            null -> returnFlight = card to dragPos
                        }
                    }
                )
                Spacer(Modifier.height(6.dp))
                CardBazPrimaryButton(
                    text = if (selected == null) "یک کارت انتخاب کنید" else "بازی کارت",
                    onClick = { selected?.let(onPlay) },
                    enabled = selected != null &&
                        !inputLocked &&
                        game.phase == Phase.PLAYER_TURN &&
                        game.turn == human,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
            }

            if (!reduceMotion) {
                CaptureAnimationLayer(
                    events = ui.lastEvents,
                    serial = ui.actionSerial,
                    anchors = resolvedAnchors,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (dragActive && dragCard != null) {
                DropZoneLayer(
                    zones = zones,
                    hovered = hovered?.second,
                    modifier = Modifier.fillMaxSize()
                )
                val card = requireNotNull(dragCard)
                val cardW = with(density) { 78.dp.toPx() }
                val cardH = with(density) { 112.dp.toPx() }
                PlayingCard(
                    card = card.toUi(),
                    width = 78.dp,
                    height = 112.dp,
                    selected = true,
                    modifier = Modifier
                        .offset { IntOffset((dragPos.x - cardW / 2).roundToInt(), (dragPos.y - cardH / 2).roundToInt()) }
                        .graphicsLayer {
                            scaleX = 1.08f
                            scaleY = 1.08f
                            rotationZ = -3f
                            shadowElevation = 26f
                        }
                )
            }
            returnFlight?.let { flight ->
                ReturnFlightCard(
                    card = flight.first,
                    start = flight.second,
                    end = resolvedAnchors.hands[human] ?: resolvedAnchors.center,
                    onDone = { returnFlight = null }
                )
            }

            if (game.phase == Phase.ROUND_OVER) {
                RoundReportDialog(game = game, onNextRound = onNextRound, onExit = onExit)
            }
            if (game.phase == Phase.MATCH_OVER) {
                MatchReportDialog(
                    game = game,
                    humanSeat = human,
                    onRestart = onRestart,
                    onExit = onExit
                )
            }
        }
    }
}

@Composable
private fun TableFelt() {
    Box(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 74.dp)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(
                            CardBazColors.Emerald700.copy(alpha = 0.92f),
                            CardBazColors.Emerald900,
                            CardBazColors.Emerald950
                        )
                    ),
                    RoundedCornerShape(44.dp)
                )
                .border(2.2.dp, CardBazColors.Gold900.copy(alpha = 0.85f), RoundedCornerShape(44.dp))
        )
        Box(
            Modifier
                .fillMaxSize()
                .padding(7.dp)
                .border(1.dp, CardBazColors.Gold500.copy(alpha = 0.55f), RoundedCornerShape(38.dp))
        )
        Canvas(Modifier.fillMaxSize().padding(7.dp)) {
            val inset = 26f
            val arc = 64f
            val gold = CardBazColors.Gold500.copy(alpha = 0.8f)
            val corners = listOf(
                androidx.compose.ui.geometry.Offset(inset, inset) to 0f,
                androidx.compose.ui.geometry.Offset(size.width - inset, inset) to 90f,
                androidx.compose.ui.geometry.Offset(size.width - inset, size.height - inset) to 180f,
                androidx.compose.ui.geometry.Offset(inset, size.height - inset) to 270f
            )
            corners.forEach { (corner, startAngle) ->
                drawArc(
                    color = gold,
                    startAngle = startAngle,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = corner - androidx.compose.ui.geometry.Offset(arc / 2, arc / 2),
                    size = androidx.compose.ui.geometry.Size(arc, arc),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.4f)
                )
                drawCircle(
                    color = gold,
                    radius = 3.4f,
                    center = corner + androidx.compose.ui.geometry.Offset(0f, 0f)
                )
            }
        }
    }
}

@Composable
private fun GharatTopBar(
    game: GharatState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت", tint = CardBazColors.Gold300)
        }
        Column(Modifier.weight(1f)) {
            Text("غارت", style = MaterialTheme.typography.titleLarge, color = CardBazColors.Gold300)
            Text(
                "دور ${game.round.fa()} • هدف ${game.rules.targetScore.fa()}",
                style = MaterialTheme.typography.bodySmall,
                color = CardBazColors.TextSecondary
            )
        }
        StatusPill("دسته: ${game.stockCount.fa()}", color = CardBazColors.Emerald300)
    }
}

@Composable
private fun OpponentPanel(
    game: GharatState,
    seat: Seat,
    reduceMotion: Boolean,
    reportBounds: ((Rect) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.width(106.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PlayerAvatar(
            label = seatSymbol(seat),
            active = game.turn == seat,
            size = 42.dp
        )
        Text(
            text = seatName(seat, game.rules),
            style = MaterialTheme.typography.labelSmall,
            color = CardBazColors.TextPrimary,
            maxLines = 1
        )
        Text(
            text = "${game.matchPoints[seat]?.fa() ?: "۰"} امتیاز",
            style = MaterialTheme.typography.labelSmall,
            color = CardBazColors.Gold300
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            CardBackStack(count = game.hands[seat]?.size ?: 0, width = 30.dp, height = 44.dp)
            Spacer(Modifier.width(5.dp))
            CollectionPile(
                title = "",
                topCard = game.collections[seat]?.top,
                count = game.collections[seat]?.size ?: 0,
                cardWidth = 38.dp,
                cardHeight = 56.dp,
                highlighted = game.turn == seat,
                protected = game.collections[seat]?.isTopGroupProtected == true,
                animateLock = !reduceMotion,
                reportBounds = reportBounds
            )
        }
    }
}

@Composable
private fun CenterTable(
    game: GharatState,
    reportBounds: ((Rect) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CollectionPile(
            title = "وسط",
            topCard = game.center.top,
            count = game.center.size,
            cardWidth = 58.dp,
            cardHeight = 84.dp,
            highlighted = false,
            reportBounds = reportBounds
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PlayingCard(
                card = CardUi(CardRank.ACE, CardSuit.SPADES, "stock"),
                faceUp = false,
                width = 46.dp,
                height = 68.dp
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
    reportBounds: ((Rect) -> Unit)? = null,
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
        Box(
            modifier = Modifier.onGloballyPositioned { coords ->
                reportBounds?.invoke(coords.boundsInRoot())
            },
            contentAlignment = Alignment.Center
        ) {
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
                    color = CardBazColors.Obsidian.copy(alpha = 0.28f),
                    border = BorderStroke(
                        1.dp,
                        if (protected) CardBazColors.Gold500.copy(alpha = 0.8f)
                        else CardBazColors.Gold900.copy(alpha = 0.55f)
                    )
                ) {}
            } else {
                PlayingCard(
                    card = topCard.toUi(),
                    width = cardWidth,
                    height = cardHeight,
                    selected = highlighted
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
private fun CardBackStack(
    count: Int,
    width: Dp,
    height: Dp
) {
    Box(contentAlignment = Alignment.Center) {
        if (count == 0) {
            Spacer(Modifier.size(width, height))
        } else {
            repeat(minOf(count, 3)) { index ->
                PlayingCard(
                    card = CardUi(CardRank.ACE, CardSuit.SPADES, "back-$index"),
                    faceUp = false,
                    width = width,
                    height = height,
                    modifier = Modifier.offset(x = (index * 2).dp, y = (-index * 2).dp)
                )
            }
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp),
                shape = RoundedCornerShape(50),
                color = CardBazColors.Obsidian,
                border = BorderStroke(1.dp, CardBazColors.Gold500)
            ) {
                Text(
                    count.fa(),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = CardBazColors.Gold300
                )
            }
        }
    }
}

@Composable
private fun HumanHand(
    cards: List<Card>,
    selected: Card?,
    dragged: Card?,
    enabled: Boolean,
    onSelect: (Card) -> Unit,
    onDragStart: (Card, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(126.dp)) {
        val cardWidth = ((maxWidth - 56.dp) / 4).coerceAtMost(82.dp)
        val cardHeight = cardWidth * 1.42f
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            cards.forEach { card ->
                val isSelected = card == selected
                val isDragged = card == dragged
                var rootOffset by remember { mutableStateOf(Offset.Zero) }
                Box {
                    PlayingCard(
                        card = card.toUi(),
                        width = cardWidth,
                        height = cardHeight,
                        selected = isSelected,
                        dimmed = !enabled,
                        onClick = if (enabled) ({ onSelect(card) }) else null,
                        modifier = Modifier
                            .onGloballyPositioned { rootOffset = it.positionInRoot() }
                            .graphicsLayer {
                                translationY = if (isSelected) -14f else 0f
                                alpha = if (isDragged) 0.25f else 1f
                            }
                            .then(
                                if (enabled) {
                                    Modifier.pointerInput(card, enabled) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { offset ->
                                                onDragStart(card, rootOffset + offset)
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                onDragMove(rootOffset + change.position)
                                            },
                                            onDragEnd = { onDragEnd() },
                                            onDragCancel = { onDragEnd() }
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    )
                    if (isDragged) {
                        Box(
                            Modifier
                                .size(cardWidth, cardHeight)
                                .background(
                                    CardBazColors.Obsidian.copy(alpha = 0.3f),
                                    RoundedCornerShape(cardWidth * 0.11f)
                                )
                                .border(
                                    1.4.dp,
                                    CardBazColors.Gold500.copy(alpha = 0.65f),
                                    RoundedCornerShape(cardWidth * 0.11f)
                                )
                        )
                    }
                }
            }
        }
    }
}

private sealed interface DropTarget {
    data object Center : DropTarget
    data class Steal(val seat: Seat) : DropTarget
    data class OwnPair(val twin: Card) : DropTarget
}

@Composable
private fun DropZoneLayer(
    zones: List<Pair<DropTarget, Rect>>,
    hovered: Rect?,
    modifier: Modifier = Modifier
) {
    Box(modifier) {
        zones.forEach { (_, rect) ->
            val isHover = rect == hovered
            Box(
                Modifier
                    .offset {
                        IntOffset(rect.left.roundToInt(), rect.top.roundToInt())
                    }
                    .size(
                        with(androidx.compose.ui.platform.LocalDensity.current) { rect.width.toDp() },
                        with(androidx.compose.ui.platform.LocalDensity.current) { rect.height.toDp() }
                    )
                    .background(
                        if (isHover) CardBazColors.Gold500.copy(alpha = 0.14f)
                        else CardBazColors.Gold500.copy(alpha = 0.05f),
                        RoundedCornerShape(20.dp)
                    )
                    .border(
                        width = if (isHover) 2.4.dp else 1.2.dp,
                        color = if (isHover) CardBazColors.Gold300 else CardBazColors.Gold500.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(20.dp)
                    ),
                contentAlignment = Alignment.TopCenter
            ) {
                if (isHover) {
                    Text(
                        text = "رها کنید",
                        style = MaterialTheme.typography.labelSmall,
                        color = CardBazColors.Gold300,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReturnFlightCard(
    card: Card,
    start: Offset,
    end: Offset,
    onDone: () -> Unit
) {
    val progress = remember(card, start) { Animatable(0f) }
    LaunchedEffect(card, start) {
        progress.animateTo(1f, animationSpec = tween(200, easing = FastOutSlowInEasing))
        onDone()
    }
    FlyingCard(card = card, start = start, end = end, progress = progress.value)
}

private data class TableAnchorSpec(
    val center: Offset,
    val collections: Map<Seat, Offset>,
    val hands: Map<Seat, Offset>
) {
    fun resolve(width: Float, height: Float): ResolvedAnchors = ResolvedAnchors(
        center = Offset(center.x * width, center.y * height),
        collections = collections.mapValues { Offset(it.value.x * width, it.value.y * height) },
        hands = hands.mapValues { Offset(it.value.x * width, it.value.y * height) }
    )
}

private data class ResolvedAnchors(
    val center: Offset,
    val collections: Map<Seat, Offset>,
    val hands: Map<Seat, Offset>
)

@Composable
private fun rememberTableAnchors(rules: GharatRules): TableAnchorSpec =
    remember(rules.playerCount) {
        TableAnchorSpec(
            center = Offset(0.5f, 0.43f),
            collections = mapOf(
                Seat.SOUTH to Offset(0.5f, 0.72f),
                Seat.NORTH to Offset(0.5f, 0.24f),
                Seat.EAST to Offset(0.78f, 0.43f),
                Seat.WEST to Offset(0.22f, 0.43f)
            ),
            hands = mapOf(
                Seat.SOUTH to Offset(0.5f, 0.90f),
                Seat.NORTH to Offset(0.5f, 0.12f),
                Seat.EAST to Offset(0.90f, 0.43f),
                Seat.WEST to Offset(0.10f, 0.43f)
            )
        )
    }

@Composable
private fun BoxScope.CaptureAnimationLayer(
    events: List<GharatEvent>,
    serial: Int,
    anchors: ResolvedAnchors,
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
            FlyingCard(card = played.card, start = start, end = end, progress = progress.value)
        }
        if (capture != null) {
            val destination = anchors.collections[capture.capturer] ?: anchors.center
            capture.captures.forEach { captured ->
                val start = when (val source = captured.source) {
                    CaptureSource.Center -> anchors.center
                    is CaptureSource.Collection -> anchors.collections[source.owner] ?: anchors.center
                }
                captured.cards.take(8).forEachIndexed { index, card ->
                    FlyingCard(
                        card = card,
                        start = start + Offset(index * 2f, -index * 2f),
                        end = destination,
                        progress = progress.value
                    )
                }
            }
        }
    }
}

@Composable
private fun FlyingCard(
    card: Card,
    start: Offset,
    end: Offset,
    progress: Float
) {
    if (progress >= 1f) return
    val t = progress.coerceIn(0f, 1f)
    val arc = sin(PI * t).toFloat() * 90f
    val x = start.x + (end.x - start.x) * t
    val y = start.y + (end.y - start.y) * t - arc
    PlayingCard(
        card = card.toUi(),
        width = 48.dp,
        height = 70.dp,
        modifier = Modifier
            .offset {
                IntOffset(
                    (x - 48f).roundToInt(),
                    (y - 70f).roundToInt()
                )
            }
            .graphicsLayer {
                alpha = 0.96f
                rotationZ = (1f - t) * -8f
            }
    )
}

@Composable
private fun RoundReportDialog(
    game: GharatState,
    onNextRound: () -> Unit,
    onExit: () -> Unit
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
                            text = seatName(seat, game.rules),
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
    humanSeat: Seat,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    val winners = game.winner.orEmpty()
    val humanWon = humanSeat in winners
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
                    text = winners.joinToString(" و ") { seatName(it, game.rules) },
                    style = MaterialTheme.typography.titleMedium
                )
                GoldDivider()
                game.activeSeats.forEach { seat ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(seatName(seat, game.rules), color = CardBazColors.TextSecondary)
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

private fun seatName(seat: Seat, rules: GharatRules): String = when (seat) {
    Seat.SOUTH -> "شما"
    Seat.NORTH -> if (rules.teamMode) "هم‌تیمی" else "حریف روبه‌رو"
    Seat.EAST -> if (rules.teamMode) "حریف راست" else "حریف"
    Seat.WEST -> if (rules.teamMode) "حریف چپ" else "حریف"
}

private fun seatSymbol(seat: Seat): String = when (seat) {
    Seat.SOUTH -> "ش"
    Seat.NORTH -> "هـ"
    Seat.EAST -> "ر"
    Seat.WEST -> "چ"
}

private fun Card.toUi(): CardUi = CardUi(
    rank = CardRank.valueOf(rank.name),
    suit = CardSuit.valueOf(suit.name),
    id = id
)
