package com.moekoe.dailyvip.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F8A56),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEFE4),
    onPrimaryContainer = Color(0xFF0D3D24),
    secondary = Color(0xFF4C6758),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4EDE7),
    onSecondaryContainer = Color(0xFF263F31),
    background = Color(0xFFF7F9F5),
    onBackground = Color(0xFF1A211D),
    surface = Color.White,
    onSurface = Color(0xFF1A211D),
    surfaceVariant = Color(0xFFEDF2ED),
    onSurfaceVariant = Color(0xFF58665E),
    outline = Color(0xFF849189),
    outlineVariant = Color(0xFFCFD9D1),
    error = Color(0xFFC13C32),
    onError = Color.White,
    errorContainer = Color(0xFFFCE8E5),
    onErrorContainer = Color(0xFF7B1D17),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF73D5A1),
    onPrimary = Color(0xFF07351F),
    primaryContainer = Color(0xFF164C32),
    onPrimaryContainer = Color(0xFFC0F1D5),
    secondary = Color(0xFFB2CFBC),
    onSecondary = Color(0xFF1D3527),
    secondaryContainer = Color(0xFF2D4437),
    onSecondaryContainer = Color(0xFFD6EADB),
    background = Color(0xFF101713),
    onBackground = Color(0xFFE2EAE4),
    surface = Color(0xFF17211B),
    onSurface = Color(0xFFE2EAE4),
    surfaceVariant = Color(0xFF222E27),
    onSurfaceVariant = Color(0xFFB9C8BE),
    outline = Color(0xFF84948A),
    outlineVariant = Color(0xFF3D4B42),
    error = Color(0xFFFF897F),
    onError = Color(0xFF5A0B07),
    errorContainer = Color(0xFF4A1B17),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 25.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 22.sp,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    ),
)

@Composable
fun DailyVipTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}

