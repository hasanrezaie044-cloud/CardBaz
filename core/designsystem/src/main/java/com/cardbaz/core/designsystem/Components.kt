package com.cardbaz.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun CardBazBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(CardBazColors.Emerald950, CardBazColors.Obsidian, CardBazColors.Obsidian)
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(CardBazColors.Emerald700.copy(alpha = 0.28f), Color.Transparent),
                    radius = 900f
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 132.dp.toPx()
            val diamond = 11.dp.toPx()
            var row = 0
            var y = -step / 2f
            while (y < size.height + step) {
                var x = -step / 2f + if (row % 2 == 0) 0f else step / 2f
                while (x < size.width + step) {
                    drawRect(
                        color = CardBazColors.Gold500.copy(alpha = 0.035f),
                        topLeft = Offset(x - diamond / 2f, y - diamond / 2f),
                        size = Size(diamond, diamond),
                        style = Stroke(width = 1.2f)
                    )
                    drawCircle(
                        color = CardBazColors.Emerald300.copy(alpha = 0.06f),
                        radius = 1.6f,
                        center = Offset(x, y)
                    )
                    x += step
                }
                y += step
                row++
            }
        }
        content()
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    borderColor: Color = CardBazColors.Gold900.copy(alpha = 0.55f),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = shape,
        color = CardBazColors.SurfaceGlass,
        contentColor = CardBazColors.TextPrimary,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 10.dp,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun CardBazPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CardBazColors.Gold300.copy(alpha = if (enabled) 0.7f else 0.2f)),
        colors = ButtonDefaults.buttonColors(
            containerColor = CardBazColors.Emerald700,
            contentColor = CardBazColors.TextPrimary,
            disabledContainerColor = CardBazColors.SurfaceRaised,
            disabledContentColor = CardBazColors.TextMuted
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp, pressedElevation = 2.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun CardBazSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, CardBazColors.Gold900),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = CardBazColors.SurfaceGlass,
            contentColor = CardBazColors.Gold300
        )
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun CardBazTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "بازگشت",
                    tint = CardBazColors.Gold300
                )
            }
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = CardBazColors.TextPrimary
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = CardBazColors.TextSecondary
                )
            }
        }
        actions()
    }
}

@Composable
fun StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = CardBazColors.Success
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(vertical = 8.dp),
        style = MaterialTheme.typography.titleMedium,
        color = CardBazColors.Gold300
    )
}

@Composable
fun CardBazLogo(modifier: Modifier = Modifier, size: Dp = 112.dp) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier
                .size(size * 0.64f, size * 0.82f)
                .rotate(-14f)
                .align(Alignment.Center),
            shape = RoundedCornerShape(size * 0.09f),
            color = CardBazColors.Emerald700,
            border = BorderStroke(2.dp, CardBazColors.Gold500),
            shadowElevation = 14.dp
        ) {}
        Surface(
            modifier = Modifier
                .size(size * 0.64f, size * 0.82f)
                .rotate(12f),
            shape = RoundedCornerShape(size * 0.09f),
            color = CardBazColors.SurfaceRaised,
            border = BorderStroke(2.dp, CardBazColors.Gold300),
            shadowElevation = 10.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "♦",
                    color = CardBazColors.Gold300,
                    style = MaterialTheme.typography.displayMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun PlayerAvatar(
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    size: Dp = 52.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(CardBazColors.Emerald500, CardBazColors.Emerald950)
                )
            )
            .border(
                width = if (active) 2.dp else 1.dp,
                color = if (active) CardBazColors.Gold300 else CardBazColors.Gold900,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.take(1),
            color = CardBazColors.TextPrimary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun GoldDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, CardBazColors.Gold700, Color.Transparent)
                )
            )
    )
}