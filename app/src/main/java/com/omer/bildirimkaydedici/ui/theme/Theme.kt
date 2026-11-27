package com.omer.bildirimkaydedici.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val BgMain = Color(0xFF0B0F17)
val BgSurface = Color(0xFF131926)
val BgSurfaceAlt = Color(0xFF1B2438)
val BgInput = Color(0xFF0F1522)
val StrokeSubtle = Color(0xFF2A3750)
val TextPrimary = Color(0xFFEEF3FA)
val TextMuted = Color(0xFF8897B0)
val AccentCyan = Color(0xFF2DD4BF)
val AccentBlue = Color(0xFF0EA5E9)
val AccentGreen = Color(0xFF4ADE80)
val AccentRed = Color(0xFFF87171)
val AccentAmber = Color(0xFFFBBF24)
val AccentPurple = Color(0xFFA78BFA)

private val StudioDarkColorScheme = darkColorScheme(
    primary = AccentBlue,
    onPrimary = Color.White,
    secondary = AccentCyan,
    onSecondary = BgMain,
    tertiary = AccentAmber,
    background = BgMain,
    onBackground = TextPrimary,
    surface = BgSurface,
    onSurface = TextPrimary,
    surfaceVariant = BgSurfaceAlt,
    onSurfaceVariant = TextMuted,
    outline = StrokeSubtle,
    error = AccentRed,
    onError = Color.White
)

private val StudioTypography = Typography(
    titleLarge = TextStyle(
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = TextMuted
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = TextMuted
    )
)

@Composable
fun NotificationRecorderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = StudioTypography,
        content = content
    )
}
