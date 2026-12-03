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

@Composable
fun GharatSetupScreen(
    onBack: () -> Unit,
    onStart: (GharatRules, AiDifficulty, Boolean) -> Unit
) {
    val context = LocalContext.current
    val saved = remember { GharatStore(context).load() }
    var playerCount by remember { mutableIntStateOf(4) }
    var teamMode by remember { mutableStateOf(false) }
    var targetScore by remember { mutableIntStateOf(500) }
    var difficulty by remember { mutableStateOf(AiDifficulty.MEDIUM) }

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
                        onClick = { onStart(saved.rules, saved.difficulty, true) }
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

            SectionTitle("امتیاز هدف")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(500, 1000).forEach { target ->
                    ChoiceChip(
                        text = target.fa(),
                        selected = targetScore == target,
                        modifier = Modifier.weight(1f),
                        onClick = { targetScore = target }
                    )
                }
            }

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
                onClick = { onStart(rules, difficulty, false) }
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
