package com.cardbaz.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

private fun cardBazStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Normal
) = TextStyle(
    fontFamily = Vazirmatn,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp
)

val CardBazTypography = Typography(
    displayLarge = cardBazStyle(36, 46, FontWeight.Bold),
    displayMedium = cardBazStyle(30, 40, FontWeight.Bold),
    headlineLarge = cardBazStyle(27, 38, FontWeight.Bold),
    headlineMedium = cardBazStyle(23, 33, FontWeight.SemiBold),
    headlineSmall = cardBazStyle(20, 30, FontWeight.SemiBold),
    titleLarge = cardBazStyle(19, 29, FontWeight.SemiBold),
    titleMedium = cardBazStyle(16, 26, FontWeight.Medium),
    titleSmall = cardBazStyle(14, 22, FontWeight.Medium),
    bodyLarge = cardBazStyle(16, 27),
    bodyMedium = cardBazStyle(14, 24),
    bodySmall = cardBazStyle(12, 20),
    labelLarge = cardBazStyle(15, 22, FontWeight.SemiBold),
    labelMedium = cardBazStyle(13, 20, FontWeight.Medium),
    labelSmall = cardBazStyle(11, 17, FontWeight.Medium)
)