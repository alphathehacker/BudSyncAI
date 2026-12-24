package com.budsync.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val BgDeep = Color(0xFF0B0F19)
val BgCard = Color(0xFF131B2E)
val BgCardElevated = Color(0xFF1B2540)
val BgNav = Color(0xFF0E1424)
val BorderSubtle = Color(0xFF23304D)

val AccentCyan = Color(0xFF22D3EE)
val AccentIndigo = Color(0xFF818CF8)
val AccentEmerald = Color(0xFF34D399)
val AccentAmber = Color(0xFFFBBF24)
val AccentViolet = Color(0xFFA78BFA)
val AccentRose = Color(0xFFFB7185)

val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

private val BudSyncColorScheme = darkColorScheme(
    primary = AccentCyan,
    onPrimary = Color(0xFF042029),
    secondary = AccentIndigo,
    onSecondary = Color(0xFF0C1222),
    tertiary = AccentViolet,
    background = BgDeep,
    onBackground = TextPrimary,
    surface = BgCard,
    onSurface = TextPrimary,
    surfaceVariant = BgCardElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = AccentRose
)

private val BudSyncTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
        color = TextPrimary
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        color = TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = TextSecondary
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = TextMuted
    )
)

@Composable
fun BudSyncTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BudSyncColorScheme,
        typography = BudSyncTypography,
        content = content
    )
}
