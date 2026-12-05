package com.cardbaz.app.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cardbaz.app.components.CardBazBottomBar
import com.cardbaz.app.components.CardBazScreen
import com.cardbaz.app.components.HomeTab
import com.cardbaz.app.components.fa
import com.cardbaz.app.game.CardBazSfx
import com.cardbaz.app.game.GameAudio
import com.cardbaz.app.data.LeaderUi
import com.cardbaz.app.data.MatchUi
import com.cardbaz.app.data.SampleData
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
import com.cardbaz.core.designsystem.SectionTitle
import com.cardbaz.core.designsystem.StatusPill

@Composable
fun HistoryScreen(onBack: () -> Unit, onTab: (HomeTab) -> Unit) {
    var filter by remember { mutableIntStateOf(0) }
    val filters = listOf("همه", "آفلاین", "آنلاین")
    val matches = SampleData.history.filter {
        when (filter) { 1 -> !it.online; 2 -> it.online; else -> true }
    }
    CardBazScreen(
        title = "تاریخچهٔ بازی‌ها",
        onBack = onBack,
        bottomBar = { CardBazBottomBar(HomeTab.HISTORY, onTab) }
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                filters.forEachIndexed { index, title ->
                    FilterChip(title, filter == index, Modifier.weight(1f)) { filter = index }
                }
            }
            matches.forEach { match -> MatchCard(match) }
        }
    }
}

@Composable
private fun FilterChip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) CardBazColors.Emerald700 else CardBazColors.SurfaceGlass,
        border = BorderStroke(1.dp, if (selected) CardBazColors.Gold500 else CardBazColors.Gold900)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, color = if (selected) CardBazColors.Gold300 else CardBazColors.TextSecondary)
        }
    }
}

@Composable
private fun MatchCard(match: MatchUi) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (match.won) CardBazColors.Emerald700 else CardBazColors.SurfaceRaised
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(if (match.won) "برد" else "باخت", color = if (match.won) CardBazColors.Success else CardBazColors.Error)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${match.ourScore.fa()} — ${match.theirScore.fa()}", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${if (match.online) "آنلاین" else "آفلاین"}  •  ${match.day}  •  ${match.rounds.fa()} دور",
                    style = MaterialTheme.typography.bodySmall,
                    color = CardBazColors.TextSecondary
                )
            }
        }
    }
}

@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onTab: (HomeTab) -> Unit,
    onEdit: () -> Unit
) {
    CardBazScreen(
        title = "پروفایل بازیکن",
        onBack = onBack,
        bottomBar = { CardBazBottomBar(HomeTab.PROFILE, onTab) }
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PlayerAvatar("م", active = true, size = 104.dp)
            Text("بازیکن مهمان", style = MaterialTheme.typography.headlineMedium)
            StatusPill("سطح ۱", color = CardBazColors.Gold300)
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Text("امتیاز تجربه", color = CardBazColors.TextSecondary)
                Text("۳۵۰ از ۱۰۰۰", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(7.dp),
                    shape = RoundedCornerShape(50),
                    color = CardBazColors.SurfaceRaised
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.35f)
                            .height(7.dp)
                            .background(CardBazColors.Emerald500, RoundedCornerShape(50))
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("بازی‌ها", 12, Modifier.weight(1f))
                StatTile("بردها", 7, Modifier.weight(1f))
                StatTile("نرخ برد", 58, Modifier.weight(1f), suffix = "٪")
            }
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.EmojiEvents, null, tint = CardBazColors.Gold300, modifier = Modifier.size(38.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("دستاورد آخر", color = CardBazColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        Text("اولین برد تیمی", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            CardBazSecondaryButton("ویرایش پروفایل", onEdit)
        }
    }
}

@Composable
private fun StatTile(label: String, value: Int, modifier: Modifier = Modifier, suffix: String = "") {
    GlassPanel(modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text("${value.fa()}$suffix", style = MaterialTheme.typography.headlineSmall, color = CardBazColors.Gold300)
            Text(label, style = MaterialTheme.typography.bodySmall, color = CardBazColors.TextSecondary)
        }
    }
}

@Composable
fun LeaderboardScreen(onBack: () -> Unit, onTab: (HomeTab) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    CardBazScreen(
        title = "رتبه‌بندی",
        onBack = onBack,
        bottomBar = { CardBazBottomBar(HomeTab.LEADERBOARD, onTab) }
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip("جهانی", tab == 0, Modifier.weight(1f)) { tab = 0 }
                FilterChip("دوستان", tab == 1, Modifier.weight(1f)) { tab = 1 }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Bottom
            ) {
                Podium(SampleData.leaders[1], 88)
                Podium(SampleData.leaders[0], 116)
                Podium(SampleData.leaders[2], 76)
            }
            SampleData.leaders.drop(3).forEach { leader -> LeaderRow(leader) }
            GlassPanel(modifier = Modifier.fillMaxWidth(), borderColor = CardBazColors.Gold500.copy(alpha = 0.6f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("رتبهٔ شما", modifier = Modifier.weight(1f), color = CardBazColors.Gold300)
                    Text("۱۲۸", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(18.dp))
                    Text("۹۵۰ امتیاز", color = CardBazColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun Podium(leader: LeaderUi, height: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PlayerAvatar(leader.name, active = leader.rank == 1, size = if (leader.rank == 1) 66.dp else 56.dp)
        Text(leader.name, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 5.dp))
        Text(leader.score.fa(), style = MaterialTheme.typography.bodySmall, color = CardBazColors.Gold300)
        Surface(
            modifier = Modifier.padding(top = 6.dp).width(76.dp).height(height.dp),
            shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
            color = when (leader.rank) { 1 -> CardBazColors.Gold900; 2 -> CardBazColors.SurfaceRaised; else -> CardBazColors.Emerald900 },
            border = BorderStroke(1.dp, CardBazColors.Gold700)
        ) {
            Box(contentAlignment = Alignment.TopCenter) {
                Text(
                    leader.rank.fa(),
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.titleLarge,
                    color = CardBazColors.Gold300
                )
            }
        }
    }
}

@Composable
private fun LeaderRow(leader: LeaderUi) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(leader.rank.fa(), modifier = Modifier.width(34.dp), color = CardBazColors.Gold300)
            PlayerAvatar(leader.name, size = 40.dp)
            Spacer(Modifier.width(10.dp))
            Text(leader.name, modifier = Modifier.weight(1f))
            Text("${leader.score.fa()} امتیاز", color = CardBazColors.TextSecondary)
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onLogout: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { GameAudio.init(context) }
    var musicVol by remember { mutableFloatStateOf(GameAudio.musicVolume) }
    var sfxVol by remember { mutableFloatStateOf(GameAudio.sfxVolume) }
    var musicMute by remember { mutableStateOf(GameAudio.musicMuted) }
    var sfxMute by remember { mutableStateOf(GameAudio.sfxMuted) }
    var vibration by remember { mutableStateOf(false) }
    var reduceMotion by remember { mutableStateOf(false) }
    var persianDigits by remember { mutableStateOf(true) }
    var quality by remember { mutableIntStateOf(1) }
    val qualities = listOf("کم‌مصرف", "متعادل", "بالا")
    CardBazScreen(title = "تنظیمات", onBack = onBack) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionTitle("صدا و حس لمسی")
            AudioVolumePanel(
                title = "موسیقی پس‌زمینه",
                volume = musicVol,
                muted = musicMute,
                onVolume = { musicVol = it; GameAudio.setMusicVolume(it, context) },
                onMute = { musicMute = it; GameAudio.setMusicMuted(it, context) },
                onTest = { GameAudio.startMusic(context) }
            )
            AudioVolumePanel(
                title = "جلوه‌های صوتی",
                volume = sfxVol,
                muted = sfxMute,
                onVolume = { sfxVol = it; GameAudio.setSfxVolume(it, context) },
                onMute = { sfxMute = it; GameAudio.setSfxMuted(it, context) },
                onTest = { GameAudio.play(CardBazSfx.Collect) }
            )
            Text(
                "صداها بین جلسات بازی ذخیره می‌شوند.",
                style = MaterialTheme.typography.bodySmall,
                color = CardBazColors.TextSecondary
            )
            SettingSwitch("لرزش", vibration) { vibration = it }
            SectionTitle("گرافیک")
            SettingAction("کیفیت گرافیک", qualities[quality]) { quality = (quality + 1) % qualities.size }
            SettingSwitch("کاهش حرکت", reduceMotion) { reduceMotion = it }
            SectionTitle("عمومی")
            SettingSwitch("اعداد فارسی", persianDigits) { persianDigits = it }
            SettingAction("حریم خصوصی", "مشاهده") {}
            SettingAction("دربارهٔ CardBaz", "نسخهٔ آزمایشی آفلاین") {}
            Spacer(Modifier.height(8.dp))
            CardBazSecondaryButton("خروج از حساب", onLogout)
        }
    }
}

@Composable
private fun SettingSwitch(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = CardBazColors.Gold300,
                    checkedTrackColor = CardBazColors.Emerald700,
                    uncheckedThumbColor = CardBazColors.TextMuted,
                    uncheckedTrackColor = CardBazColors.SurfaceRaised
                )
            )
        }
    }
}

@Composable
private fun AudioVolumePanel(
    title: String,
    volume: Float,
    muted: Boolean,
    onVolume: (Float) -> Unit,
    onMute: (Boolean) -> Unit,
    onTest: () -> Unit
) {
    GlassPanel(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                androidx.compose.material3.IconButton(onClick = { onTest() }) {
                    Icon(Icons.Default.PlayArrow, "پخش آزمایشی", tint = CardBazColors.Gold300)
                }
                androidx.compose.material3.IconButton(onClick = { onMute(!muted) }) {
                    Icon(
                        imageVector = if (muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = if (muted) "باصدا کردن" else "بی‌صدا کردن",
                        tint = if (muted) CardBazColors.TextMuted else CardBazColors.Gold300
                    )
                }
            }
            Slider(
                value = volume,
                onValueChange = onVolume,
                colors = SliderDefaults.colors(
                    thumbColor = CardBazColors.Gold300,
                    activeTrackColor = CardBazColors.Gold500,
                    inactiveTrackColor = CardBazColors.SurfaceRaised
                )
            )
            Text(
                text = "${(volume * 100).toInt().fa()}٪",
                style = MaterialTheme.typography.labelSmall,
                color = CardBazColors.TextSecondary
            )
        }
    }
}

@Composable
private fun SettingAction(title: String, value: String, onClick: () -> Unit) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(value, color = CardBazColors.Gold300)
        }
    }
}

@Composable
fun TutorialScreen(onBack: () -> Unit) {
    val lessons = listOf(
        "دستهٔ ۵۲ کارتی",
        "شروع و تقسیم کارت",
        "گرفتن از وسط",
        "غارت دستهٔ حریف",
        "غارت زنجیره‌ای",
        "امتیازشماری"
    )
    var active by remember { mutableIntStateOf(0) }
    CardBazScreen(title = "آموزش قوانین", onBack = onBack) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    PlayingCard(CardUi(CardRank.ACE, CardSuit.SPADES, "tutorial-ace"), width = 54.dp, height = 78.dp)
                    PlayingCard(CardUi(CardRank.KING, CardSuit.HEARTS, "tutorial-king"), width = 54.dp, height = 78.dp)
                    PlayingCard(CardUi(CardRank.FIVE, CardSuit.DIAMONDS, "tutorial-five"), width = 54.dp, height = 78.dp)
                }
            }
            lessons.forEachIndexed { index, lesson ->
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { active = index },
                    borderColor = if (active == index) CardBazColors.Gold500 else CardBazColors.Gold900.copy(alpha = 0.45f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (index < active) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (index <= active) CardBazColors.Gold300 else CardBazColors.TextMuted
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(lesson, style = MaterialTheme.typography.titleMedium)
                            if (index == active) {
                                Text(
                                    when (index) {
                                        0 -> "از ۲ تا آس؛ خال فقط برای نمایش است و در تطبیق نقشی ندارد."
                                        1 -> "چهار کارت وسط و چهار کارت برای هر بازیکن؛ فقط روی کارت وسط باز است."
                                        2 -> "اگر رتبهٔ کارت شما با روی کارت وسط یکی باشد، کارت‌های هم‌رتبهٔ پیاپی را برمی‌دارید."
                                        3 -> "رتبهٔ کارت با روی دستهٔ هر حریف را هم مقایسه کنید؛ دستهٔ خودتان غارت نمی‌شود."
                                        4 -> "کارت‌های هم‌رتبهٔ پیاپی زیر کارت گرفته‌شده نیز منتقل می‌شوند و کارت شما روی دسته می‌نشیند."
                                        else -> "۲ تا ۱۰: پنج امتیاز؛ سرباز/بی‌بی/شاه: ده؛ آس: بیست. کارت‌های وسط امتیاز ندارند."
                                    },
                                    color = CardBazColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 5.dp)
                                )
                            }
                        }
                        if (index == active) Icon(Icons.Default.PlayArrow, null, tint = CardBazColors.Gold300)
                    }
                }
            }
            CardBazPrimaryButton(
                text = if (active == lessons.lastIndex) "پایان آموزش" else "ادامهٔ آموزش",
                onClick = { if (active < lessons.lastIndex) active++ else onBack() }
            )
        }
    }
}