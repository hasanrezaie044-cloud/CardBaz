package com.cardbaz.app.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cardbaz.app.components.fa
import com.cardbaz.app.screens.GameBackdrop
import com.cardbaz.app.screens.TableSeat
import com.cardbaz.core.designsystem.CardBazColors
import com.cardbaz.core.designsystem.CardBazPrimaryButton
import com.cardbaz.core.designsystem.CardBazSecondaryButton
import com.cardbaz.core.designsystem.CardFan
import com.cardbaz.core.designsystem.CardRank as UiRank
import com.cardbaz.core.designsystem.CardSuit as UiSuit
import com.cardbaz.core.designsystem.CardUi
import com.cardbaz.core.designsystem.GlassPanel
import com.cardbaz.core.designsystem.GoldDivider
import com.cardbaz.core.designsystem.PlayingCard
import com.cardbaz.core.designsystem.StatusPill
import com.cardbaz.game.ai.AiDifficulty
import com.cardbaz.game.engine.Card
import com.cardbaz.game.engine.GameCommand
import com.cardbaz.game.engine.GameEngine
import com.cardbaz.game.engine.GameState
import com.cardbaz.game.engine.Phase
import com.cardbaz.game.engine.Seat
import com.cardbaz.game.engine.Suit
import com.cardbaz.game.engine.Team

@Composable
fun OfflineGameScreen(difficulty: AiDifficulty, onExit: () -> Unit) {
    val application = LocalContext.current.applicationContext as android.app.Application
    val viewModel: OfflineGameViewModel = viewModel(
        factory = OfflineGameViewModelFactory(application, difficulty)
    )
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val game = ui.game
    val human = ui.humanSeat

    GameBackdrop {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            OfflineTopBar(game = game, difficulty = difficulty, onBack = onExit)
            val statusText = when {
                ui.restored -> "بازی ذخیره‌شده ادامه یافت"
                ui.message != null -> ui.message
                else -> null
            }
            if (statusText != null) {
                Text(
                    text = statusText,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                    textAlign = TextAlign.Center,
                    color = CardBazColors.Gold300,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                TableSeat(
                    name = "هم‌تیمی",
                    symbol = "هـ",
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                    active = game.turn == Seat.NORTH,
                    subtitle = "${game.hands[Seat.NORTH]?.size ?: 0} کارت".faDigits()
                )
                TableSeat(
                    name = "حریف",
                    symbol = "چ",
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp),
                    active = game.turn == Seat.WEST
                )
                TableSeat(
                    name = "حریف",
                    symbol = "ر",
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
                    active = game.turn == Seat.EAST
                )
                Column(
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (game.phase) {
                        Phase.BIDDING -> {
                            StatusPill("مرحلهٔ مزایده", color = CardBazColors.Gold300)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = game.currentBid?.let { "پیشنهاد فعلی: ${it.amount.fa()}" } ?: "هنوز پیشنهادی ثبت نشده",
                                color = CardBazColors.TextPrimary
                            )
                        }
                        Phase.TRUMP_SELECTION -> StatusPill("انتخاب خال حکم", color = CardBazColors.Gold300)
                        Phase.KITTY_EXCHANGE -> {
                            StatusPill("تعویض کیتی", color = CardBazColors.Gold300)
                            Spacer(Modifier.height(10.dp))
                            KittyBacks(count = game.kitty.size)
                        }
                        Phase.TRICK_PLAY -> {
                            if (game.currentPlays.isEmpty()) {
                                Text(
                                    text = if (game.turn == human) "نوبت شماست" else "نوبت حریف",
                                    color = CardBazColors.Gold300,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            } else {
                                ActualTrick(game)
                            }
                        }
                        Phase.ROUND_SCORING -> StatusPill("پایان دور", color = CardBazColors.Gold300)
                        Phase.MATCH_FINISHED -> StatusPill("پایان مسابقه", color = CardBazColors.Gold300)
                    }
                    if (ui.aiThinking) {
                        StatusPill(
                            text = "حریف در حال فکر کردن…",
                            modifier = Modifier.padding(top = 10.dp),
                            color = CardBazColors.Emerald300
                        )
                    }
                }
            }

            when (game.phase) {
                Phase.BIDDING -> {
                    if (game.turn == human) {
                        BiddingControls(game = game, onBid = { viewModel.dispatch(GameCommand.PlaceBid(human, it)) }, onPass = {
                            viewModel.dispatch(GameCommand.Pass(human))
                        })
                    } else {
                        WaitingPanel("منتظر اقدام حریف")
                    }
                }
                Phase.TRUMP_SELECTION -> {
                    if (game.turn == human) {
                        TrumpControls(onSelect = { viewModel.dispatch(GameCommand.SelectTrump(human, it)) })
                    } else {
                        WaitingPanel("برندهٔ مزایده در حال انتخاب حکم است")
                    }
                }
                Phase.KITTY_EXCHANGE -> {
                    if (game.turn == human) {
                        KittyControls(game = game, human = human, onConfirm = { cards ->
                            viewModel.dispatch(GameCommand.DiscardKitty(human, cards))
                        })
                    } else {
                        WaitingPanel("برندهٔ مزایده در حال تعویض کیتی است")
                    }
                }
                Phase.TRICK_PLAY -> {
                    val legal = GameEngine.legalCards(game, human)
                    CardFan(
                        cards = game.hands[human].orEmpty().map { it.toUi() },
                        legalIds = if (game.turn == human) legal.map { it.id }.toSet() else emptySet(),
                        onCardClick = if (game.turn == human) {
                            { uiCard ->
                                game.hands[human].orEmpty().firstOrNull { it.id == uiCard.id }?.let {
                                    viewModel.dispatch(GameCommand.PlayCard(human, it))
                                }
                            }
                        } else null
                    )
                }
                Phase.ROUND_SCORING -> RoundScoringPanel(
                    game = game,
                    onNext = viewModel::nextRound
                )
                Phase.MATCH_FINISHED -> MatchFinishedPanel(
                    game = game,
                    onRestart = viewModel::restart,
                    onExit = onExit
                )
            }
        }
    }
}

@Composable
private fun OfflineTopBar(
    game: GameState,
    difficulty: AiDifficulty,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "خروج", tint = CardBazColors.Gold300)
        }
        ScorePill("ما", game.matchScore[Team.NORTH_SOUTH] ?: 0)
        Spacer(Modifier.width(6.dp))
        ScorePill("آن‌ها", game.matchScore[Team.EAST_WEST] ?: 0)
        Spacer(Modifier.weight(1f))
        val trump = game.trump
        if (trump != null) {
            StatusPill("حکم ${trump.symbol()}", color = CardBazColors.Gold300)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = when (difficulty) {
                AiDifficulty.BEGINNER -> "مبتدی"
                AiDifficulty.MEDIUM -> "متوسط"
                AiDifficulty.PROFESSIONAL -> "حرفه‌ای"
                AiDifficulty.MASTER -> "استاد"
            },
            style = MaterialTheme.typography.labelMedium,
            color = CardBazColors.TextSecondary
        )
    }
}

@Composable
private fun ScorePill(label: String, score: Int) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = CardBazColors.SurfaceGlass,
        border = BorderStroke(1.dp, CardBazColors.Gold900)
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = CardBazColors.TextSecondary)
            Spacer(Modifier.width(5.dp))
            Text(score.fa(), style = MaterialTheme.typography.titleMedium, color = CardBazColors.Gold300)
        }
    }
}

@Composable
private fun ActualTrick(game: GameState) {
    Box(Modifier.size(184.dp, 132.dp), contentAlignment = Alignment.Center) {
        game.currentPlays.forEach { play ->
            val alignment = when (play.seat) {
                Seat.NORTH -> Alignment.TopCenter
                Seat.WEST -> Alignment.CenterStart
                Seat.EAST -> Alignment.CenterEnd
                Seat.SOUTH -> Alignment.BottomCenter
            }
            PlayingCard(
                card = play.card.toUi(),
                width = 48.dp,
                height = 70.dp,
                modifier = Modifier.align(alignment)
            )
        }
    }
}

@Composable
private fun KittyBacks(count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy((-18).dp)) {
        repeat(count) {
            PlayingCard(
                card = CardUi(UiRank.FIVE, UiSuit.CLUBS, "back-$it"),
                faceUp = false,
                width = 48.dp,
                height = 70.dp
            )
        }
    }
}

@Composable
private fun WaitingPanel(text: String) {
    GlassPanel(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
        Text(
            text = text,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            color = CardBazColors.TextSecondary
        )
    }
}

@Composable
private fun BiddingControls(game: GameState, onBid: (Int) -> Unit, onPass: () -> Unit) {
    val allowed = GameEngine.allowedBids(game, game.turn)
    var bid by remember(game.currentBid, game.turn) {
        mutableIntStateOf(allowed.firstOrNull() ?: game.profile.minimumBid)
    }
    GlassPanel(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
        Text("پیشنهاد شما", style = MaterialTheme.typography.titleMedium)
        if (allowed.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepButton("−") {
                    val previous = allowed.lastOrNull { it < bid }
                    if (previous != null) bid = previous
                }
                Text(
                    bid.fa(),
                    modifier = Modifier.width(104.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.displayMedium,
                    color = CardBazColors.Gold300
                )
                StepButton("+") {
                    val next = allowed.firstOrNull { it > bid }
                    if (next != null) bid = next
                }
            }
        } else {
            Text(
                "بالاترین پیشنهاد ثبت شده و فقط پاس ممکن است.",
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                textAlign = TextAlign.Center,
                color = CardBazColors.TextSecondary
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CardBazPrimaryButton(
                "ثبت پیشنهاد",
                { onBid(bid) },
                Modifier.weight(1f),
                enabled = allowed.isNotEmpty()
            )
            CardBazSecondaryButton("پاس", onPass, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(54.dp),
        shape = RoundedCornerShape(16.dp),
        color = CardBazColors.Emerald800,
        border = BorderStroke(1.dp, CardBazColors.Gold700)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.headlineMedium, color = CardBazColors.Gold300)
        }
    }
}

@Composable
private fun TrumpControls(onSelect: (Suit) -> Unit) {
    GlassPanel(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
        Text(
            "خال حکم را انتخاب کنید",
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Suit.entries.forEach { suit ->
                Surface(
                    onClick = { onSelect(suit) },
                    modifier = Modifier.weight(1f).height(82.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = CardBazColors.SurfaceRaised,
                    border = BorderStroke(1.dp, CardBazColors.Gold900)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            suit.symbol(),
                            style = MaterialTheme.typography.displayMedium,
                            color = if (suit == Suit.HEARTS || suit == Suit.DIAMONDS) CardBazColors.Error else CardBazColors.TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KittyControls(
    game: GameState,
    human: Seat,
    onConfirm: (Set<Card>) -> Unit
) {
    var selected by remember(game.roundSeed, game.phase) { mutableStateOf(setOf<String>()) }
    val hand = game.hands[human].orEmpty()
    GlassPanel(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Text(
            "چهار کارت برای کنار گذاشتن انتخاب کنید",
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium
        )
        StatusPill(
            text = "${selected.size.fa()} از ${game.profile.kittySize.fa()}",
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp),
            color = CardBazColors.Gold300
        )
        CardFan(
            cards = hand.map { it.toUi() },
            selectedIds = selected,
            onCardClick = { uiCard ->
                selected = when {
                    uiCard.id in selected -> selected - uiCard.id
                    selected.size < game.profile.kittySize -> selected + uiCard.id
                    else -> selected
                }
            }
        )
        CardBazPrimaryButton(
            text = "تأیید تعویض",
            onClick = { onConfirm(hand.filter { it.id in selected }.toSet()) },
            enabled = selected.size == game.profile.kittySize,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun RoundScoringPanel(game: GameState, onNext: () -> Unit) {
    GlassPanel(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
        Text("امتیازات دور", style = MaterialTheme.typography.titleLarge, color = CardBazColors.Gold300)
        Spacer(Modifier.height(8.dp))
        ScoreLine("امتیاز کارت‌های ما", game.roundCardPoints[Team.NORTH_SOUTH] ?: 0)
        ScoreLine("امتیاز کارت‌های حریف", game.roundCardPoints[Team.EAST_WEST] ?: 0)
        GoldDivider(Modifier.padding(vertical = 8.dp))
        ScoreLine("تغییر امتیاز ما", game.roundScoreDelta[Team.NORTH_SOUTH] ?: 0)
        ScoreLine("تغییر امتیاز حریف", game.roundScoreDelta[Team.EAST_WEST] ?: 0)
        Spacer(Modifier.height(12.dp))
        CardBazPrimaryButton("دور بعد", onNext)
    }
}

@Composable
private fun ScoreLine(label: String, value: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = CardBazColors.TextSecondary)
        Text(value.fa(), color = CardBazColors.TextPrimary)
    }
}

@Composable
private fun MatchFinishedPanel(
    game: GameState,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    val humanWon = game.winner == Team.NORTH_SOUTH
    GlassPanel(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        borderColor = CardBazColors.Gold500
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (humanWon) "پیروزی!" else "پایان مسابقه",
                style = MaterialTheme.typography.headlineMedium,
                color = CardBazColors.Gold300
            )
            Text(
                text = "${game.matchScore[Team.NORTH_SOUTH]?.fa() ?: "۰"} — ${game.matchScore[Team.EAST_WEST]?.fa() ?: "۰"}",
                style = MaterialTheme.typography.displayMedium,
                modifier = Modifier.padding(vertical = 10.dp)
            )
            CardBazPrimaryButton("بازی مجدد", onRestart)
            Spacer(Modifier.height(8.dp))
            CardBazSecondaryButton("بازگشت به خانه", onExit)
        }
    }
}

private fun Card.toUi(): CardUi = CardUi(
    rank = UiRank.valueOf(rank.name),
    suit = UiSuit.valueOf(suit.name),
    id = id
)

private fun Suit.symbol(): String = when (this) {
    Suit.HEARTS -> "♥"
    Suit.DIAMONDS -> "♦"
    Suit.CLUBS -> "♣"
    Suit.SPADES -> "♠"
}

private fun String.faDigits(): String = map { char ->
    if (char.isDigit()) "۰۱۲۳۴۵۶۷۸۹"[char - '0'] else char
}.joinToString("")