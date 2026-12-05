package com.cardbaz.app.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.cardbaz.app.components.CardBazScreen
import com.cardbaz.app.components.fa
import com.cardbaz.core.designsystem.CardBazColors
import com.cardbaz.core.designsystem.CardBazPrimaryButton
import com.cardbaz.core.designsystem.CardBazSecondaryButton
import com.cardbaz.core.designsystem.GlassPanel
import com.cardbaz.core.designsystem.SectionTitle
import com.cardbaz.core.designsystem.StatusPill
import com.cardbaz.game.ai.AiDifficulty
import com.cardbaz.game.engine.GharatRules
import com.cardbaz.game.engine.Seat

@Composable
fun GharatSetupScreen(
    onBack: () -> Unit,
    onStart: (GharatRules, AiDifficulty, Boolean, Set<Seat>) -> Unit
) {
    val context = LocalContext.current
    val saved = remember { GharatStore(context).load() }
    var playerCount by remember { mutableIntStateOf(4) }
    var teamMode by remember { mutableStateOf(false) }
    val targetScore = 200
    var difficulty by remember { mutableStateOf(AiDifficulty.MEDIUM) }
    var humanSeats by remember { mutableStateOf(setOf(Seat.SOUTH)) }

    val rules = GharatRules(
        playerCount = playerCount,
        teamMode = teamMode && playerCount == 4,
        targetScore = targetScore
    )

    CardBazScreen(title = "شروع بازی غارت", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                borderColor = CardBazColors.Gold500.copy(alpha = 0.65f)
            ) {
                Text(
                    text = "غارت",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CardBazColors.Gold300
                )
                Text(
                    text = "۵۲ کارت • چهار کارت در وسط • هر پخش چهار کارت • خال در تطبیق مهم نیست",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CardBazColors.TextSecondary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            if (saved != null) {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = CardBazColors.Emerald300.copy(alpha = 0.6f)
                ) {
                    Text("بازی ذخیره‌شده", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${saved.rules.playerCount.fa()} نفره • دور ${saved.state.round.fa()} • هدف ${saved.rules.targetScore.fa()}",
                        color = CardBazColors.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    CardBazPrimaryButton(
                        text = "ادامهٔ بازی ذخیره‌شده",
                        onClick = { onStart(saved.rules, saved.difficulty, true, saved.humanSeats) }
                    )
                }
            }

            SectionTitle("تعداد بازیکنان")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 3, 4).forEach { count ->
                    ChoiceChip(
                        text = "${count.fa()} نفره",
                        selected = playerCount == count,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            playerCount = count
                            if (count != 4) teamMode = false
                            humanSeats = humanSeats.intersect(rules.activeSeatsFor(count)).ifEmpty { setOf(Seat.SOUTH) }
                        }
                    )
                }
            }

            if (playerCount == 4) {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("بازی تیمی", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "دو تیم دونفره؛ هم‌تیمی‌ها روبه‌روی هم",
                                style = MaterialTheme.typography.bodySmall,
                                color = CardBazColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = teamMode,
                            onCheckedChange = { teamMode = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CardBazColors.Gold300,
                                checkedTrackColor = CardBazColors.Emerald700
                            )
                        )
                    }
                }
            }

            SectionTitle("بازیکن این دستگاه")
            rules.activeSeats.forEach { seat ->
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "جایگاه ${seatDirection(seat)}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (seat in humanSeats) "انسانی — روی این دستگاه بازی می‌کند" else "ربات — خودکار بازی می‌کند",
                                style = MaterialTheme.typography.bodySmall,
                                color = CardBazColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = seat in humanSeats,
                            onCheckedChange = { isHuman ->
                                humanSeats = if (isHuman) humanSeats + seat else humanSeats - seat
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CardBazColors.Gold300,
                                checkedTrackColor = CardBazColors.Emerald700
                            )
                        )
                    }
                }
            }
            StatusPill(
                text = if (humanSeats.size > 1) "بازی چند نفرهٔ آفلاین: دستگاه را در هر نوبت به بازیکن انسانی بدهید" else "تک‌نفره در برابر ربات",
                color = CardBazColors.Emerald300
            )

            SectionTitle("امتیاز هدف")
            StatusPill(text = "۲۰۰ امتیاز", color = CardBazColors.Gold300)

            SectionTitle("درجهٔ سختی")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    AiDifficulty.EASY to "آسان",
                    AiDifficulty.MEDIUM to "متوسط",
                    AiDifficulty.HARD to "سخت"
                ).forEach { (level, title) ->
                    ChoiceChip(
                        text = title,
                        selected = difficulty == level,
                        modifier = Modifier.weight(1f),
                        onClick = { difficulty = level }
                    )
                }
            }

            StatusPill(
                text = when (difficulty) {
                    AiDifficulty.EASY -> "حریف منطقی با خطاهای بیشتر"
                    AiDifficulty.MEDIUM -> "تعادل میان غارت و محافظت"
                    AiDifficulty.HARD -> "حافظهٔ کارت‌های عمومی و ارزیابی ریسک"
                },
                color = CardBazColors.Gold300
            )

            Spacer(Modifier.height(4.dp))
            CardBazPrimaryButton(
                text = if (saved == null) "شروع بازی" else "بازی جدید با این تنظیمات",
                onClick = { onStart(rules, difficulty, false, humanSeats.intersect(rules.activeSeats)) }
            )
            if (saved != null) {
                CardBazSecondaryButton("بازگشت", onBack)
            }
        }
    }
}

@Composable
private fun ChoiceChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) CardBazColors.Emerald700 else CardBazColors.SurfaceGlass,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) CardBazColors.Gold500 else CardBazColors.Gold900
        )
    ) {
        Text(
            text = text,
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            textAlign = TextAlign.Center,
            color = if (selected) CardBazColors.Gold300 else CardBazColors.TextSecondary,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

private fun GharatRules.activeSeatsFor(count: Int): List<Seat> = when (count) {
    2 -> listOf(Seat.SOUTH, Seat.NORTH)
    3 -> listOf(Seat.SOUTH, Seat.EAST, Seat.NORTH)
    else -> listOf(Seat.SOUTH, Seat.EAST, Seat.NORTH, Seat.WEST)
}

private fun seatDirection(seat: Seat): String = when (seat) {
    Seat.SOUTH -> "پایین"
    Seat.EAST -> "راست"
    Seat.NORTH -> "روبه‌رو"
    Seat.WEST -> "چپ"
}
