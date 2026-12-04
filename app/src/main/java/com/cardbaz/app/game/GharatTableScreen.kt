package com.cardbaz.app.game

import android.app.Application
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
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
        val capture = ui.lastEvents.any { it is GharatEvent.CardsCaptured }
        delay(if (capture) GharatMotion.CAPTURE_MS else GharatMotion.PLAY_MS)
        inputLocked = false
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
            val width = constraints.maxWidth.toFloat()
            val height = constraints.maxHeight.toFloat()
            val order = generateSequence(game.turn) { game.rules.nextSeat(it) }
                .take(game.activeSeats.size)
                .toList()
            val slots = when (game.activeSeats.size) {
                2 -> listOf(0, 2)
                3 -> listOf(0, 1, 2)
                else -> listOf(0, 1, 2, 3)
            }
            val collectionSlots = listOf(
                Offset(0.5f, 0.585f),
                Offset(0.84f, 0.36f),
                Offset(0.5f, 0.20f),
                Offset(0.16f, 0.36f)
            )
            val handSlots = listOf(
                Offset(0.5f, 0.90f),
                Offset(0.94f, 0.36f),
                Offset(0.5f, 0.09f),
                Offset(0.06f, 0.36f)
            )
            val resolvedAnchors = ResolvedAnchors(
                center = Offset(0.5f * width, 0.36f * height),
                collections = order.mapIndexed { index, seat ->
                    seat to collectionSlots[slots[index]].let { Offset(it.x * width, it.y * height) }
                }.toMap(),
                hands = order.mapIndexed { index, seat ->
                    seat to handSlots[slots[index]].let { Offset(it.x * width, it.y * height) }
                }.toMap()
            )
            TableFelt()

            GharatTopBar(
                game = game,
                onBack = onExit,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height(84.dp))
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val waiting = ui.aiThinking ||
                        (game.phase == Phase.PLAYER_TURN && game.turn !in humanSeats)
                    if (waiting) {
                        HourglassIndicator(
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp),
                            reduceMotion = reduceMotion
                        )
                    }
                    order.drop(1).forEachIndexed { index, seat ->
                        val panelModifier = when (slots[index + 1]) {
                            2 -> Modifier.align(Alignment.TopCenter).padding(top = 30.dp)
                            1 -> Modifier.align(Alignment.CenterStart).padding(start = 4.dp).offset(y = (-40).dp)
                            else -> Modifier.align(Alignment.CenterEnd).padding(end = 4.dp).offset(y = (-40).dp)
                        }
                        OpponentPanel(
                            game = game,
                            seat = seat,
                            name = label(seat),
                            reduceMotion = reduceMotion,
                            modifier = panelModifier
                        )
                    }

                    CenterTable(
                        game = game,
                        modifier = Modifier.align(Alignment.Center)
                    )

                    CollectionPile(
                        title = if (turnSeat in humanSeats) "دست من" else "دست ${label(turnSeat)}",
                        topCard = game.collections[turnSeat]?.top,
                        count = game.collections[turnSeat]?.size ?: 0,
                        cardWidth = 52.dp,
                        cardHeight = 76.dp,
                        highlighted = true,
                        protected = game.collections[turnSeat]?.isTopGroupProtected == true,
                        animateLock = !reduceMotion,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (viewer != null) {
                            "امتیاز این دور: ${(game.roundPoints[viewer] ?: 0).fa()}  •  مجموع: ${(game.matchPoints[viewer] ?: 0).fa()}"
                        } else {
                            "نوبت ${label(turnSeat)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = CardBazColors.Gold300,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    val selection = handCards.filter { it.id in selectedIds }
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
                    Spacer(Modifier.height(6.dp))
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
                        Spacer(Modifier.height(6.dp))
                    }
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CardBazPrimaryButton(
                            text = "بازی به وسط",
                            onClick = { onPlay(selection.first()) },
                            enabled = canAct && selection.size == 1,
                            modifier = Modifier.weight(1f)
                        )
                        CardBazPrimaryButton(
                            text = "دست من",
                            onClick = { onPlayGroup(selection) },
                            enabled = canAct && groupOk,
                            modifier = Modifier.weight(1f)
                        )
                        PassTurnButton(
                            enabled = canAct && game.extraTurn,
                            onClick = onPassTurn
                        )
                    }
                    Text(
                        text = when {
                            selection.size >= 2 && !sameRank -> "فقط کارت‌های هم‌رتبه با هم قابل بازی‌اند"
                            else -> "یک کارت: وسط یا غارت • هم‌رتبه‌ها: دست من • پس از امتیاز نوبت شماست؛ ساعت شنی = رد نوبت"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = CardBazColors.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            if (!reduceMotion) {
                CaptureAnimationLayer(
                    events = ui.lastEvents,
                    serial = ui.actionSerial,
                    anchors = resolvedAnchors,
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
private fun TableFelt() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val top = h * 0.105f
        val bottom = h * 0.615f
        val topHalf = w * 0.355f
        val botHalf = w * 0.475f

        fun trapezoid(grow: Float, dropTop: Float, liftBottom: Float): Path = Path().apply {
            moveTo(cx - topHalf - grow, top - dropTop)
            lineTo(cx + topHalf + grow, top - dropTop)
            lineTo(cx + botHalf + grow * 1.2f, bottom + liftBottom)
            lineTo(cx - botHalf - grow * 1.2f, bottom + liftBottom)
            close()
        }

        drawPath(
            trapezoid(grow = 10f, dropTop = 8f, liftBottom = 10f),
            Brush.linearGradient(
                listOf(Color(0xFF6B4629), Color(0xFF3A2415), Color(0xFF5A3A22)),
                start = Offset(0f, top),
                end = Offset(0f, bottom)
            )
        )
        val feltPath = trapezoid(grow = 0f, dropTop = 0f, liftBottom = 0f)
        val center = Offset(cx, (top + bottom) / 2f)
        drawPath(
            feltPath,
            Brush.radialGradient(
                colors = listOf(
                    CardBazColors.Emerald700.copy(alpha = 0.95f),
                    CardBazColors.Emerald900,
                    CardBazColors.Emerald950
                ),
                center = center,
                radius = botHalf * 1.25f
            )
        )
        drawPath(
            trapezoid(grow = -20f, dropTop = -14f, liftBottom = -14f),
            CardBazColors.Gold500.copy(alpha = 0.75f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2f)
        )

        val r = (bottom - top) * 0.26f
        val watermark = Color(0x2E0E6B57)
        for (rotation in listOf(0f, 45f)) {
            val square = Path()
            for (i in 0 until 4) {
                val angle = Math.toRadians((rotation + i * 90.0 + 45.0)).toFloat()
                val point = Offset(
                    center.x + r * kotlin.math.cos(angle),
                    center.y + r * 0.62f * kotlin.math.sin(angle)
                )
                if (i == 0) square.moveTo(point.x, point.y) else square.lineTo(point.x, point.y)
            }
            square.close()
            drawPath(square, watermark)
        }
    }
}
@Composable
private fun HourglassIndicator(
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false,
    dimmed: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "hourglass")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "sand"
    )
    Canvas(modifier.size(30.dp)) {
        val p = if (reduceMotion) 0.5f else progress
        val s = size.width
        val gold = if (dimmed) {
            CardBazColors.TextSecondary.copy(alpha = 0.5f)
        } else {
            CardBazColors.Gold300
        }
        drawLine(gold, Offset(2f, 2f), Offset(s - 2f, 2f), strokeWidth = 3f)
        drawLine(gold, Offset(2f, s - 2f), Offset(s - 2f, s - 2f), strokeWidth = 3f)
        drawLine(gold, Offset(5f, 3f), Offset(s / 2, s / 2), strokeWidth = 2f)
        drawLine(gold, Offset(s - 5f, 3f), Offset(s / 2, s / 2), strokeWidth = 2f)
        drawLine(gold, Offset(5f, s - 3f), Offset(s / 2, s / 2), strokeWidth = 2f)
        drawLine(gold, Offset(s - 5f, s - 3f), Offset(s / 2, s / 2), strokeWidth = 2f)
        val sand = if (dimmed) {
            CardBazColors.TextSecondary.copy(alpha = 0.4f)
        } else {
            CardBazColors.Gold500.copy(alpha = 0.85f)
        }
        val topHeight = (s / 2 - 7f) * (1f - p)
        drawPath(
            Path().apply {
                moveTo(s * 0.24f, 5f)
                lineTo(s * 0.76f, 5f)
                lineTo(s / 2, 5f + topHeight.coerceAtLeast(1f))
                close()
            },
            sand
        )
        val bottomHeight = (s / 2 - 7f) * p
        drawPath(
            Path().apply {
                moveTo(s / 2, s - 5f - bottomHeight.coerceAtLeast(1f))
                lineTo(s * 0.76f, s - 5f)
                lineTo(s * 0.24f, s - 5f)
                close()
            },
            sand
        )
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
private fun PassTurnButton(enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(52.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) CardBazColors.Emerald700 else CardBazColors.SurfaceGlass,
        border = BorderStroke(
            width = if (enabled) 1.5.dp else 1.dp,
            color = if (enabled) CardBazColors.Gold500 else CardBazColors.Gold900
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            HourglassIndicator(
                modifier = Modifier.padding(10.dp),
                reduceMotion = !enabled,
                dimmed = !enabled
            )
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
private fun OpponentPanel(
    game: GharatState,
    seat: Seat,
    name: String,
    reduceMotion: Boolean,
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
            text = name,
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
                animateLock = !reduceMotion
            )
        }
    }
}

@Composable
private fun CenterTable(
    game: GharatState,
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
            highlighted = false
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
    selectedIds: Set<String>,
    enabled: Boolean,
    onToggle: (Card) -> Unit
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
                val isSelected = card.id in selectedIds
                PlayingCard(
                    card = card.toUi(),
                    width = cardWidth,
                    height = cardHeight,
                    selected = isSelected,
                    dimmed = !enabled,
                    onClick = if (enabled) ({ onToggle(card) }) else null,
                    modifier = Modifier.graphicsLayer {
                        translationY = if (isSelected) -16f else 0f
                    }
                )
            }
        }
    }
}

private data class ResolvedAnchors(
    val center: Offset,
    val collections: Map<Seat, Offset>,
    val hands: Map<Seat, Offset>
)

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
