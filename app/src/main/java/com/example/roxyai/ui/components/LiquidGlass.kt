package com.example.roxyai.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.roxyai.ui.theme.LiquidPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen live obsidian canvas with smoothly drifting purple & crimson liquid aurora orbs.
 * Translucent LiquidGlass panels sitting on top refract this live glow.
 */
@Composable
fun LiquidAuroraBackground(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "liquid_aurora")

    val phaseA by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phaseA"
    )

    val phaseB by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phaseB"
    )

    val pulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(LiquidPalette.VoidBlack)
    ) {
        val w = size.width
        val h = size.height

        // 1. Primary electric violet orb
        val orb1Center = Offset(
            x = w * (0.24f + 0.16f * cos(phaseA)),
            y = h * (0.18f + 0.10f * sin(phaseA))
        )
        val orb1Radius = w * 0.78f * pulse
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    LiquidPalette.ElectricPurple.copy(alpha = 0.42f),
                    LiquidPalette.DeepViolet.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = orb1Center,
                radius = orb1Radius
            ),
            radius = orb1Radius,
            center = orb1Center
        )

        // 2. Crimson-red liquid orb
        val orb2Center = Offset(
            x = w * (0.82f + 0.14f * sin(phaseB)),
            y = h * (0.48f + 0.14f * cos(phaseB))
        )
        val orb2Radius = w * 0.72f * (2.02f - pulse)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    LiquidPalette.CrimsonRed.copy(alpha = 0.36f),
                    LiquidPalette.DarkCrimson.copy(alpha = 0.19f),
                    Color.Transparent
                ),
                center = orb2Center,
                radius = orb2Radius
            ),
            radius = orb2Radius,
            center = orb2Center
        )

        // 3. Deep royal violet + crimson pool behind the input bar
        val orb3Center = Offset(
            x = w * (0.35f + 0.22f * cos(phaseB + 1.4f)),
            y = h * (0.86f + 0.06f * sin(phaseA))
        )
        val orb3Radius = w * 0.85f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    LiquidPalette.RoyalPurple.copy(alpha = 0.36f),
                    LiquidPalette.CrimsonRed.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = orb3Center,
                radius = orb3Radius
            ),
            radius = orb3Radius,
            center = orb3Center
        )
    }
}

/**
 * Liquid Glass Surface:
 * - Translucent tinted dark obsidian glass gradient
 * - Curved upper meniscus specular reflection
 * - Optional moving glossy sheen across the surface
 * - Thin refractive purple-to-crimson glass rim border
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    accentCrimson: Boolean = false,
    animatedSheen: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)

    val sheenProgress = if (animatedSheen) {
        val infinite = rememberInfiniteTransition(label = "glass_sheen")
        val value by infinite.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sheen_x"
        )
        value
    } else {
        -2f
    }

    val glassFillBrush = if (accentCrimson) {
        Brush.linearGradient(
            colors = listOf(
                LiquidPalette.CrimsonRed.copy(alpha = 0.28f),
                LiquidPalette.DeepViolet.copy(alpha = 0.50f),
                LiquidPalette.VoidBlack.copy(alpha = 0.70f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                LiquidPalette.RoyalPurple.copy(alpha = 0.24f),
                LiquidPalette.GlassBaseDark.copy(alpha = 0.68f),
                LiquidPalette.VoidBlack.copy(alpha = 0.76f)
            )
        )
    }

    val rimBrush = if (accentCrimson) {
        Brush.linearGradient(
            colors = listOf(
                LiquidPalette.SoftRoseRed.copy(alpha = 0.68f),
                LiquidPalette.CrimsonRed.copy(alpha = 0.34f),
                LiquidPalette.NeonViolet.copy(alpha = 0.42f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                LiquidPalette.SpecularLavender.copy(alpha = 0.52f),
                LiquidPalette.ElectricPurple.copy(alpha = 0.26f),
                LiquidPalette.CrimsonRed.copy(alpha = 0.36f)
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(glassFillBrush)
            .drawWithContent {
                drawContent()

                val rPx = cornerRadius.toPx()

                // Upper liquid meniscus specular highlight
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            LiquidPalette.SpecularLavender.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.42f
                    ),
                    cornerRadius = CornerRadius(rPx, rPx),
                    size = Size(size.width, size.height * 0.45f)
                )

                // Moving glossy liquid sheen across the glass
                if (animatedSheen) {
                    val bandWidth = size.width * 0.45f
                    val startX = size.width * sheenProgress
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                LiquidPalette.SpecularLavender.copy(alpha = 0.09f),
                                LiquidPalette.CrimsonRed.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            start = Offset(startX, 0f),
                            end = Offset(startX + bandWidth, size.height)
                        )
                    )
                }
            }
            .border(width = 1.dp, brush = rimBrush, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Spring-animated circular liquid glass icon button with tactile bounce.
 */
@Composable
fun LiquidIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentGradient: Boolean = false,
    size: Dp = 44.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.88f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "btn_scale"
    )

    val bgBrush = when {
        !enabled -> Brush.linearGradient(
            colors = listOf(
                LiquidPalette.GlassBaseDark.copy(alpha = 0.45f),
                LiquidPalette.VoidBlack.copy(alpha = 0.55f)
            )
        )
        accentGradient -> Brush.linearGradient(
            colors = listOf(
                LiquidPalette.ElectricPurple,
                LiquidPalette.CrimsonRed
            )
        )
        else -> Brush.linearGradient(
            colors = listOf(
                LiquidPalette.RoyalPurple.copy(alpha = 0.30f),
                LiquidPalette.VoidBlack.copy(alpha = 0.65f)
            )
        )
    }

    val borderBrush = if (accentGradient && enabled) {
        Brush.linearGradient(
            colors = listOf(
                LiquidPalette.SpecularLavender.copy(alpha = 0.78f),
                LiquidPalette.SoftRoseRed.copy(alpha = 0.65f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                LiquidPalette.SpecularLavender.copy(alpha = 0.38f),
                LiquidPalette.CrimsonRed.copy(alpha = 0.28f)
            )
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(CircleShape)
            .background(bgBrush)
            .border(1.dp, borderBrush, CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Animated breathing liquid-glass orb for Roxy's hero screen.
 */
@Composable
fun LiquidHeroOrb(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "hero_orb")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_angle"
    )
    val breath by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )

    Box(
        modifier = modifier.size(116.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = breath
                    scaleY = breath
                }
        ) {
            val c = center
            val r = size.minDimension / 2f

            // Outer purple-red halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LiquidPalette.ElectricPurple.copy(alpha = 0.55f),
                        LiquidPalette.CrimsonRed.copy(alpha = 0.30f),
                        Color.Transparent
                    ),
                    center = c,
                    radius = r * 1.15f
                ),
                radius = r * 1.15f,
                center = c
            )

            // Inner shifting liquid core
            val coreOffset = Offset(
                x = c.x + cos(angle) * r * 0.16f,
                y = c.y + sin(angle) * r * 0.16f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LiquidPalette.NeonRed.copy(alpha = 0.92f),
                        LiquidPalette.ElectricPurple.copy(alpha = 0.88f),
                        LiquidPalette.DeepViolet.copy(alpha = 0.95f)
                    ),
                    center = coreOffset,
                    radius = r * 0.62f
                ),
                radius = r * 0.62f,
                center = c
            )

            // Glassy top specular drop reflection
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LiquidPalette.SpecularLavender.copy(alpha = 0.68f),
                        Color.Transparent
                    ),
                    center = Offset(c.x - r * 0.22f, c.y - r * 0.26f),
                    radius = r * 0.34f
                ),
                radius = r * 0.34f,
                center = Offset(c.x - r * 0.20f, c.y - r * 0.24f)
            )
        }
    }
}

/**
 * Smooth wave-bouncing liquid droplets + live reasoning status while Roxy thinks.
 */
@Composable
fun LiquidTypingIndicator(
    statusText: String,
    accentCrimson: Boolean = false,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "typing_dots")

    val dot1 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, delayMillis = 0, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "d1"
    )
    val dot2 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, delayMillis = 160, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "d2"
    )
    val dot3 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, delayMillis = 320, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "d3"
    )

    val values = listOf(dot1, dot2, dot3)
    val colors = listOf(
        LiquidPalette.NeonViolet,
        LiquidPalette.ElectricPurple,
        LiquidPalette.NeonRed
    )

    LiquidGlassSurface(
        modifier = modifier,
        cornerRadius = 20.dp,
        accentCrimson = accentCrimson,
        animatedSheen = true,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            values.forEachIndexed { index, progress ->
                val yOffset = (-5f * progress)
                val dotScale = 0.78f + 0.35f * progress
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .graphicsLayer {
                            translationY = yOffset.dp.toPx()
                            scaleX = dotScale
                            scaleY = dotScale
                        }
                        .drawBehind {
                            drawCircle(
                                color = colors[index].copy(alpha = 0.45f),
                                radius = size.minDimension * 0.9f
                            )
                        }
                        .clip(CircleShape)
                        .background(colors[index])
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = if (accentCrimson) LiquidPalette.SoftRoseRed else LiquidPalette.TextSecondary
            )
        }
    }
}

/**
 * Clickable liquid glass chip with bouncy spring press animation.
 */
@Composable
fun LiquidChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentCrimson: Boolean = false,
    shape: Shape = RoundedCornerShape(16.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "chip_scale"
    )

    val bg = when {
        selected && accentCrimson -> Brush.linearGradient(
            colors = listOf(
                LiquidPalette.CrimsonRed.copy(alpha = 0.75f),
                LiquidPalette.DeepViolet.copy(alpha = 0.72f)
            )
        )
        selected -> Brush.linearGradient(
            colors = listOf(
                LiquidPalette.ElectricPurple.copy(alpha = 0.68f),
                LiquidPalette.CrimsonRed.copy(alpha = 0.56f)
            )
        )
        accentCrimson -> Brush.linearGradient(
            colors = listOf(
                LiquidPalette.DarkCrimson.copy(alpha = 0.42f),
                LiquidPalette.VoidBlack.copy(alpha = 0.65f)
            )
        )
        else -> Brush.linearGradient(
            colors = listOf(
                LiquidPalette.RoyalPurple.copy(alpha = 0.24f),
                LiquidPalette.VoidBlack.copy(alpha = 0.65f)
            )
        )
    }

    val border = when {
        selected -> Brush.linearGradient(
            colors = listOf(
                LiquidPalette.SpecularLavender.copy(alpha = 0.78f),
                LiquidPalette.SoftRoseRed.copy(alpha = 0.68f)
            )
        )
        accentCrimson -> Brush.linearGradient(
            colors = listOf(
                LiquidPalette.SoftRoseRed.copy(alpha = 0.52f),
                LiquidPalette.CrimsonRed.copy(alpha = 0.30f)
            )
        )
        else -> Brush.linearGradient(
            colors = listOf(
                LiquidPalette.NeonViolet.copy(alpha = 0.36f),
                LiquidPalette.CrimsonRed.copy(alpha = 0.26f)
            )
        )
    }

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
