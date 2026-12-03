package com.cardbaz.app.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cardbaz.app.components.CardBazBottomBar
import com.cardbaz.app.components.CardBazScreen
import com.cardbaz.app.components.HomeTab
import com.cardbaz.app.components.fa
import com.cardbaz.app.components.formatClock
import com.cardbaz.core.designsystem.CardBazColors
import com.cardbaz.core.designsystem.CardBazLogo
import com.cardbaz.core.designsystem.CardBazPrimaryButton
import com.cardbaz.core.designsystem.CardBazSecondaryButton
import com.cardbaz.core.designsystem.GlassPanel
import com.cardbaz.core.designsystem.PlayerAvatar
import com.cardbaz.core.designsystem.SectionTitle
import com.cardbaz.core.designsystem.StatusPill
import kotlinx.coroutines.delay

@Composable
fun DashboardScreen(
    onStart: () -> Unit,
    onOffline: () -> Unit,
    onOnline: () -> Unit,
    onTab: (HomeTab) -> Unit,
    onSettings: () -> Unit,
    onTutorial: () -> Unit
) {
    CardBazScreen(
        title = "CardBaz",
        subtitle = "داشبورد",
        actions = {
            IconButton(onClick = onTutorial) { Icon(Icons.Default.Info, "آموزش", tint = CardBazColors.Gold300) }
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "تنظیمات", tint = CardBazColors.Gold300) }
        },
        bottomBar = { CardBazBottomBar(HomeTab.HOME, onTab) }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlayerAvatar(label = "م", size = 58.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("بازیکن مهمان", style = MaterialTheme.typography.titleMedium)
                    Text("سطح ۱", style = MaterialTheme.typography.bodySmall, color = CardBazColors.TextSecondary)
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(top = 7.dp).height(5.dp),
                        shape = CircleShape,
                        color = CardBazColors.SurfaceRaised
                    ) {
                        Box(Modifier.fillMaxWidth(0.35f).height(5.dp).clip(CircleShape).shimmerBar())
                    }
                }
            }
            GlassPanel(modifier = Modifier.fillMaxWidth(), borderColor = CardBazColors.Gold500.copy(alpha = 0.65f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    CardBazLogo(size = 92.dp)
                    Text("آماده‌ای برای غارت؟", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "کارت هم‌رتبه را بگیر، دسته‌ها را غارت کن و به امتیاز هدف برس.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CardBazColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)
                    )
                    CardBazPrimaryButton("شروع بازی", onStart)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeMiniCard("بازی غارت", "۲ تا ۴ بازیکن با هوش مصنوعی", Icons.Default.SmartToy, onOffline, Modifier.weight(1f))
                ModeMiniCard("آنلاین", "به‌زودی", Icons.Default.Wifi, onOnline, Modifier.weight(1f))
            }
            SectionTitle("دسترسی سریع")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickAction("بازی جدید", Icons.Default.Add, onStart, Modifier.weight(1f))
                QuickAction("آموزش قوانین", Icons.Default.Info, onTutorial, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Modifier.shimmerBar(): Modifier = background(
    Brush.horizontalGradient(listOf(CardBazColors.Emerald500, CardBazColors.Gold500))
)

@Composable
private fun ModeMiniCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassPanel(modifier = modifier.height(142.dp), onClick = onClick) {
        Icon(icon, null, tint = CardBazColors.Gold300, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CardBazColors.TextSecondary)
    }
}

@Composable
private fun QuickAction(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassPanel(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = CardBazColors.Gold300)
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun ModeSelectScreen(onBack: () -> Unit, onOffline: () -> Unit, onOnline: () -> Unit) {
    CardBazScreen(title = "انتخاب حالت بازی", onBack = onBack) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            LargeModeCard(
                title = "آفلاین",
                subtitle = "بازی با سه حریف هوش مصنوعی، بدون نیاز به اینترنت",
                icon = Icons.Default.SmartToy,
                onClick = onOffline
            )
            LargeModeCard(
                title = "آنلاین",
                subtitle = "ساخت اتاق، بازی با دوستان یا جستجوی حریف — به‌زودی",
                icon = Icons.Default.Wifi,
                onClick = onOnline,
                footer = { StatusPill("به‌زودی", color = CardBazColors.Gold300) }
            )
        }
    }
}

@Composable
private fun LargeModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    footer: (@Composable () -> Unit)? = null
) {
    GlassPanel(
        modifier = Modifier.fillMaxWidth().height(210.dp),
        onClick = onClick,
        borderColor = CardBazColors.Gold500.copy(alpha = 0.5f)
    ) {
        Icon(icon, null, tint = CardBazColors.Gold300, modifier = Modifier.size(42.dp))
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = CardBazColors.TextSecondary)
        if (footer != null) {
            Spacer(Modifier.height(14.dp))
            footer()
        }
    }
}

@Composable
fun AiLevelScreen(onBack: () -> Unit, onStart: (Int) -> Unit) {
    val levels = listOf(
        Triple("مبتدایی", "آرام و آموزشی", "مناسب آشنایی با قوانین"),
        Triple("متوسط", "بازی متعادل", "حافظهٔ کارت و همکاری تیمی"),
        Triple("حرفه‌ای", "تحلیل کارت‌ها", "برآورد خال‌ها و برنامه‌ریزی دست"),
        Triple("استاد", "تصمیم‌گیری پیشرفته", "جستجوی عمیق‌تر و مدل حریف")
    )
    var selected by remember { mutableIntStateOf(2) }
    CardBazScreen(title = "سطح هوش مصنوعی", onBack = onBack) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            levels.forEachIndexed { index, level ->
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { selected = index },
                    borderColor = if (selected == index) CardBazColors.Gold500 else CardBazColors.Gold900.copy(alpha = 0.45f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(level.first, style = MaterialTheme.typography.titleMedium)
                            Text(level.second, color = CardBazColors.Gold300, style = MaterialTheme.typography.bodyMedium)
                            Text(level.third, color = CardBazColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        if (selected == index) StatusPill("انتخاب شد", color = CardBazColors.Gold300)
                    }
                }
            }
            Text(
                "سطح‌ها فقط سرعت را تغییر نمی‌دهند.",
                style = MaterialTheme.typography.bodySmall,
                color = CardBazColors.TextMuted
            )
            CardBazPrimaryButton("شروع بازی", { onStart(selected) })
        }
    }
}

@Composable
fun CreateRoomScreen(
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onInvite: () -> Unit,
    onMatchmaking: () -> Unit
) {
    CardBazScreen(title = "ساخت اتاق خصوصی", onBack = onBack) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StatusPill(
                text = "پیش‌نمایش طراحی؛ سرور هنوز فعال نیست",
                modifier = Modifier.align(Alignment.CenterHorizontally),
                color = CardBazColors.Gold300
            )
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Text("قوانین: غارت", style = MaterialTheme.typography.titleMedium)
                Text("۵۲ کارت  •  ۴ کارت آغازین  •  هدف ۵۰۰ یا ۱۰۰۰", color = CardBazColors.TextSecondary)
            }
            SectionTitle("جای بازیکنان")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Seat("شما", "م", true)
                Seat("حریف", "+", false)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Seat("حریف", "+", false)
                Seat("هم‌تیمی", "+", false)
            }
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Text("کد دعوت", style = MaterialTheme.typography.titleMedium)
                Text(
                    "کد دعوت پس از ساخت اتاق نمایش داده می‌شود.",
                    color = CardBazColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            CardBazPrimaryButton("ساخت اتاق — به‌زودی", onCreate, enabled = false)
            CardBazSecondaryButton("ورود با کد دعوت", onInvite, enabled = false)
            CardBazSecondaryButton("جستجوی حریف تصادفی", onMatchmaking, enabled = false)
        }
    }
}

@Composable
private fun Seat(label: String, symbol: String, host: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
        Box(contentAlignment = Alignment.Center) {
            PlayerAvatar(label = symbol, active = host, size = 68.dp)
            if (host) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd),
                    shape = CircleShape,
                    color = CardBazColors.Gold500
                ) {
                    Text("★", modifier = Modifier.padding(4.dp), color = CardBazColors.Obsidian)
                }
            }
        }
        Text(label, modifier = Modifier.padding(top = 7.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun InviteCodeScreen(onBack: () -> Unit, onJoin: () -> Unit) {
    var code by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    CardBazScreen(title = "ورود با کد دعوت", onBack = onBack) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.GroupAdd, null, tint = CardBazColors.Gold300, modifier = Modifier.size(48.dp))
                    Text("کد اتاق را وارد کنید", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
                    BasicTextField(
                        value = code,
                        onValueChange = { value ->
                            code = value.filter { it.isLetterOrDigit() }.take(6).uppercase()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                        cursorBrush = SolidColor(CardBazColors.Gold300),
                        decorationBox = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 20.dp)) {
                                repeat(6) { index ->
                                    val char = code.getOrNull(index)?.toString().orEmpty()
                                    Surface(
                                        modifier = Modifier.size(44.dp, 56.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = CardBazColors.SurfaceRaised,
                                        border = BorderStroke(
                                            1.dp,
                                            if (index == code.length) CardBazColors.Gold500 else CardBazColors.Gold900
                                        )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(char, style = MaterialTheme.typography.titleLarge)
                                        }
                                    }
                                }
                            }
                        }
                    )
                    CardBazSecondaryButton(
                        text = "چسباندن کد",
                        onClick = {
                            clipboard.getText()?.text?.let { text ->
                                code = text.filter { it.isLetterOrDigit() }.take(6).uppercase()
                            }
                        },
                        modifier = Modifier.padding(top = 20.dp)
                    )
                }
            }
            Text(
                "کد را از سازندهٔ اتاق بگیرید.",
                color = CardBazColors.TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            CardBazPrimaryButton("پیوستن به اتاق", onJoin, enabled = code.length == 6)
        }
    }
}

@Composable
fun MatchmakingScreen(onBack: () -> Unit, onOpenTable: () -> Unit) {
    var seconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            seconds++
        }
    }
    val pulse by rememberInfiniteTransition(label = "matchmaking").animateFloat(
        initialValue = 0.82f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "pulse"
    )
    CardBazScreen(title = "جستجوی حریف", onBack = onBack) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(Modifier.height(28.dp))
            Box(contentAlignment = Alignment.Center) {
                Surface(
                    modifier = Modifier.size(190.dp * pulse),
                    shape = CircleShape,
                    color = CardBazColors.Emerald700.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, CardBazColors.Gold700.copy(alpha = 0.45f))
                ) {}
                Surface(
                    modifier = Modifier.size(132.dp),
                    shape = CircleShape,
                    color = CardBazColors.SurfaceGlass,
                    border = BorderStroke(1.dp, CardBazColors.Gold500)
                ) {
                    Box(contentAlignment = Alignment.Center) { CardBazLogo(size = 90.dp) }
                }
            }
            Text("پیش‌نمایش جستجوی بازیکنان", style = MaterialTheme.typography.titleLarge)
            Text(formatClock(seconds), style = MaterialTheme.typography.displayMedium, color = CardBazColors.Gold300)
            StatusPill("سرور به‌زودی فعال می‌شود", color = CardBazColors.Gold300)
            CardBazSecondaryButton("لغو جستجو", onBack)
            CardBazSecondaryButton("مشاهدهٔ میز نمایشی", onOpenTable)
        }
    }
}
@Composable
fun OnlineSoonScreen(onBack: () -> Unit) {
    CardBazScreen(title = "بازی آنلاین", onBack = onBack) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GlassPanel(
                modifier = Modifier.fillMaxWidth(),
                borderColor = CardBazColors.Gold500.copy(alpha = 0.65f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Wifi, null, tint = CardBazColors.Gold300, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("به‌زودی", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "بازی آنلاین غارت هنوز پیاده‌سازی نشده است. فعلاً می‌توانید آفلاین با ۲ تا ۴ بازیکن و حریف هوش مصنوعی بازی کنید.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CardBazColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            CardBazPrimaryButton("بازگشت", onBack)
        }
    }
}
