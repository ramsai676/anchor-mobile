package com.ramsai.anchor.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Paper palette. Severity is the only place colour is loud.
private val Ink = Color(0xFF14171A)
private val Paper = Color(0xFFF7F5F0)
private val Deep = Color(0xFF0B3B57)

val RiskRed = Color(0xFFB3261E)
val WatchAmber = Color(0xFF8A5A00)
val InfoSlate = Color(0xFF41576B)

private val Light = lightColorScheme(
    primary = Deep,
    onPrimary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDEAE3),
    onSurfaceVariant = Color(0xFF4A4F55)
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8FC4E4),
    onPrimary = Color(0xFF00243A),
    background = Color(0xFF101314),
    onBackground = Color(0xFFE6E3DD),
    surface = Color(0xFF181C1E),
    onSurface = Color(0xFFE6E3DD)
)

private val AnchorTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, lineHeight = 32.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp)
)

// Monospace, so a quote reads as lifted rather than written.
val QuoteStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 13.sp,
    lineHeight = 20.sp
)

@Composable
fun AnchorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = AnchorTypography,
        content = content
    )
}
