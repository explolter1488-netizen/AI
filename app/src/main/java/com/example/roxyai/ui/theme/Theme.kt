package com.example.roxyai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object LiquidPalette {
    // Deep Obsidian Blacks
    val VoidBlack = Color(0xFF040107)
    val ObsidianSurface = Color(0xFF0B0512)
    val GlassBaseDark = Color(0xFF12081E)

    // Electric & Deep Purples
    val DeepViolet = Color(0xFF3B0764)
    val RoyalPurple = Color(0xFF6D28D9)
    val ElectricPurple = Color(0xFF9333EA)
    val NeonViolet = Color(0xFFC084FC)
    val SpecularLavender = Color(0xFFE9D5FF)

    // Crimson & Ruby Reds
    val DarkCrimson = Color(0xFF6B0823)
    val CrimsonRed = Color(0xFFE11D48)
    val NeonRed = Color(0xFFFF2A5F)
    val SoftRoseRed = Color(0xFFFF7A99)

    // Readable text tinted cleanly inside the purple/red dark universe
    val TextPrimary = Color(0xFFF3E8FF)
    val TextSecondary = Color(0xFFB794D4)
    val TextMuted = Color(0xFF7E5F9E)
}

private val LiquidDarkColorScheme = darkColorScheme(
    primary = LiquidPalette.ElectricPurple,
    onPrimary = LiquidPalette.TextPrimary,
    primaryContainer = LiquidPalette.DeepViolet,
    onPrimaryContainer = LiquidPalette.SpecularLavender,
    secondary = LiquidPalette.CrimsonRed,
    onSecondary = LiquidPalette.TextPrimary,
    secondaryContainer = LiquidPalette.DarkCrimson,
    onSecondaryContainer = LiquidPalette.SoftRoseRed,
    tertiary = LiquidPalette.NeonViolet,
    background = LiquidPalette.VoidBlack,
    onBackground = LiquidPalette.TextPrimary,
    surface = LiquidPalette.ObsidianSurface,
    onSurface = LiquidPalette.TextPrimary,
    surfaceVariant = LiquidPalette.GlassBaseDark,
    onSurfaceVariant = LiquidPalette.TextSecondary,
    error = LiquidPalette.NeonRed,
    onError = LiquidPalette.TextPrimary,
    errorContainer = LiquidPalette.DarkCrimson,
    onErrorContainer = LiquidPalette.SoftRoseRed,
    outline = LiquidPalette.RoyalPurple
)

private val LiquidTypography = Typography(
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.3.sp
    )
)

@Composable
fun RoxyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LiquidDarkColorScheme,
        typography = LiquidTypography,
        content = content
    )
}
