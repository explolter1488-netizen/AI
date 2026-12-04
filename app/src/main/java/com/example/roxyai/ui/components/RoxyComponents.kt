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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.roxyai.ui.theme.RoxyPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure OLED black surface panel with sleek monochrome liquid-glass edge shine.
 * Colors stay strictly separate: pure black fill, crisp white hairline (or pure purple when highlighted).
 */
@Composable
fun RoxyGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    fillColor: Color = RoxyPalette.SurfaceBlack,
    purpleOutline: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = if (purpleOutline) RoxyPalette.PurePurple else RoxyPalette.White16

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillColor)
            .drawWithContent {
                drawContent()
                val rPx = cornerRadius.toPx()
                // Crisp subtle top white specular glass highlight line
                drawRoundRect(
                    color = RoxyPalette.White06,
                    cornerRadius = CornerRadius(rPx, rPx),
                    size = Size(size.width, size.height * 0.32f)
                )
            }
            .border(width = 1.dp, color = borderColor, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Spring-animated square-rounded or circular icon button.
 * Variant controls whether it uses pure black, pure purple, or pure white independently.
 */
enum class RoxyButtonTone {
    BLACK,
    PURPLE,
    WHITE
}

@Composable
fun RoxyIconTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: RoxyButtonTone = RoxyButtonTone.BLACK,
    shape: Shape = RoundedCornerShape(14.dp),
    size: Dp = 40.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tile_scale"
    )

    val bgColor = when {
        !enabled -> RoxyPalette.ElevatedBlack
        tone == RoxyButtonTone.WHITE -> RoxyPalette.PureWhite
        tone == RoxyButtonTone.PURPLE -> RoxyPalette.PurePurple
        else -> RoxyPalette.SurfaceBlack
    }

    val borderColor = when {
        !enabled -> RoxyPalette.White10
        tone == RoxyButtonTone.WHITE -> RoxyPalette.PureWhite
        tone == RoxyButtonTone.PURPLE -> RoxyPalette.BrightPurple
        else -> RoxyPalette.White16
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.40f
            }
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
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
 * Spring-animated pill button. Uses solid Black, solid Purple, or solid White separately.
 */
@Composable
fun RoxyPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: RoxyButtonTone = RoxyButtonTone.BLACK,
    purpleBorder: Boolean = false,
    shape: Shape = RoundedCornerShape(50),
    contentPadding: PaddingValues = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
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
        label = "pill_scale"
    )

    val bg = when (tone) {
        RoxyButtonTone.WHITE -> RoxyPalette.PureWhite
        RoxyButtonTone.PURPLE -> RoxyPalette.PurePurple
        RoxyButtonTone.BLACK -> RoxyPalette.ElevatedBlack
    }

    val border = when {
        tone == RoxyButtonTone.WHITE -> RoxyPalette.PureWhite
        tone == RoxyButtonTone.PURPLE -> RoxyPalette.BrightPurple
        purpleBorder -> RoxyPalette.PurePurple
        else -> RoxyPalette.White16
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

/**
 * Minimalist geometric animated Roxy Core Emblem for the pure black welcome screen:
 * Concentric pulsing purple orbit rings + orbiting white dot + sharp white 4-point star center.
 */
@Composable
fun RoxyCoreEmblem(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "roxy_core")

    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )

    val ringPulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Canvas(modifier = modifier.size(112.dp)) {
        val c = center
        val r = size.minDimension / 2f

        // Outer subtle white hairline ring
        drawCircle(
            color = RoxyPalette.White16,
            radius = r * 0.96f * ringPulse,
            center = c,
            style = Stroke(width = 1.dp.toPx())
        )

        // Middle crisp purple ring
        drawCircle(
            color = RoxyPalette.PurePurple,
            radius = r * 0.72f,
            center = c,
            style = Stroke(width = 2.dp.toPx())
        )

        // Inner pure black disc
        drawCircle(
            color = RoxyPalette.PureBlack,
            radius = r * 0.68f,
            center = c
        )

        // Orbiting pure white satellite dot on the purple ring
        val dotX = c.x + cos(orbitAngle) * (r * 0.72f)
        val dotY = c.y + sin(orbitAngle) * (r * 0.72f)
        drawCircle(
            color = RoxyPalette.PureWhite,
            radius = 4.dp.toPx(),
            center = Offset(dotX, dotY)
        )

        // Opposite smaller purple satellite dot on the outer ring
        val dot2X = c.x + cos(orbitAngle + PI.toFloat()) * (r * 0.96f * ringPulse)
        val dot2Y = c.y + sin(orbitAngle + PI.toFloat()) * (r * 0.96f * ringPulse)
        drawCircle(
            color = RoxyPalette.BrightPurple,
            radius = 3.dp.toPx(),
            center = Offset(dot2X, dot2Y)
        )

        // Sharp pure white 4-point star in the center
        val outer = r * 0.34f
        val inner = r * 0.11f
        val starPath = Path().apply {
            moveTo(c.x, c.y - outer)
            lineTo(c.x + inner, c.y - inner)
            lineTo(c.x + outer, c.y)
            lineTo(c.x + inner, c.y + inner)
            lineTo(c.x, c.y + outer)
            lineTo(c.x - inner, c.y + inner)
            lineTo(c.x - outer, c.y)
            lineTo(c.x - inner, c.y - inner)
            close()
        }
        drawPath(path = starPath, color = RoxyPalette.PureWhite)
    }
}

/**
 * Sleek animated equalizer-style thinking indicator in strictly Black, Purple, and White.
 */
@Composable
fun RoxyThinkingIndicator(
    statusText: String,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "roxy_thinking")

    val bar1 by infinite.animateFloat(
        initialValue = 0.30f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, delayMillis = 0, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b1"
    )
    val bar2 by infinite.animateFloat(
        initialValue = 0.30f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, delayMillis = 150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b2"
    )
    val bar3 by infinite.animateFloat(
        initialValue = 0.30f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, delayMillis = 300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b3"
    )

    val bars = listOf(bar1, bar2, bar3)
    val barColors = listOf(
        RoxyPalette.PureWhite,
        RoxyPalette.PurePurple,
        RoxyPalette.PureWhite
    )

    RoxyGlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        fillColor = RoxyPalette.SurfaceBlack,
        purpleOutline = true,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(16.dp)
            ) {
                bars.forEachIndexed { idx, fraction ->
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height((16f * fraction).dp)
                            .clip(CircleShape)
                            .background(barColors[idx])
                    )
                }
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = RoxyPalette.PureWhite
            )
        }
    }
}
