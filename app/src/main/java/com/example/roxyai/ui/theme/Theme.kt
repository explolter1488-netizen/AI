package com.example.roxyai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Strict 3-color minimalist OLED palette:
 * - Pure Black & neutral dark blacks
 * - Pure Violet Purple (zero red/pink cast)
 * - Pure White (with clean opacity steps for hierarchy & glass hairlines)
 */
object RoxyPalette {
    // Blacks
    val PureBlack = Color(0xFF000000)
    val SurfaceBlack = Color(0xFF0A0A0A)
    val ElevatedBlack = Color(0xFF141414)
    val SubtleBlack = Color(0xFF1E1E1E)

    // Purples (strictly pure violet, no red/pink)
    val PurePurple = Color(0xFF7C3AED)
    val BrightPurple = Color(0xFF8B5CF6)
    val DeepPurple = Color(0xFF4C1D95)

    // Whites
    val PureWhite = Color(0xFFFFFFFF)
    val White80 = Color(0xCCFFFFFF)
    val White60 = Color(0x99FFFFFF)
    val White35 = Color(0x59FFFFFF)
    val White16 = Color(0x29FFFFFF)
    val White10 = Color(0x1AFFFFFF)
    val White06 = Color(0x0FFFFFFF)
}

private val RoxyDarkColorScheme = darkColorScheme(
    primary = RoxyPalette.PurePurple,
    onPrimary = RoxyPalette.PureWhite,
    primaryContainer = RoxyPalette.DeepPurple,
    onPrimaryContainer = RoxyPalette.PureWhite,
    secondary = RoxyPalette.BrightPurple,
    onSecondary = RoxyPalette.PureWhite,
    secondaryContainer = RoxyPalette.ElevatedBlack,
    onSecondaryContainer = RoxyPalette.PureWhite,
    tertiary = RoxyPalette.PureWhite,
    onTertiary = RoxyPalette.PureBlack,
    background = RoxyPalette.PureBlack,
    onBackground = RoxyPalette.PureWhite,
    surface = RoxyPalette.SurfaceBlack,
    onSurface = RoxyPalette.PureWhite,
    surfaceVariant = RoxyPalette.ElevatedBlack,
    onSurfaceVariant = RoxyPalette.White60,
    error = RoxyPalette.PureWhite,
    onError = RoxyPalette.PureBlack,
    errorContainer = RoxyPalette.ElevatedBlack,
    onErrorContainer = RoxyPalette.PureWhite,
    outline = RoxyPalette.White16
)

private val RoxyTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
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
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun RoxyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RoxyDarkColorScheme,
        typography = RoxyTypography,
        content = content
    )
}
